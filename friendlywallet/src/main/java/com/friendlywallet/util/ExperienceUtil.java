package com.friendlywallet.util;

import org.bukkit.entity.Player;

/**
 * Accurate vanilla total XP point calculations (avoids Bukkit's buggy getTotalExperience()).
 */
public final class ExperienceUtil {

    private ExperienceUtil() {
    }

    public static int getExpAtLevel(int level) {
        if (level <= 15) return 2 * level + 7;
        if (level <= 30) return 5 * level - 38;
        return 9 * level - 158;
    }

    public static long getTotalExperience(Player player) {
        int level = player.getLevel();
        long exp = Math.round(getExpAtLevel(level) * player.getExp());
        if (level <= 15) {
            exp += (long) level * level + 6L * level;
        } else if (level <= 30) {
            exp += (long) Math.floor(2.5 * level * level - 40.5 * level + 360.0);
        } else {
            exp += (long) Math.floor(4.5 * level * level - 162.5 * level + 2220.0);
        }
        return Math.max(0, exp);
    }

    public static void setTotalExperience(Player player, long target) {
        long clamped = Math.max(0, target);
        player.setExp(0f);
        player.setLevel(0);
        player.setTotalExperience(0);
        long remaining = clamped;
        while (remaining > 0) {
            int atLevel = getExpAtLevel(player.getLevel());
            if (remaining >= atLevel) {
                player.giveExp(atLevel);
                remaining -= atLevel;
            } else {
                player.giveExp((int) remaining);
                remaining = 0;
            }
        }
    }
}
