package com.friendlywallet.listener;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.gui.DailyMenu;
import com.friendlywallet.gui.DirectoryMenu;
import com.friendlywallet.gui.HistoryMenu;
import com.friendlywallet.gui.HomeMenu;
import com.friendlywallet.gui.MenuHolder;
import com.friendlywallet.gui.MenuTheme;
import com.friendlywallet.gui.ProfileMenu;
import com.friendlywallet.gui.SellMenu;
import com.friendlywallet.gui.StaffMenu;
import com.friendlywallet.gui.WithdrawMenu;
import com.friendlywallet.util.AmountUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.OptionalLong;

public final class MenuListener implements Listener {

    private final FriendlyWallet plugin;

    public MenuListener(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String action = clicked.getItemMeta().getPersistentDataContainer()
                .get(MenuTheme.actionKey(plugin), PersistentDataType.STRING);
        if (action == null || action.isBlank()) return;

        switch (action) {
            case "CLOSE" -> player.closeInventory();
            case "BACK" -> handleBack(player, holder);
            case "PAGE_PREV" -> handlePage(player, holder, -1);
            case "PAGE_NEXT" -> handlePage(player, holder, 1);
            case "OPEN_WITHDRAW" -> WithdrawMenu.openCurrencySelect(player);
            case "OPEN_SELL" -> SellMenu.open(player, "ores");
            case "OPEN_DAILY" -> DailyMenu.open(player);
            case "SELL_HAND" -> {
                plugin.getSellManager().sellHand(player);
                SellMenu.open(player, holder.currencyId());
            }
            case "CLAIM_DAILY" -> plugin.getDatabase().fetchProfileAsync(player.getUniqueId().toString())
                    .thenAccept(profile -> Bukkit.getScheduler().runTask(plugin, () -> {
                        if (!player.isOnline()) return;
                        plugin.getDailyRewardManager().claim(player, profile);
                        DailyMenu.open(player);
                    }));
            case "OPEN_HISTORY" -> HistoryMenu.open(player, "all", null, null, 0);
            case "OPEN_DIRECTORY" -> DirectoryMenu.open(player, null, 0);
            case "OPEN_MY_PROFILE" -> ProfileMenu.openBalances(player, player.getUniqueId().toString(), MenuHolder.Screen.HOME);
            case "OPEN_STAFF" -> StaffMenu.open(player, null, null, null, 0);
            case "REDEEM_ALL" -> NoteListener.redeemAllInInventory(plugin, player);
            case "CYCLE_CURRENCY" -> {
                String next = switch (String.valueOf(holder.currencyId()).toLowerCase()) {
                    case "all" -> "coins";
                    case "coins" -> "xp";
                    default -> "all";
                };
                HistoryMenu.open(player, next, holder.fromEpoch(), holder.toEpoch(), 0);
            }
            case "FILTER_DATE" -> openDateFilterDialog(player, holder);
            case "DIR_SEARCH" -> plugin.getDialogManager().promptText(
                    player, "search directory", "Enter part of a player name (leave blank to clear).",
                    "player name", holder.searchQuery(), 32,
                    query -> DirectoryMenu.open(player, query, 0));
            case "STAFF_SEARCH" -> plugin.getDialogManager().promptText(
                    player, "search staff records", "Player name, source, reason, or legacy note ID (blank = all).",
                    "search query", holder.searchQuery(), 48,
                    query -> StaffMenu.open(player, query, holder.fromEpoch(), holder.toEpoch(), 0));
            default -> handlePrefixed(player, holder, action);
        }
    }

