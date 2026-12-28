package com.friendlywallet.economy;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyBackend;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.util.ExperienceUtil;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Unified read/write balance bridge supporting Vault (backed by ExcellentEconomy 2.8.0)
 * and vanilla Minecraft Experience points.
 */
public final class EconomyBridge {

    private final FriendlyWallet plugin;
    private Economy vaultEconomy;

    public EconomyBridge(FriendlyWallet plugin) {
        this.plugin = plugin;
        setupVault();
    }

    public boolean setupVault() {
        try {
            if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
                vaultEconomy = null;
                return false;
            }
            RegisteredServiceProvider<Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(Economy.class);
            vaultEconomy = (rsp != null) ? rsp.getProvider() : null;
            return vaultEconomy != null;
        } catch (Throwable t) {
            vaultEconomy = null;
            return false;
        }
    }

    public boolean isAvailable(CurrencyConfig currency) {
        if (currency == null) return false;
        return switch (currency.backend()) {
            case VAULT -> vaultEconomy != null || setupVault();
            case XP -> true;
            case PLAYERPOINTS -> false;
        };
    }

    public double getBalance(OfflinePlayer target, CurrencyConfig currency) {
        if (target == null || currency == null) return 0.0;
        return switch (currency.backend()) {
            case VAULT -> (vaultEconomy != null || setupVault()) ? vaultEconomy.getBalance(target) : 0.0;
            case XP -> target.isOnline() && target.getPlayer() != null
                    ? ExperienceUtil.getTotalExperience(target.getPlayer()) : 0.0;
            case PLAYERPOINTS -> 0.0;
        };
    }

    public boolean has(Player player, CurrencyConfig currency, double amount) {
        return getBalance(player, currency) >= amount;
    }

    public boolean withdraw(Player player, CurrencyConfig currency, double amount) {
        if (player == null || currency == null || amount <= 0.0) return false;
        return switch (currency.backend()) {
            case VAULT -> {
                if (vaultEconomy == null && !setupVault()) yield false;
                EconomyResponse res = vaultEconomy.withdrawPlayer(player, amount);
                yield res.transactionSuccess();
            }
            case XP -> {
                long current = ExperienceUtil.getTotalExperience(player);
                long take = (long) Math.ceil(amount);
                if (current < take) yield false;
                ExperienceUtil.setTotalExperience(player, current - take);
                yield true;
            }
            case PLAYERPOINTS -> false;
        };
    }

    public boolean deposit(Player player, CurrencyConfig currency, double amount) {
        if (player == null || currency == null || amount <= 0.0) return false;
        return switch (currency.backend()) {
            case VAULT -> {
                if (vaultEconomy == null && !setupVault()) yield false;
                EconomyResponse res = vaultEconomy.depositPlayer(player, amount);
                yield res.transactionSuccess();
            }
            case XP -> {
                long current = ExperienceUtil.getTotalExperience(player);
                long add = (long) Math.floor(amount);
                ExperienceUtil.setTotalExperience(player, current + add);
                yield true;
            }
            case PLAYERPOINTS -> false;
        };
    }
}
