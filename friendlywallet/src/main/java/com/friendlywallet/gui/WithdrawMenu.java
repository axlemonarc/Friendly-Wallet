package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.currency.NoteTier;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class WithdrawMenu {

    private static final int[] AUREL_DENOM_SLOTS = {20, 21, 22, 23, 24, 30, 31, 32};
    private static final int[] XP_DENOM_SLOTS = {20, 21, 23, 24};

    private WithdrawMenu() {
    }

    public static void openCurrencySelect(Player player) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        MenuHolder holder = new MenuHolder(MenuHolder.Screen.WITHDRAW_SELECT);
        Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(player, "withdraw"));
        holder.setInventory(inv);
        MenuTheme.decorate(inv, player, true, false, false);

        inv.setItem(4, MenuTheme.button(plugin, Material.NETHER_STAR,
                TextUtil.label(player, "choose currency", "#FFFFFF", true),
                List.of(TextUtil.label(player, "select which wallet to withdraw from", "#B0BEC5", false)),
                null));

        List<CurrencyConfig> list = new ArrayList<>(plugin.getCurrencyManager().getAllEnabled().values());
        int[] slots = list.size() == 1 ? new int[]{22} : list.size() == 2 ? new int[]{21, 23} : new int[]{20, 22, 24};

        for (int i = 0; i < list.size() && i < slots.length; i++) {
            CurrencyConfig c = list.get(i);
            double bal = plugin.getEconomyBridge().getBalance(player, c);
            String accent = c.id().equals("xp") ? "#55FF99" : "#5CE1FF";
            Material mat = c.id().equals("xp") ? Material.EXPERIENCE_BOTTLE : Material.SUNFLOWER;
            List<Component> lore = new ArrayList<>();
            lore.add(Component.empty()
                    .append(TextUtil.label(player, "balance: ", "#B0BEC5", false))
                    .append(TextUtil.text(c.formatDouble(bal), accent)));
            if (c.tax().applyOnDeposit() && c.tax().percent() > 0) {
                lore.add(Component.empty()
                        .append(TextUtil.label(player, "deposit tax: ", "#B0BEC5", false))
                        .append(TextUtil.text(c.tax().displayPercent(), "#FF6B6B")));
            } else {
                lore.add(Component.empty()
                        .append(TextUtil.label(player, "tax: ", "#B0BEC5", false))
                        .append(TextUtil.text("0%", "#55FF88")));
            }
            lore.add(Component.empty());
            lore.add(TextUtil.label(player, "click to view denominations", "#7DF9FF", true));
            inv.setItem(slots[i], MenuTheme.button(plugin, mat,
                    TextUtil.label(player, c.namePlural(), accent, true), lore, "WITHDRAW_CUR:" + c.id()));
        }

        player.openInventory(inv);
    }

    public static void openDetail(Player player, CurrencyConfig currency) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        MenuHolder holder = new MenuHolder(MenuHolder.Screen.WITHDRAW_DETAIL).currencyId(currency.id());
        Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(player, currency.name() + " notes"));
        holder.setInventory(inv);
        MenuTheme.decorate(inv, player, true, false, false);

        double bal = plugin.getEconomyBridge().getBalance(player, currency);
        String accent = currency.id().equals("xp") ? "#55FF99" : "#5CE1FF";

        List<Component> infoLore = new ArrayList<>();
        infoLore.add(Component.empty()
                .append(TextUtil.label(player, "balance: ", "#B0BEC5", false))
                .append(TextUtil.text(currency.formatDouble(bal), accent)));
        infoLore.add(Component.empty()
                .append(TextUtil.label(player, "deposit tax: ", "#B0BEC5", false))
                .append(TextUtil.text(currency.tax().applyOnDeposit() ? currency.tax().displayPercent() : "0%",
                        currency.tax().applyOnDeposit() && currency.tax().percent() > 0 ? "#FF6B6B" : "#55FF88")));
        infoLore.add(TextUtil.label(player, "every note has a unique id", "#A5F3FF", false));

        inv.setItem(4, MenuTheme.button(plugin, Material.GOLD_INGOT,
                TextUtil.label(player, currency.name() + " wallet", "#FFFFFF", true), infoLore, null));

        List<Integer> denoms = currency.denominations();
        int[] slots = denoms.size() <= 4 ? XP_DENOM_SLOTS : AUREL_DENOM_SLOTS;

        String typeLabel = plugin.getConfig().getString("notes.type-label", "Note");
        for (int i = 0; i < denoms.size() && i < slots.length; i++) {
            int val = denoms.get(i);
            NoteTier tier = currency.tierFor(val);
            List<Component> lore = new ArrayList<>();
            lore.add(TextUtil.label(player, tier.label(), tier.nameColor(), true));
            if (tier.hasFlavor()) {
                lore.add(TextUtil.label(player, tier.flavor(), "#B0BEC5", false));
            }
            if (currency.tax().applyOnDeposit() && currency.tax().percent() > 0) {
                long tax = currency.tax().calculateTax(val);
                long net = Math.max(0, val - tax);
                lore.add(Component.empty()
                        .append(TextUtil.label(player, "redeems for: ", "#B0BEC5", false))
                        .append(TextUtil.text(currency.format(net) + " (-" + currency.format(tax) + " tax)", "#FF6B6B")));
            }
            lore.add(Component.empty());
            lore.add(TextUtil.label(player, "click to withdraw 1 note", tier.borderColor(), true));
            String billLabel = tier.hasDisplayName()
                    ? tier.displayName()
                            .replace("%value%", currency.format(val))
                            .replace("%currency%", currency.name())
                            .replace("%type%", typeLabel)
                            .replace("%label%", tier.label())
                    : currency.name() + " " + typeLabel;
            Component buttonTitle = Component.empty()
                    .append(TextUtil.gradientRaw(currency.format(val) + " ", tier.titleColor(), tier.titleGradientEnd(), true))
                    .append(TextUtil.label(player, billLabel, tier.nameColor(), false));
            inv.setItem(slots[i], MenuTheme.button(plugin, Material.PAPER,
                    buttonTitle,
                    lore, "WITHDRAW_VAL:" + currency.id() + ":" + val));
        }

        inv.setItem(39, MenuTheme.button(plugin, Material.NAME_TAG,
                TextUtil.label(player, "custom amount", "#7DF9FF", true),
                List.of(
                        TextUtil.label(player, "opens paper input popup", "#B0BEC5", false),
                        TextUtil.label(player, "auto-splits into tiered notes", "#A5F3FF", false)
                ), "WITHDRAW_CUSTOM:" + currency.id()));

        inv.setItem(41, MenuTheme.button(plugin, Material.EMERALD,
                TextUtil.label(player, "redeem all notes", "#55FF88", true),
                List.of(
                        TextUtil.label(player, "deposits every valid note", "#B0BEC5", false),
                        TextUtil.label(player, "in your inventory", "#B0BEC5", false)
                ), "REDEEM_ALL"));

        player.openInventory(inv);
    }
}