    private void handlePrefixed(Player player, MenuHolder holder, String action) {
        if (action.startsWith("WITHDRAW_CUR:")) {
            String cid = action.substring("WITHDRAW_CUR:".length());
            plugin.getCurrencyManager().get(cid).ifPresent(c -> WithdrawMenu.openDetail(player, c));
        } else if (action.startsWith("WITHDRAW_VAL:")) {
            String[] parts = action.split(":");
            if (parts.length == 3) {
                CurrencyConfig c = plugin.getCurrencyManager().get(parts[1]).orElse(null);
                if (c != null) {
                    int val = Integer.parseInt(parts[2]);
                    plugin.executeWithdraw(player, c, val, false);
                    WithdrawMenu.openDetail(player, c);
                }
            }
        } else if (action.startsWith("WITHDRAW_CUSTOM:")) {
            String cid = action.substring("WITHDRAW_CUSTOM:".length());
            CurrencyConfig c = plugin.getCurrencyManager().get(cid).orElse(null);
            if (c == null) return;
            plugin.getDialogManager().promptText(
                    player,
                    "withdraw " + c.name().toLowerCase(),
                    "Enter amount (supports shorthand like 1k, 2.5k). Auto-splits into stackable notes.",
                    "amount",
                    "",
                    16,
                    raw -> {
                        boolean shorthand = plugin.getConfig().getBoolean("number-format.shorthand-input", true);
                        OptionalLong parsed = AmountUtil.parsePositiveWhole(raw, shorthand);
                        if (parsed.isEmpty()) {
                            TextUtil.send(player, "Please enter a valid whole positive amount.", "#FF6B6B");
                            return;
                        }
                        plugin.executeWithdraw(player, c, (int) parsed.getAsLong(),
                                plugin.getConfig().getBoolean("notes.auto-split-notes", true));
                    });
        } else if (action.startsWith("SELL_ALL:")) {
            String catId = action.substring("SELL_ALL:".length());
            plugin.getSellManager().sellAll(player);
            SellMenu.open(player, catId);
        } else if (action.startsWith("SELL_CAT:")) {
            SellMenu.open(player, action.substring("SELL_CAT:".length()));
        } else if (action.startsWith("SELL_MAT:")) {
            String[] parts = action.split(":");
            if (parts.length == 3) {
                Material mat = Material.matchMaterial(parts[1]);
                if (mat != null) {
                    plugin.getSellManager().sellMaterial(player, mat);
                }
                SellMenu.open(player, parts[2]);
            }
        } else if (action.startsWith("OPEN_PROFILE:")) {
            MenuHolder.Screen origin = holder.screen() == MenuHolder.Screen.DIRECTORY
                    ? MenuHolder.Screen.DIRECTORY : MenuHolder.Screen.HOME;
            ProfileMenu.openBalances(player, action.substring("OPEN_PROFILE:".length()), origin);
        } else if (action.startsWith("PROFILE_STATS:")) {
            ProfileMenu.openStats(player, action.substring("PROFILE_STATS:".length()), holder.returnScreen());
        } else if (action.startsWith("STAFF_SEARCH_USER:")) {
            StaffMenu.open(player, action.substring("STAFF_SEARCH_USER:".length()), null, null, 0);
        }
    }

    private void handleBack(Player player, MenuHolder holder) {
        switch (holder.screen()) {
            case WITHDRAW_DETAIL -> WithdrawMenu.openCurrencySelect(player);
            case PROFILE_STATS -> ProfileMenu.openBalances(player, holder.targetUuid(), holder.returnScreen());
            case PROFILE_BALANCES -> {
                if (holder.returnScreen() == MenuHolder.Screen.DIRECTORY) {
                    DirectoryMenu.open(player, null, 0);
                } else {
                    HomeMenu.open(player);
                }
            }
            default -> HomeMenu.open(player);
        }
    }

    private void handlePage(Player player, MenuHolder holder, int delta) {
        int next = Math.max(0, holder.page() + delta);
        switch (holder.screen()) {
            case HISTORY -> HistoryMenu.open(player, holder.currencyId(), holder.fromEpoch(), holder.toEpoch(), next);
            case DIRECTORY -> DirectoryMenu.open(player, holder.searchQuery(), next);
            case STAFF -> StaffMenu.open(player, holder.searchQuery(), holder.fromEpoch(), holder.toEpoch(), next);
            default -> {
            }
        }
    }

    private void openDateFilterDialog(Player player, MenuHolder holder) {
        ZoneId zone = ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York"));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        plugin.getDialogManager().promptText(
                player, "date filter", "Enter date as dd.MM.yyyy (or leave blank to clear).",
                "date (dd.MM.yyyy)", "", 16,
                raw -> {
                    Long from = null;
                    Long to = null;
                    if (!raw.isBlank()) {
                        try {
                            LocalDate d = LocalDate.parse(raw, fmt);
                            from = d.atStartOfDay(zone).toInstant().toEpochMilli();
                            to = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L;
                        } catch (DateTimeParseException e) {
                            TextUtil.send(player, "Invalid date format. Use dd.MM.yyyy (e.g. 28.12.2026).", "#FF6B6B");
                            return;
                        }
                    }
                    if (holder.screen() == MenuHolder.Screen.STAFF) {
                        StaffMenu.open(player, holder.searchQuery(), from, to, 0);
                    } else {
                        HistoryMenu.open(player, holder.currencyId(), from, to, 0);
                    }
                });
    }
}
