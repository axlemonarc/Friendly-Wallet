package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.sell.SellManager;
import com.friendlywallet.util.AmountUtil;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * Symmetric 6x9 built-in Sell Shop for ores (5x2 grid for 10 items, centered Sell All).
 */
public final class SellMenu {

    private static final int[] TEN_ITEM_SLOTS = {
            11, 12, 13, 14, 15,
            20, 21, 22, 23, 24
    };

    private static final int[] ITEM_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private SellMenu() {
    }

    public static void open(Player player, String categoryId) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        SellManager sellManager = plugin.getSellManager();
        SellManager.SellCategory cat = sellManager.getCategory(categoryId);
        if (cat == null) {
            TextUtil.send(player, "Sell Shop has no configured categories in sell.yml.", "#FFD166");
            return;
        }

        MenuHolder holder = new MenuHolder(MenuHolder.Screen.SELL).currencyId(cat.id());
        Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(player, "sell shop"));
        holder.setInventory(inv);
        MenuTheme.decorate(inv, player, true, false, false);

        CurrencyConfig coins = plugin.getCurrencyManager().getDefault();
        double bal = coins != null ? plugin.getEconomyBridge().getBalance(player, coins) : 0.0;

        inv.setItem(3, MenuTheme.button(plugin, Material.SUNFLOWER,
                TextUtil.label(player, "wallet balance", "#5CE1FF", true),
                List.of(TextUtil.text(coins != null ? coins.formatDouble(bal) : AmountUtil.formatNumber(bal), "#FFFFFF")),
                null));

        inv.setItem(4, MenuTheme.button(plugin, cat.icon(),
                TextUtil.label(player, cat.displayName(), cat.color(), true),
                List.of(
                        TextUtil.text("Plain ores only (skips notes & tools)", "#B0BEC5"),
                        TextUtil.label(player, "click any ore to sell all", "#7DF9FF", false)
                ), null));

        inv.setItem(5, MenuTheme.button(plugin, Material.IRON_PICKAXE,
                TextUtil.label(player, "sell hand", "#FFD166", true),
                List.of(
                        TextUtil.text("Sells the stack in your main hand", "#B0BEC5"),
                        TextUtil.label(player, "click to sell hand", "#FFD166", true)
                ), "SELL_HAND"));

        List<SellManager.SellEntry> entries = cat.entries();
        int[] slots = entries.size() <= 10 ? TEN_ITEM_SLOTS : ITEM_SLOTS;

        for (int i = 0; i < entries.size() && i < slots.length; i++) {
            SellManager.SellEntry entry = entries.get(i);
            int owned = sellManager.countMaterial(player, entry.material());
            double est = entry.unitPrice() * owned;
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty()
                    .append(TextUtil.label(player, "price: ", "#B0BEC5", false))
                    .append(TextUtil.text((coins != null ? coins.formatDouble(entry.unitPrice()) : "$" + entry.unitPrice()) + " each", "#5CE1FF")));
            lore.add(Component.empty()
                    .append(TextUtil.label(player, "in inventory: ", "#B0BEC5", false))
                    .append(TextUtil.text(String.valueOf(owned), owned > 0 ? "#55FF88" : "#B0BEC5")));
            if (owned > 0) {
                lore.add(Component.empty()
                        .append(TextUtil.label(player, "payout: ", "#B0BEC5", false))
                        .append(TextUtil.text(coins != null ? coins.formatDouble(est) : "$" + AmountUtil.formatNumber(est), "#55FF88")));
            }
            lore.add(Component.empty());
            lore.add(TextUtil.label(player, owned > 0 ? "click to sell all" : "none in inventory",
                    owned > 0 ? "#55FF88" : "#B0BEC5", owned > 0));

            inv.setItem(slots[i], MenuTheme.button(plugin, entry.material(),
                    TextUtil.text(entry.prettyName(), owned > 0 ? "#FFFFFF" : "#B0BEC5"),
                    lore, "SELL_MAT:" + entry.material().name() + ":" + cat.id()));
        }

        boolean hasMultipleCategories = sellManager.getCategories().size() > 1;
        inv.setItem(hasMultipleCategories ? 39 : 40, MenuTheme.button(plugin, Material.EMERALD,
                TextUtil.label(player, "sell all ores", "#55FF88", true),
                List.of(
                        TextUtil.text("Sells every sellable ore", "#B0BEC5"),
                        TextUtil.text("in your inventory at once", "#B0BEC5")
                ), "SELL_ALL:" + cat.id()));

        if (hasMultipleCategories) {
            SellManager.SellCategory next = sellManager.nextCategory(cat.id());
            if (next != null && !next.id().equals(cat.id())) {
                inv.setItem(41, MenuTheme.button(plugin, next.icon(),
                        TextUtil.label(player, "switch: " + next.displayName(), next.color(), true),
                        List.of(TextUtil.text("Browse " + next.entries().size() + " items", "#B0BEC5")),
                        "SELL_CAT:" + next.id()));
            }
        }

        player.openInventory(inv);
    }
}
