package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.List;

/**
 * Perfectly symmetric 6x9 Home menu (3x2 grid for everyone, Staff tucked cleanly at slot 53).
 */
public final class HomeMenu {

    public static final int SLOT_STAFF = 53;

    private HomeMenu() {
    }

    public static void open(Player player) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        MenuHolder holder = new MenuHolder(MenuHolder.Screen.HOME);
        Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(player, "home"));
        holder.setInventory(inv);
        MenuTheme.decorate(inv, player, false, false, false);

        CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
        CurrencyConfig xp = plugin.getCurrencyManager().get("xp").orElse(null);
        double coinBal = coins != null ? plugin.getEconomyBridge().getBalance(player, coins) : 0.0;
        long xpBal = xp != null ? (long) plugin.getEconomyBridge().getBalance(player, xp) : 0L;

        inv.setItem(4, MenuTheme.playerHead(plugin, player.getUniqueId(), player.getName(),
                TextUtil.text(player.getName(), "#A5F3FF"),
                List.of(
                        TextUtil.label(player, "balances", "#FFFFFF", true),
                        TextUtil.text("» " + (coins != null ? coins.formatDouble(coinBal) : "$0"), "#5CE1FF"),
                        TextUtil.text("» " + (xp != null ? xp.format(xpBal) : "0 XP"), "#55FF99")
                ), "OPEN_MY_PROFILE"));

        // Row 2 — primary actions
        inv.setItem(20, MenuTheme.button(plugin, Material.PAPER,
                TextUtil.label(player, "withdraw notes", "#5CE1FF", true),
                List.of(
                        TextUtil.text("Turn balances into stackable notes", "#B0BEC5"),
                        TextUtil.text("Aurel (15% dep. tax) & Experience", "#7DF9FF")
                ), "OPEN_WITHDRAW"));

        inv.setItem(22, MenuTheme.button(plugin, Material.DIAMOND_PICKAXE,
                TextUtil.label(player, "sell shop", "#55FF88", true),
                List.of(
                        TextUtil.text("Sell ores & drops right here", "#B0BEC5"),
                        TextUtil.text("Updates sales stats & ledger", "#A5F3FF")
                ), "OPEN_SELL"));

        inv.setItem(24, MenuTheme.button(plugin, Material.GOLD_BLOCK,
                TextUtil.label(player, "daily rewards", "#FFD166", true),
                List.of(
                        TextUtil.text("7-day streak reward track", "#B0BEC5"),
                        TextUtil.text("Direct Aurel & XP payouts", "#55FF88")
                ), "OPEN_DAILY"));

        // Row 3 — ledger & community
        inv.setItem(29, MenuTheme.button(plugin, Material.BOOK,
                TextUtil.label(player, "history", "#7DF9FF", true),
                List.of(
                        TextUtil.text("Your personal ledger", "#B0BEC5"),
                        TextUtil.text("Filter by date & currency", "#A5F3FF")
                ), "OPEN_HISTORY"));

        inv.setItem(31, MenuTheme.button(plugin, Material.COMPASS,
                TextUtil.label(player, "my profile", "#FFFFFF", true),
                List.of(
                        TextUtil.text("Balances, streak & referrals", "#B0BEC5"),
                        TextUtil.text("Click stats for full breakdown", "#A5F3FF")
                ), "OPEN_MY_PROFILE"));

        inv.setItem(33, MenuTheme.button(plugin, Material.PLAYER_HEAD,
                TextUtil.label(player, "directory", "#A5F3FF", true),
                List.of(
                        TextUtil.text("Browse every joined player", "#B0BEC5"),
                        TextUtil.text("Sorted richest first", "#5CE1FF")
                ), "OPEN_DIRECTORY"));

        // Bottom-right utility slot (zero gap in the main 3x2 grid for non-ops!)
        if (player.hasPermission("friendlywallet.staff")) {
            inv.setItem(SLOT_STAFF, MenuTheme.button(plugin, Material.SPYGLASS,
                    TextUtil.label(player, "staff records", "#FFD166", true),
                    List.of(
                            TextUtil.text("Search any player ledger", "#B0BEC5"),
                            TextUtil.text("Lookup by name, source or reason", "#FFD166")
                    ), "OPEN_STAFF"));
        }

        player.openInventory(inv);
    }
}
