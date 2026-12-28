package com.friendlywallet.gui;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.storage.TransactionRecord;
import com.friendlywallet.util.AmountUtil;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class HistoryMenu {

    private static final int PAGE_SIZE = 28;

    private HistoryMenu() {
    }

    public static void open(Player viewer, String currencyFilter, Long fromEpoch, Long toEpoch, int page) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        String safeCurrency = (currencyFilter == null || currencyFilter.isBlank()) ? "all" : currencyFilter;
        int safePage = Math.max(0, page);

        // Privacy rule: personal History menu ALWAYS queries viewer's own UUID only.
        plugin.getDatabase().fetchTransactionsAsync(
                viewer.getUniqueId().toString(), safeCurrency, null, fromEpoch, toEpoch,
                PAGE_SIZE + 1, safePage * PAGE_SIZE
        ).thenAccept(rows -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline()) return;
            boolean hasNext = rows.size() > PAGE_SIZE;
            List<TransactionRecord> slice = hasNext ? rows.subList(0, PAGE_SIZE) : rows;

            MenuHolder holder = new MenuHolder(MenuHolder.Screen.HISTORY)
                    .currencyId(safeCurrency)
                    .fromEpoch(fromEpoch)
                    .toEpoch(toEpoch)
                    .page(safePage);
            Inventory inv = Bukkit.createInventory(holder, 54, MenuTheme.menuTitle(viewer, "history"));
            holder.setInventory(inv);
            MenuTheme.decorate(inv, viewer, true, safePage > 0, hasNext);

            inv.setItem(2, MenuTheme.button(plugin, Material.CLOCK,
                    TextUtil.label(viewer, "date filter", "#7DF9FF", true),
                    List.of(TextUtil.label(viewer, "click to filter by dd.MM.yyyy", "#B0BEC5", false)),
                    "FILTER_DATE"));

            inv.setItem(4, MenuTheme.button(plugin, Material.BOOK,
                    TextUtil.label(viewer, "page " + (safePage + 1), "#FFFFFF", true),
                    List.of(TextUtil.label(viewer, "personal transactions only", "#A5F3FF", false)),
                    null));

            inv.setItem(6, MenuTheme.button(plugin, Material.HOPPER,
                    TextUtil.label(viewer, "currency: " + safeCurrency, "#5CE1FF", true),
                    List.of(TextUtil.label(viewer, "click to cycle all / coins / xp", "#B0BEC5", false)),
                    "CYCLE_CURRENCY"));

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern(
                    plugin.getConfig().getString("time.datetime-format", "dd.MM.yyyy HH:mm"))
                    .withZone(ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York")));

            if (slice.isEmpty()) {
                inv.setItem(22, MenuTheme.button(plugin, Material.LIGHT_GRAY_DYE,
                        TextUtil.label(viewer, "no transactions found", "#B0BEC5", false),
                        List.of(TextUtil.label(viewer, "try clearing your date filter", "#7DF9FF", false)),
                        null));
            } else {
                for (int i = 0; i < slice.size(); i++) {
                    TransactionRecord tx = slice.get(i);
                    inv.setItem(MenuTheme.CONTENT_SLOTS[i], buildTxItem(plugin, viewer, tx, fmt));
                }
            }

            viewer.openInventory(inv);
        }));
    }

    static org.bukkit.inventory.ItemStack buildTxItem(FriendlyWallet plugin, Player viewer,
                                                      TransactionRecord tx, DateTimeFormatter fmt) {
        boolean positive = tx.amount() >= 0;
        String signColor = positive ? "#55FF88" : "#FF6B6B";
        String sign = positive ? "+" : "";
        String timeStr = fmt.format(Instant.ofEpochMilli(tx.timestamp()));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "time: ", "#B0BEC5", false))
                .append(TextUtil.text(timeStr, "#7DF9FF")));
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "player: ", "#B0BEC5", false))
                .append(TextUtil.text(tx.playerName(), "#A5F3FF")));
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "amount: ", "#B0BEC5", false))
                .append(TextUtil.text(sign + AmountUtil.formatNumber(tx.amount()) + " " + tx.currency(), signColor)));
        if (tx.taxAmount() > 0) {
            lore.add(Component.empty()
                    .append(TextUtil.label(viewer, "tax: ", "#B0BEC5", false))
                    .append(TextUtil.text("-" + AmountUtil.formatNumber(tx.taxAmount()), "#FF6B6B")));
        }
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "balance: ", "#B0BEC5", false))
                .append(TextUtil.text(AmountUtil.formatNumber(tx.beforeBalance()) + " → "
                        + AmountUtil.formatNumber(tx.afterBalance()), "#FFFFFF")));
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "source: ", "#B0BEC5", false))
                .append(TextUtil.text(tx.source(), "#5CE1FF")));
        lore.add(Component.empty()
                .append(TextUtil.label(viewer, "reason: ", "#B0BEC5", false))
                .append(TextUtil.text(tx.reason(), "#A5F3FF")));
        if (tx.noteId() != null && !tx.noteId().isBlank()) {
            lore.add(Component.empty()
                    .append(TextUtil.label(viewer, "note id: ", "#B0BEC5", false))
                    .append(TextUtil.text(tx.noteId(), "#7DF9FF")));
        }

        return MenuTheme.button(plugin, positive ? Material.LIME_DYE : Material.RED_DYE,
                TextUtil.text(sign + AmountUtil.formatNumber(tx.amount()) + " " + tx.currency().toUpperCase(), signColor),
                lore, null);
    }
}
