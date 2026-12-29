package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.daily.DailyRewardManager;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Symmetric 6x9 Daily Rewards menu tied directly to the player's SQLite login streak.
 */
public final class DailyMenu {

    private static final int[] DAY_SLOTS = {19, 20, 21, 22, 23, 24, 25};

    private DailyMenu() {
    }

    public static void open(Player player) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        plugin.getDatabase().fetchProfileAsync(player.getUniqueId().toString()).thenAccept(profile ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) return;
                    DailyRewardManager mgr = plugin.getDailyRewardManager();
                    DailyRewardManager.ClaimStatus status = mgr.statusOf(profile);
                    CurrencyConfig coins = plugin.getCurrencyManager().getDefault();

                    MenuHolder holder = new MenuHolder(MenuHolder.Screen.DAILY);
                    Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(player, "daily rewards"));
                    holder.setInventory(inv);
                    MenuTheme.decorate(inv, player, true, false, false);

                    inv.setItem(4, MenuTheme.button(plugin, Material.NETHER_STAR,
                            TextUtil.label(player, "login streak: " + status.streak() + (status.streak() == 1 ? " day" : " days"), "#FFD166", true),
                            List.of(
                                    TextUtil.text("Cycle Day " + status.cycleDay() + " of 7", "#A5F3FF"),
                                    TextUtil.text("Next reset in " + status.nextResetIn(), "#B0BEC5"),
                                    TextUtil.text("Every 30-day streak adds a bonus!", "#55FF88")
                            ), null));

                    List<DailyRewardManager.DailyTier> tiers = mgr.getTiers();
                    for (int i = 0; i < tiers.size() && i < DAY_SLOTS.length; i++) {
                        DailyRewardManager.DailyTier tier = tiers.get(i);
                        int day = tier.day();
                        boolean past = day < status.cycleDay() || (day == status.cycleDay() && status.claimedToday());
                        boolean readyNow = day == status.cycleDay() && !status.claimedToday();

                        Material mat = past ? Material.LIME_STAINED_GLASS_PANE
                                : readyNow ? Material.GOLD_BLOCK : Material.CHEST_MINECART;
                        String titleColor = past ? "#55FF88" : readyNow ? "#FFD166" : "#B0BEC5";
                        List<Component> lore = new ArrayList<>();
                        lore.add(TextUtil.text("» +" + (coins != null ? coins.formatDouble(tier.aurels()) : "$" + tier.aurels()), "#5CE1FF"));
                        lore.add(TextUtil.text("» +" + tier.xp() + " XP", "#55FF99"));
                        if (day == 7 && tier.milestoneBonus() > 0) {
                            lore.add(TextUtil.text("» 30d streak bonus: +" + (coins != null ? coins.formatDouble(tier.milestoneBonus()) : "$" + tier.milestoneBonus()), "#FFD166"));
                        }
                        lore.add(Component.empty());
                        if (past) lore.add(TextUtil.label(player, "claimed", "#55FF88", true));
                        else if (readyNow) lore.add(TextUtil.label(player, "ready to claim!", "#FFD166", true));
                        else lore.add(TextUtil.label(player, "locked", "#B0BEC5", false));

                        ItemStack item = MenuTheme.button(plugin, mat,
                                TextUtil.label(player, "day " + day, titleColor, true),
                                lore, readyNow ? "CLAIM_DAILY" : null);
                        if (readyNow) {
                            ItemMeta meta = item.getItemMeta();
                            if (meta != null) {
                                meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
                                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
                                item.setItemMeta(meta);
                            }
                        }
                        inv.setItem(DAY_SLOTS[i], item);
                    }

                    inv.setItem(31, MenuTheme.button(plugin,
                            status.claimedToday() ? Material.GRAY_DYE : Material.EMERALD,
                            TextUtil.label(player, status.claimedToday() ? "already claimed today" : "claim today's reward",
                                    status.claimedToday() ? "#B0BEC5" : "#55FF88", true),
                            List.of(status.claimedToday()
                                    ? TextUtil.text("Come back in " + status.nextResetIn(), "#7DF9FF")
                                    : TextUtil.text("Direct wallet payout · 0% tax", "#A5F3FF")),
                            status.claimedToday() ? null : "CLAIM_DAILY"));

                    player.openInventory(inv);
                }));
    }
}
