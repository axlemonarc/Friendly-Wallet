package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.storage.PlayerProfileRecord;
import com.friendlywallet.util.AmountUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

public final class ProfileMenu {

    private ProfileMenu() {
    }

    public static void openBalances(Player viewer, String targetUuid) {
        openBalances(viewer, targetUuid, MenuHolder.Screen.HOME);
    }

    public static void openBalances(Player viewer, String targetUuid, MenuHolder.Screen returnScreen) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        plugin.getDatabase().fetchProfileAsync(targetUuid).thenAccept(profile ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline() || profile == null) return;
                    MenuHolder holder = new MenuHolder(MenuHolder.Screen.PROFILE_BALANCES)
                            .returnScreen(returnScreen)
                            .targetUuid(profile.uuid()).targetName(profile.name());
                    Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(viewer, "profile"));
                    holder.setInventory(inv);
                    MenuTheme.decorate(inv, viewer, true, false, false);

                    UUID uuid = parseUuid(profile.uuid());
                    boolean isOnline = uuid != null && Bukkit.getPlayer(uuid) != null;

                    inv.setItem(4, MenuTheme.playerHead(plugin, uuid, profile.name(),
                            TextUtil.text(profile.name(), "#A5F3FF"),
                            List.of(TextUtil.label(viewer, isOnline ? "online" : "offline",
                                    isOnline ? "#55FF88" : "#B0BEC5", false)),
                            null));

                    CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
                    CurrencyConfig xp = plugin.getCurrencyManager().get("xp").orElse(null);

                    inv.setItem(21, MenuTheme.button(plugin, Material.SUNFLOWER,
                            TextUtil.label(viewer, "wallet balance", "#5CE1FF", true),
                            List.of(TextUtil.text(coins != null ? coins.formatDouble(profile.mainBalance()) : String.valueOf(profile.mainBalance()), "#FFFFFF")),
                            null));

                    inv.setItem(23, MenuTheme.button(plugin, Material.EXPERIENCE_BOTTLE,
                            TextUtil.label(viewer, "experience", "#55FF99", true),
                            List.of(TextUtil.text(xp != null ? xp.format(profile.xpBalance()) : profile.xpBalance() + " XP", "#FFFFFF")),
                            null));

                    inv.setItem(31, MenuTheme.button(plugin, Material.PAPER,
                            TextUtil.label(viewer, "view extra stats", "#7DF9FF", true),
                            List.of(
                                    TextUtil.label(viewer, "joined, streak, referrals", "#B0BEC5", false),
                                    TextUtil.label(viewer, "kills, distance, earned & spent", "#B0BEC5", false)
                            ), "PROFILE_STATS:" + profile.uuid()));

                    boolean isSelf = viewer.getUniqueId().toString().equals(profile.uuid());
                    boolean isOp = viewer.hasPermission("friendlywallet.staff");
                    if (isSelf) {
                        inv.setItem(53, MenuTheme.button(plugin, Material.BOOK,
                                TextUtil.label(viewer, "my history", "#5CE1FF", true),
                                List.of(TextUtil.text("View your own transactions", "#B0BEC5")),
                                "OPEN_HISTORY"));
                    } else if (isOp) {
                        inv.setItem(53, MenuTheme.button(plugin, Material.SPYGLASS,
                                TextUtil.label(viewer, "staff ledger", "#FFD166", true),
                                List.of(TextUtil.text("Op access: view player records", "#FFD166")),
                                "STAFF_SEARCH_USER:" + profile.name()));
                    }

                    viewer.openInventory(inv);
                }));
    }

    public static void openStats(Player viewer, String targetUuid) {
        openStats(viewer, targetUuid, MenuHolder.Screen.HOME);
    }

    public static void openStats(Player viewer, String targetUuid, MenuHolder.Screen returnScreen) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        plugin.getDatabase().fetchProfileAsync(targetUuid).thenAccept(profile ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline() || profile == null) return;
                    MenuHolder holder = new MenuHolder(MenuHolder.Screen.PROFILE_STATS)
                            .returnScreen(returnScreen)
                            .targetUuid(profile.uuid()).targetName(profile.name());
                    Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(viewer, "stats"));
                    holder.setInventory(inv);
                    MenuTheme.decorate(inv, viewer, true, false, false);

                    UUID uuid = parseUuid(profile.uuid());
                    DateTimeFormatter fmt = DateTimeFormatter.ofPattern(
                            plugin.getConfig().getString("time.date-format", "dd.MM.yyyy"))
                            .withZone(ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York")));
                    CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);

                    inv.setItem(4, MenuTheme.playerHead(plugin, uuid, profile.name(),
                            TextUtil.text(profile.name(), "#A5F3FF"),
                            List.of(TextUtil.label(viewer, "player stats", "#FFFFFF", false)),
                            null));

                    inv.setItem(11, statItem(plugin, viewer, Material.CLOCK, "first joined",
                            profile.firstJoined() > 0 ? fmt.format(Instant.ofEpochMilli(profile.firstJoined())) : "Unknown", "#7DF9FF"));
                    inv.setItem(13, statItem(plugin, viewer, Material.COMPASS, "last seen",
                            profile.lastSeen() > 0 ? fmt.format(Instant.ofEpochMilli(profile.lastSeen())) : "Unknown", "#A5F3FF"));
                    inv.setItem(15, statItem(plugin, viewer, Material.LANTERN, "current streak",
                            profile.loginStreak() + (profile.loginStreak() == 1 ? " day" : " days"), "#FFD166"));

                    inv.setItem(20, statItem(plugin, viewer, Material.EMERALD, "total earned",
                            coins != null ? coins.formatDouble(profile.totalEarned()) : AmountUtil.formatNumber(profile.totalEarned()), "#55FF88"));
                    inv.setItem(22, statItem(plugin, viewer, Material.REDSTONE, "total spent",
                            coins != null ? coins.formatDouble(profile.totalSpent()) : AmountUtil.formatNumber(profile.totalSpent()), "#FF6B6B"));
                    inv.setItem(24, statItem(plugin, viewer, Material.TOTEM_OF_UNDYING, "referrals",
                            String.valueOf(profile.referralCount()), "#5CE1FF"));

                    inv.setItem(29, statItem(plugin, viewer, Material.IRON_SWORD, "mob kills",
                            AmountUtil.formatNumber(profile.mobKills()), "#FFFFFF"));
                    inv.setItem(31, statItem(plugin, viewer, Material.DIAMOND_SWORD, "player kills",
                            AmountUtil.formatNumber(profile.playerKills()), "#FF6B6B"));
                    inv.setItem(33, statItem(plugin, viewer, Material.LEATHER_BOOTS, "distance traveled",
                            AmountUtil.formatDistanceBlocks(profile.distanceCm()), "#7DF9FF"));

                    inv.setItem(39, statItem(plugin, viewer, Material.GOLD_BLOCK, "biggest sale",
                            coins != null ? coins.formatDouble(profile.biggestSale()) : AmountUtil.formatNumber(profile.biggestSale()), "#55FF88"));
                    inv.setItem(41, statItem(plugin, viewer, Material.DIAMOND_ORE, "ores sold",
                            AmountUtil.formatNumber(profile.oresSold()), "#5CE1FF"));

                    viewer.openInventory(inv);
                }));
    }

    private static org.bukkit.inventory.ItemStack statItem(FriendlyWallet plugin, Player viewer,
                                                           Material mat, String label, String value, String color) {
        return MenuTheme.button(plugin, mat,
                TextUtil.label(viewer, label, color, true),
                List.of(TextUtil.text(value, "#FFFFFF")), null);
    }

    private static UUID parseUuid(String s) {
        try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }
}
