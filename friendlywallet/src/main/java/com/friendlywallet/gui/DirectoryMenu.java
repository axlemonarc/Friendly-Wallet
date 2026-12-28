package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.storage.PlayerProfileRecord;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.UUID;

public final class DirectoryMenu {

    private static final int PAGE_SIZE = 28;

    private DirectoryMenu() {
    }

    public static void open(Player viewer, String searchQuery, int page) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        int safePage = Math.max(0, page);

        plugin.getDatabase().fetchDirectoryAsync(searchQuery, PAGE_SIZE + 1, safePage * PAGE_SIZE)
                .thenAccept(rows -> Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) return;
                    boolean hasNext = rows.size() > PAGE_SIZE;
                    List<PlayerProfileRecord> slice = hasNext ? rows.subList(0, PAGE_SIZE) : rows;

                    MenuHolder holder = new MenuHolder(MenuHolder.Screen.DIRECTORY)
                            .searchQuery(searchQuery)
                            .page(safePage);
                    Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(viewer, "directory"));
                    holder.setInventory(inv);
                    MenuTheme.decorate(inv, viewer, true, safePage > 0, hasNext);

                    inv.setItem(2, MenuTheme.button(plugin, Material.NAME_TAG,
                            TextUtil.label(viewer, "search player", "#7DF9FF", true),
                            List.of(TextUtil.label(viewer,
                                    searchQuery == null || searchQuery.isBlank()
                                            ? "click to search by name" : "filter: " + searchQuery,
                                    "#B0BEC5", false)),
                            "DIR_SEARCH"));

                    inv.setItem(4, MenuTheme.button(plugin, Material.GOLD_INGOT,
                            TextUtil.label(viewer, "richest first", "#FFFFFF", true),
                            List.of(TextUtil.label(viewer, "sorted by aurel balance", "#5CE1FF", false)),
                            null));

                    CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
                    CurrencyConfig xp = plugin.getCurrencyManager().get("xp").orElse(null);

                    for (int i = 0; i < slice.size(); i++) {
                        PlayerProfileRecord p = slice.get(i);
                        int rank = safePage * PAGE_SIZE + i + 1;
                        UUID uuid = null;
                        try { uuid = UUID.fromString(p.uuid()); } catch (IllegalArgumentException ignored) {}
                        inv.setItem(MenuTheme.CONTENT_SLOTS[i], MenuTheme.playerHead(plugin, uuid, p.name(),
                                Component.empty()
                                        .append(TextUtil.text("#" + rank + " ", "#7DF9FF"))
                                        .append(TextUtil.text(p.name(), "#A5F3FF")),
                                List.of(
                                        TextUtil.text("» " + (coins != null ? coins.formatDouble(p.mainBalance()) : p.mainBalance()), "#5CE1FF"),
                                        TextUtil.text("» " + (xp != null ? xp.format(p.xpBalance()) : p.xpBalance() + " XP"), "#55FF99"),
                                        Component.empty(),
                                        TextUtil.label(viewer, "click to view profile", "#FFFFFF", false)
                                ), "OPEN_PROFILE:" + p.uuid()));
                    }

                    viewer.openInventory(inv);
                }));
    }
}
