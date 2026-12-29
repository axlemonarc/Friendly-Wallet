package com.friendlywallet;

import com.friendlywallet.command.FriendlyWalletCommand;
import com.friendlywallet.currency.CurrencyBackend;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.currency.CurrencyManager;
import com.friendlywallet.currency.DenominationCalculator;
import com.friendlywallet.currency.NoteFactory;
import com.friendlywallet.currency.NoteValidator;
import com.friendlywallet.daily.DailyRewardManager;
import com.friendlywallet.dialog.DialogManager;
import com.friendlywallet.economy.EconomyBridge;
import com.friendlywallet.economy.EconomyEventBridge;
import com.friendlywallet.economy.TagRegistry;
import com.friendlywallet.listener.MenuListener;
import com.friendlywallet.listener.NoteListener;
import com.friendlywallet.listener.PlayerLifecycleListener;
import com.friendlywallet.sell.SellManager;
import com.friendlywallet.storage.SqliteDatabase;
import com.friendlywallet.util.ExperienceUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FriendlyWallet extends JavaPlugin {

    private static FriendlyWallet instance;

    private CurrencyManager currencyManager;
    private NoteValidator noteValidator;
    private NoteFactory noteFactory;
    private SqliteDatabase database;
    private TagRegistry tagRegistry;
    private EconomyBridge economyBridge;
    private EconomyEventBridge eventBridge;
    private DialogManager dialogManager;
    private SellManager sellManager;
    private DailyRewardManager dailyRewardManager;
    private PlayerLifecycleListener lifecycleListener;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        currencyManager = new CurrencyManager();
        currencyManager.load(this);

        noteValidator = new NoteValidator(this);
        noteFactory = new NoteFactory(this, noteValidator);

        database = new SqliteDatabase(this);
        try {
            database.init();
        } catch (SQLException e) {
            getLogger().severe("Failed to initialize SQLite database: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        tagRegistry = new TagRegistry(getConfig().getInt("economy.tag-ttl-seconds", 5));
        economyBridge = new EconomyBridge(this);
        eventBridge = new EconomyEventBridge(this);
        dialogManager = new DialogManager(this);
        sellManager = new SellManager(this);
        sellManager.load();
        dailyRewardManager = new DailyRewardManager(this);
        dailyRewardManager.load();
        lifecycleListener = new PlayerLifecycleListener(this);

        eventBridge.register();
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new NoteListener(this), this);
        getServer().getPluginManager().registerEvents(lifecycleListener, this);
        getServer().getPluginManager().registerEvents(dialogManager, this);

        PluginCommand cmd = getCommand("friendlywallet");
        if (cmd != null) {
            FriendlyWalletCommand executor = new FriendlyWalletCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        // Sync online player balances & stats every 5 minutes
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                lifecycleListener.syncPlayer(p);
            }
        }, 20L * 300L, 20L * 300L);

        getLogger().info("FriendlyWallet enabled. Currencies loaded: "
                + currencyManager.getAllEnabled().keySet());
    }

    @Override
    public void onDisable() {
        if (lifecycleListener != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                lifecycleListener.syncPlayer(p);
            }
        }
        if (database != null) {
            database.closeAndFlush();
        }
        getLogger().info("FriendlyWallet disabled and SQLite flushed.");
    }

    public boolean executeWithdraw(Player player, CurrencyConfig currency, int amount, boolean autoSplit) {
        if (amount <= 0) {
            TextUtil.send(player, "Please enter a positive amount.", "#FF6B6B");
            return false;
        }
        if (!currency.isWorldAllowed(player.getWorld().getName())) {
            TextUtil.send(player, "You cannot withdraw " + currency.name() + " notes in this world.", "#FF6B6B");
            return false;
        }
        if (!economyBridge.isAvailable(currency)) {
            TextUtil.send(player, currency.name() + " backend is currently unavailable.", "#FF6B6B");
            return false;
        }

        long tax = currency.tax().applyOnWithdraw() ? currency.tax().calculateTax(amount) : 0L;
        long totalDeduct = amount + tax;

        if (!economyBridge.has(player, currency, totalDeduct)) {
            TextUtil.send(player, "Insufficient balance.", "#FF6B6B");
            return false;
        }

        Map<Integer, Integer> breakdown = new LinkedHashMap<>();
        int totalNotes;
        if (autoSplit) {
            breakdown.putAll(DenominationCalculator.calculate(amount, currency.denominations()));
            totalNotes = DenominationCalculator.totalNoteCount(breakdown);
            int maxNotes = getConfig().getInt("limits.max-notes-per-withdraw", 512);
            if (maxNotes > 0 && totalNotes > maxNotes) {
                TextUtil.send(player, "That withdrawal creates " + totalNotes
                        + " notes (limit " + maxNotes + "). Withdraw a smaller amount.", "#FF6B6B");
                return false;
            }
        } else {
            breakdown.put(amount, 1);
            totalNotes = 1;
        }

        double before = economyBridge.getBalance(player, currency);
        String reason = "Withdrew " + totalNotes + (totalNotes == 1 ? " note" : " notes")
                + " (" + currency.format(amount) + ")";

        tagRegistry.tag(player.getUniqueId(), "FriendlyWallet", reason, Map.of(
                "tax_amount", String.valueOf(tax),
                "note_count", String.valueOf(totalNotes),
                "internal_transfer", "true"
        ));
        boolean withdrawn;
        try {
            withdrawn = economyBridge.withdraw(player, currency, totalDeduct);
        } finally {
            if (currency.backend() == CurrencyBackend.XP || !eventBridge.isHookedExcellentEconomy()) {
                tagRegistry.clearTag(player.getUniqueId());
            }
        }

        if (!withdrawn) {
            TextUtil.send(player, "Withdrawal failed — balance unchanged.", "#FF6B6B");
            return false;
        }

        for (Map.Entry<Integer, Integer> entry : breakdown.entrySet()) {
            int denom = entry.getKey();
            int remaining = entry.getValue();
            while (remaining > 0) {
                int stackSize = Math.min(64, remaining);
                ItemStack note = noteFactory.createNote(player, currency, denom, stackSize);
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(note);
                overflow.values().forEach(s -> player.getWorld().dropItemNaturally(player.getLocation(), s));
                remaining -= stackSize;
            }
        }

        if (currency.backend() == CurrencyBackend.XP || !eventBridge.isHookedExcellentEconomy()) {
            double after = currency.backend() == CurrencyBackend.XP
                    ? ExperienceUtil.getTotalExperience(player) : Math.max(0.0, before - totalDeduct);
            database.logTransactionAsync(
                    player.getUniqueId().toString(), player.getName(), currency.id(),
                    -totalDeduct, tax, before, after, "FriendlyWallet", reason, "",
                    "notes=" + totalNotes + "; internal_transfer=true");
        }

        if (getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1.0f, 1.0f);
        }
        TextUtil.send(player, "Withdrew " + currency.format(amount) + " (" + totalNotes
                + (totalNotes == 1 ? " note)." : " stackable notes)."), "#55FF88");
        return true;
    }

    public static FriendlyWallet getInstance() { return instance; }
    public CurrencyManager getCurrencyManager() { return currencyManager; }
    public NoteValidator getNoteValidator() { return noteValidator; }
    public NoteFactory getNoteFactory() { return noteFactory; }
    public SqliteDatabase getDatabase() { return database; }
    public TagRegistry getTagRegistry() { return tagRegistry; }
    public EconomyBridge getEconomyBridge() { return economyBridge; }
    public EconomyEventBridge getEventBridge() { return eventBridge; }
    public DialogManager getDialogManager() { return dialogManager; }
    public SellManager getSellManager() { return sellManager; }
    public DailyRewardManager getDailyRewardManager() { return dailyRewardManager; }
}
