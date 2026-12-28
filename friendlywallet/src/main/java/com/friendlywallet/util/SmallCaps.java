package com.friendlywallet.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

/**
 * Converts labels to Unicode small caps for Java clients while keeping
 * numbers, punctuation, and player names clean and readable.
 * Automatically falls back to plain text for Bedrock players via Floodgate.
 */
public final class SmallCaps {

    private static final Map<Character, Character> MAP = Map.ofEntries(
            Map.entry('a', 'ᴀ'), Map.entry('b', 'ʙ'), Map.entry('c', 'ᴄ'),
            Map.entry('d', 'ᴅ'), Map.entry('e', 'ᴇ'), Map.entry('f', 'ꜰ'),
            Map.entry('g', 'ɢ'), Map.entry('h', 'ʜ'), Map.entry('i', 'ɪ'),
            Map.entry('j', 'ᴊ'), Map.entry('k', 'ᴋ'), Map.entry('l', 'ʟ'),
            Map.entry('m', 'ᴍ'), Map.entry('n', 'ɴ'), Map.entry('o', 'ᴏ'),
            Map.entry('p', 'ᴘ'), Map.entry('q', 'ǫ'), Map.entry('r', 'ʀ'),
            Map.entry('s', 'ꜱ'), Map.entry('t', 'ᴛ'), Map.entry('u', 'ᴜ'),
            Map.entry('v', 'ᴠ'), Map.entry('w', 'ᴡ'), Map.entry('x', 'x'),
            Map.entry('y', 'ʏ'), Map.entry('z', 'ᴢ')
    );

    private static Boolean floodgatePresent;
    private static Object floodgateInstance;
    private static Method isFloodgatePlayerMethod;

    private SmallCaps() {
    }

    public static String convert(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            char lower = Character.toLowerCase(c);
            out.append(MAP.getOrDefault(lower, c));
        }
        return out.toString();
    }

    public static String formatFor(Player player, String input, boolean javaSmallCaps, boolean plainBedrock) {
        if (input == null || input.isEmpty()) return "";
        if (!javaSmallCaps) return input;
        if (plainBedrock && player != null && isBedrockPlayer(player.getUniqueId())) {
            return input;
        }
        return convert(input);
    }

    public static boolean isBedrockPlayer(UUID uuid) {
        if (uuid == null) return false;
        if (floodgatePresent == null) {
            try {
                if (Bukkit.getPluginManager().getPlugin("floodgate") == null) {
                    floodgatePresent = false;
                    return false;
                }
                Class<?> apiClass = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
                Method getInstance = apiClass.getMethod("getInstance");
                floodgateInstance = getInstance.invoke(null);
                isFloodgatePlayerMethod = apiClass.getMethod("isFloodgatePlayer", UUID.class);
                floodgatePresent = true;
            } catch (Throwable ignored) {
                floodgatePresent = false;
                return false;
            }
        }
        if (!Boolean.TRUE.equals(floodgatePresent) || floodgateInstance == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isFloodgatePlayerMethod.invoke(floodgateInstance, uuid));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
