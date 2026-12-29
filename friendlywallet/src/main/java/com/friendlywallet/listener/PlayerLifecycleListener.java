package com.friendlywallet.listener;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.currency.CurrencyConfig;
import com.friendlywallet.util.ExperienceUtil;
import com.friendlywallet.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.ZoneId;

/**
 * Updates joined player records, login streaks, and Bukkit stats in SQLite.
 */
public final class PlayerLifecycleListener implements Listener {

    private final FriendlyWallet plugin;

    public PlayerLifecycleListener(FriendlyWallet plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
        double bal = coins != null ? plugin.getEconomyBridge().getBalance(p, coins) : 0.0;
        long xp = ExperienceUtil.getTotalExperience(p);
        ZoneId zone = ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York"));
        boolean streakOn = plugin.getConfig().getBoolean("login-streak.enabled", true);

        plugin.getDatabase().recordJoinAndStreakAsync(
                p.getUniqueId(), p.getName(), p.getFirstPlayed(), bal, xp, zone, streakOn
        ).thenAccept(streak -> Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;

            // Migrate any verified legacy v1.0 unique-ID notes into stackable 1.1.0 notes when expiry is disabled
            boolean migrated = false;
            org.bukkit.inventory.ItemStack[] contents = p.getInventory().getStorageContents();
            for (org.bukkit.inventory.ItemStack item : contents) {
                if (item != null && plugin.getNoteValidator().migrateLegacyToStackable(item, p)) {
                    migrated = true;
                }
            }
            if (migrated) {
                p.getInventory().setStorageContents(contents);
            }

            if (streakOn && plugin.getConfig().getBoolean("login-streak.notify-on-join", true)) {
                TextUtil.send(p, "Daily login streak: " + streak + (streak == 1 ? " day!" : " days!"), "#FFD166");
            }

            if (plugin.getConfig().getBoolean("daily-rewards.enabled", true)
                    && plugin.getConfig().getBoolean("daily-rewards.notify-on-join", true)) {
                plugin.getDatabase().fetchProfileAsync(p.getUniqueId().toString()).thenAccept(profile -> {
                    if (profile == null) return;
                    if (!plugin.getDailyRewardManager().statusOf(profile).claimedToday()) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (p.isOnline()) {
                                TextUtil.send(p, "Your daily reward is ready! Run /friendlywallet daily (or /fw daily) to claim it.", "#55FF88");
                            }
                        });
                    }
                });
            }
        }, 40L));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        syncPlayer(event.getPlayer());
    }

    public void syncPlayer(Player p) {
        CurrencyConfig coins = plugin.getCurrencyManager().get("coins").orElse(null);
        double bal = coins != null ? plugin.getEconomyBridge().getBalance(p, coins) : 0.0;
        long xp = ExperienceUtil.getTotalExperience(p);
        long playtime = safeStat(p, Statistic.PLAY_ONE_MINUTE);
        long mobKills = safeStat(p, Statistic.MOB_KILLS);
        long playerKills = safeStat(p, Statistic.PLAYER_KILLS);
        long deaths = safeStat(p, Statistic.DEATHS);
        long distanceCm = safeStat(p, Statistic.WALK_ONE_CM)
                + safeStat(p, Statistic.SPRINT_ONE_CM)
                + safeStat(p, Statistic.SWIM_ONE_CM)
                + safeStat(p, Statistic.FLY_ONE_CM)
                + safeStat(p, Statistic.BOAT_ONE_CM);
        long blocksMined = 0L;
        for (Material m : Material.values()) {
            if (m.isBlock() && !m.isAir()) {
                try {
                    blocksMined += p.getStatistic(Statistic.MINE_BLOCK, m);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        plugin.getDatabase().syncStatsAsync(
                p.getUniqueId(), p.getName(), bal, xp,
                playtime, mobKills, playerKills, distanceCm, deaths, blocksMined);
    }

    private long safeStat(Player p, Statistic stat) {
        try {
            return p.getStatistic(stat);
        } catch (IllegalArgumentException e) {
            return 0L;
        }
    }
}
