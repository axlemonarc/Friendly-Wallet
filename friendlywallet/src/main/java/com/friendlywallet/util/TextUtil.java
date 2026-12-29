package com.friendlywallet.util;

import com.friendlywallet.FriendlyWallet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

/**
 * Adventure Component utilities enforcing the Friendly: New Era palette,
 * consistent single-purpose colours, optional small caps, and no default italics.
 */
public final class TextUtil {

    private TextUtil() {
    }

    public static TextColor hex(String value, TextColor fallback) {
        if (value == null || value.isBlank()) return fallback;
        String normalized = value.startsWith("#") ? value : "#" + value;
        TextColor parsed = TextColor.fromHexString(normalized);
        return parsed != null ? parsed : fallback;
    }

    public static Component text(String raw, String hexColor) {
        return Component.text(raw, hex(hexColor, TextColor.color(0xFFFFFF)))
                .decoration(TextDecoration.ITALIC, false);
    }

    public static Component label(Player viewer, String raw, String hexColor, boolean bold) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        boolean useSmallCaps = plugin.getConfig().getBoolean("display.use-small-caps-java", true);
        boolean plainBedrock = plugin.getConfig().getBoolean("display.plain-text-for-bedrock", true);
        String rendered = SmallCaps.formatFor(viewer, raw, useSmallCaps, plainBedrock);
        Component c = Component.text(rendered, hex(hexColor, TextColor.color(0xFFFFFF)))
                .decoration(TextDecoration.ITALIC, false);
        return bold ? c.decoration(TextDecoration.BOLD, true) : c;
    }

    public static Component gradient(Player viewer, String raw, String startHex, String endHex, boolean bold) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        boolean useSmallCaps = plugin.getConfig().getBoolean("display.use-small-caps-java", true);
        boolean plainBedrock = plugin.getConfig().getBoolean("display.plain-text-for-bedrock", true);
        String rendered = SmallCaps.formatFor(viewer, raw, useSmallCaps, plainBedrock);
        return gradientRaw(rendered, startHex, endHex, bold);
    }

    public static Component gradientRaw(String rendered, String startHex, String endHex, boolean bold) {
        TextColor start = hex(startHex, TextColor.color(0x5CE1FF));
        TextColor end = hex(endHex, TextColor.color(0x1E90FF));
        int len = rendered.length();
        if (len == 0) return Component.empty();

        TextComponent.Builder builder = Component.text();
        for (int i = 0; i < len; i++) {
            double t = len == 1 ? 0.0 : (double) i / (len - 1);
            int r = (int) Math.round(start.red() + (end.red() - start.red()) * t);
            int g = (int) Math.round(start.green() + (end.green() - start.green()) * t);
            int b = (int) Math.round(start.blue() + (end.blue() - start.blue()) * t);
            Component ch = Component.text(String.valueOf(rendered.charAt(i)), TextColor.color(r, g, b))
                    .decoration(TextDecoration.ITALIC, false);
            if (bold) ch = ch.decoration(TextDecoration.BOLD, true);
            builder.append(ch);
        }
        return builder.build();
    }

    /**
     * Renders a two-tone divider bar in alternating chunks of 2 characters so
     * dual-colour tiers (such as Ivory Obsidian and Obsidian Matte) stand out cleanly.
     */
    public static Component stripedDivider(String divider, String colorA, String colorB) {
        TextColor a = hex(colorA, TextColor.color(0x5CE1FF));
        TextColor b = hex(colorB, a);
        if (a.equals(b)) {
            return Component.text(divider, a).decoration(TextDecoration.ITALIC, false);
        }
        TextComponent.Builder builder = Component.text();
        for (int i = 0; i < divider.length(); i++) {
            TextColor c = ((i / 2) % 2 == 0) ? a : b;
            builder.append(Component.text(String.valueOf(divider.charAt(i)), c)
                    .decoration(TextDecoration.ITALIC, false));
        }
        return builder.build();
    }

    public static Component prefix() {
        return prefix(null);
    }

    public static Component prefix(Player viewer) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        String start = plugin.getConfig().getString("branding.title-gradient-start", "#5CE1FF");
        String end = plugin.getConfig().getString("branding.title-gradient-end", "#1E90FF");
        String accent = plugin.getConfig().getString("branding.accent-secondary", "#5CE1FF");
        String name = plugin.getConfig().getString("branding.server-name", "FRIENDLY: NEW ERA");
        return Component.empty()
                .append(gradient(viewer, name, start, end, true))
                .append(text(" » ", accent));
    }

    public static void send(Player player, String message, String hexColor) {
        player.sendMessage(prefix(player).append(text(message, hexColor)));
    }
}
