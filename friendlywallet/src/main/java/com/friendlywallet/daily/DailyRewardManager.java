package com.friendlywallet.daily;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.storage.PlayerProfileRecord;
import com.friendlywallet.util.ExperienceUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Built-in 7-day repeating Daily Rewards tied directly to players' SQLite login streaks.
 */
public final class DailyRewardManager {

    public record DailyTier(int day, double aurels, int xp, double milestoneBonus) {
    }

    public record ClaimStatus(int streak, int cycleDay, boolean claimedToday, String nextResetIn) {
    }

    private final FriendlyWallet plugin;
    private final List<DailyTier> tiers = new ArrayList<>();

    public DailyRewardManager(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    public void load() {
        tiers.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("daily-rewards.days");
        double[] defaultAurels = {50, 75, 100, 150, 200, 300, 500};
        int[] defaultXp = {15, 20, 30, 40, 50, 75, 120};
        double milestone = plugin.getConfig().getDouble("daily-rewards.milestone-30-day-bonus", 250.0);

        for (int day = 1; day <= 7; day++) {
            double aurels = sec != null ? sec.getDouble(day + ".aurels", defaultAurels[day - 1]) : defaultAurels[day - 1];
            int xp = sec != null ? sec.getInt(day + ".xp", defaultXp[day - 1]) : defaultXp[day - 1];
            tiers.add(new DailyTier(day, Math.max(0.0, aurels), Math.max(0, xp), day == 7 ? milestone : 0.0));
        }
    }

    public List<DailyTier> getTiers() {
        return List.copyOf(tiers);
    }

    public DailyTier tierForDay(int day) {
        int idx = Math.floorMod(Math.max(1, day) - 1, Math.max(1, tiers.size()));
        return tiers.get(idx);
    }

    public ZoneId zone() {
        return ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York"));
    }

    public String todayString() {
        return LocalDate.now(zone()).toString();
    }

    public String timeUntilReset() {
        ZonedDateTime now = ZonedDateTime.now(zone());
        ZonedDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone());
        Duration d = Duration.between(now, midnight);
        long hours = d.toHours();
        long mins = d.toMinutesPart();
        return hours + "h " + mins + "m";
    }

    public ClaimStatus statusOf(PlayerProfileRecord profile) {
        String today = todayString();
        int streak = profile != null ? Math.max(1, profile.loginStreak()) : 1;
        boolean claimed = profile != null && today.equals(profile.lastClaimDate());
        int cycleDay = Math.floorMod(streak - 1, 7) + 1;
        return new ClaimStatus(streak, cycleDay, claimed, timeUntilReset());
    }

    public boolean claim(Player player, PlayerProfileRecord profile) {
        if (!plugin.getConfig().getBoolean("daily-rewards.enabled", true)) {
            TextUtil.send(player, "Daily rewards are currently disabled.", "#FFD166");
            return false;
        }
        String today = todayString();
        boolean claimed = plugin.getDatabase().tryMarkDailyClaimSync(player.getUniqueId(), today);
        if (!claimed) {
            TextUtil.send(player, "You already claimed today's reward! Next reset in " + timeUntilReset() + ".", "#FFD166");
            return false;
        }

        int streak = profile != null ? Math.max(1, profile.loginStreak()) : 1;
        int cycleDay = Math.floorMod(streak - 1, 7) + 1;
        DailyTier reward = tierForDay(cycleDay);
        boolean isMilestone = (streak % 30 == 0);
        double bonus = isMilestone ? plugin.getConfig().getDouble("daily-rewards.milestone-30-day-bonus", 250.0) : 0.0;
        double totalAurels = reward.aurels() + bonus;

        CurrencyConfig coins = plugin.getCurrencyManager().getDefault();
        if (coins != null && totalAurels > 0 && plugin.getEconomyBridge().isAvailable(coins)) {
            double before = plugin.getEconomyBridge().getBalance(player, coins);
            String reason = isMilestone
                    ? "Daily reward (Day " + streak + " · 30d milestone)"
                    : "Daily reward (Day " + cycleDay + " · Streak " + streak + ")";
            plugin.getTagRegistry().tag(player.getUniqueId(), "FriendlyWallet", reason, Map.of("daily_day", String.valueOf(cycleDay)));
            try {
                plugin.getEconomyBridge().deposit(player, coins, totalAurels);
            } finally {
                if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
                    plugin.getTagRegistry().clearTag(player.getUniqueId());
                }
            }
            if (!plugin.getEventBridge().isHookedExcellentEconomy()) {
                plugin.getDatabase().logTransactionAsync(
                        player.getUniqueId().toString(), player.getName(), coins.id(),
                        totalAurels, 0.0, before, before + totalAurels, "FriendlyWallet", reason, "",
                        "daily_day=" + cycleDay);
            }
        }

        if (reward.xp() > 0) {
            long beforeXp = ExperienceUtil.getTotalExperience(player);
            ExperienceUtil.setTotalExperience(player, beforeXp + reward.xp());
            plugin.getDatabase().logTransactionAsync(
                    player.getUniqueId().toString(), player.getName(), "xp",
                    reward.xp(), 0.0, beforeXp, beforeXp + reward.xp(), "FriendlyWallet",
                    "Daily reward XP (Day " + cycleDay + ")", "", "daily_day=" + cycleDay);
        }

        if (plugin.getConfig().getBoolean("sounds.enabled", true)) {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.15f);
        }
        String msg = "Claimed Day " + cycleDay + " reward: +"
                + (coins != null ? coins.formatDouble(totalAurels) : "$" + totalAurels)
                + " & +" + reward.xp() + " XP!"
                + (isMilestone ? " (Includes 30-day milestone bonus!)" : "");
        TextUtil.send(player, msg, "#55FF88");
        return true;
    }
}
