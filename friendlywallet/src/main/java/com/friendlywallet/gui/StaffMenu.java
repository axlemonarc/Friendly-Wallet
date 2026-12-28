package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.storage.TransactionRecord;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class StaffMenu {

    private static final int PAGE_SIZE = 28;

    private StaffMenu() {
    }

    public static void open(Player viewer, String searchText, Long fromEpoch, Long toEpoch, int page) {
        if (!viewer.hasPermission("friendlywallet.staff")) {
            TextUtil.send(viewer, "You do not have permission to access staff records.", "#FF6B6B");
            return;
        }
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        int safePage = Math.max(0, page);

        plugin.getDatabase().fetchTransactionsAsync(
                null, "all", searchText, fromEpoch, toEpoch,
                PAGE_SIZE + 1, safePage * PAGE_SIZE
        ).thenAccept(rows -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline()) return;
            boolean hasNext = rows.size() > PAGE_SIZE;
            List<TransactionRecord> slice = hasNext ? rows.subList(0, PAGE_SIZE) : rows;

            MenuHolder holder = new MenuHolder(MenuHolder.Screen.STAFF)
                    .searchQuery(searchText)
                    .fromEpoch(fromEpoch)
                    .toEpoch(toEpoch)
                    .page(safePage);
            Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(viewer, "staff records"));
            holder.setInventory(inv);
            MenuTheme.decorate(inv, viewer, true, safePage > 0, hasNext);

            inv.setItem(2, MenuTheme.button(plugin, Material.SPYGLASS,
                    TextUtil.label(viewer, "search records", "#FFD166", true),
                    List.of(TextUtil.label(viewer,
                            searchText == null || searchText.isBlank()
                                    ? "player, source, reason or note id" : "query: " + searchText,
                            "#B0BEC5", false)),
                    "STAFF_SEARCH"));

            inv.setItem(4, MenuTheme.button(plugin, Material.BOOK,
                    TextUtil.label(viewer, "global ledger · p" + (safePage + 1), "#FFFFFF", true),
                    List.of(TextUtil.label(viewer, "op-only audit view", "#FFD166", false)),
                    null));

            inv.setItem(6, MenuTheme.button(plugin, Material.CLOCK,
                    TextUtil.label(viewer, "date filter", "#7DF9FF", true),
                    List.of(TextUtil.label(viewer, "filter by dd.MM.yyyy", "#B0BEC5", false)),
                    "FILTER_DATE"));

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern(
                    plugin.getConfig().getString("time.datetime-format", "dd.MM.yyyy HH:mm"))
                    .withZone(ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York")));

            if (slice.isEmpty()) {
                inv.setItem(22, MenuTheme.button(plugin, Material.LIGHT_GRAY_DYE,
                        TextUtil.label(viewer, "no matching records", "#B0BEC5", false),
                        List.of(TextUtil.label(viewer, "clear search to show all", "#7DF9FF", false)),
                        null));
            } else {
                for (int i = 0; i < slice.size(); i++) {
                    inv.setItem(MenuTheme.CONTENT_SLOTS[i], HistoryMenu.buildTxItem(plugin, viewer, slice.get(i), fmt));
                }
            }

            viewer.openInventory(inv);
        }));
    }
}
