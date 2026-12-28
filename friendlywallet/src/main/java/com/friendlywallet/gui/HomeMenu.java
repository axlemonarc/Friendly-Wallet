package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.List;

public final class HomeMenu {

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

        inv.setItem(20, MenuTheme.button(plugin, Material.PAPER,
                TextUtil.label(player, "withdraw notes", "#5CE1FF", true),
                List.of(
                        TextUtil.label(player, "turn balance into unique banknotes", "#B0BEC5", false),
                        TextUtil.label(player, "supports aurel & experience", "#7DF9FF", false)
                ), "OPEN_WITHDRAW"));

        inv.setItem(22, MenuTheme.button(plugin, Material.BOOK,
                TextUtil.label(player, "history", "#7DF9FF", true),
                List.of(
                        TextUtil.label(player, "your personal ledger", "#B0BEC5", false),
                        TextUtil.label(player, "filter by date & currency", "#A5F3FF", false)
                ), "OPEN_HISTORY"));

        inv.setItem(24, MenuTheme.button(plugin, Material.PLAYER_HEAD,
                TextUtil.label(player, "directory", "#A5F3FF", true),
                List.of(
                        TextUtil.label(player, "browse every joined player", "#B0BEC5", false),
                        TextUtil.label(player, "sorted richest first", "#5CE1FF", false)
                ), "OPEN_DIRECTORY"));

        inv.setItem(30, MenuTheme.button(plugin, Material.COMPASS,
                TextUtil.label(player, "my profile", "#FFFFFF", true),
                List.of(
                        TextUtil.label(player, "balances, streak & referrals", "#B0BEC5", false),
                        TextUtil.label(player, "click stats for full breakdown", "#A5F3FF", false)
                ), "OPEN_MY_PROFILE"));

        if (player.hasPermission("friendlywallet.staff")) {
            inv.setItem(32, MenuTheme.button(plugin, Material.SPYGLASS,
                    TextUtil.label(player, "staff records", "#FFD166", true),
                    List.of(
                            TextUtil.label(player, "search any player ledger", "#B0BEC5", false),
                            TextUtil.label(player, "lookup by name, source or note id", "#FFD166", false)
                    ), "OPEN_STAFF"));
        }

        player.openInventory(inv);
    }
}
