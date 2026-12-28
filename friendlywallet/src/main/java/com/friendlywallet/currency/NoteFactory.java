package com.friendlywallet.currency;

import com.friendlywallet.FriendlyWallet;
import com.friendlywallet.util.TextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Creates unique, single-use, tier-coloured banknotes with configurable styles.
 * Each note carries a unique ID (stack size 1) so it can only ever be redeemed once.
 */
public final class NoteFactory {

    private final FriendlyWallet plugin;
    private final NoteValidator validator;

    public NoteFactory(FriendlyWallet plugin, NoteValidator validator) {
        this.plugin = plugin;
        this.validator = validator;
    }

    public static String generateNoteId() {
        String raw = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        return "FW-" + raw.substring(0, 4) + "-" + raw.substring(4, 8);
    }

    public ItemStack createNote(Player viewer, CurrencyConfig currency, int value, String issuedToName) {
        String noteId = generateNoteId();
        long now = System.currentTimeMillis();
        NoteTier tier = currency.tierFor(value);

        ItemStack item = new ItemStack(Material.PLAYER_HEAD, 1);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta == null) return item;

        applySkullTexture(meta, tier.skullTexture());

        String typeLabel = plugin.getConfig().getString("notes.type-label", "Note");
        String formattedValue = currency.format(value);
        String accentPrimary = plugin.getConfig().getString("branding.accent-primary", "#7DF9FF");
        String muted = plugin.getConfig().getString("branding.muted-text", "#B0BEC5");
        String headerWhite = plugin.getConfig().getString("branding.header-white", "#FFFFFF");
        String negativeHex = plugin.getConfig().getString("branding.negative", "#FF6B6B");

        String billLabel = tier.hasDisplayName()
                ? tier.displayName()
                        .replace("%value%", formattedValue)
                        .replace("%currency%", currency.name())
                        .replace("%type%", typeLabel)
                        .replace("%label%", tier.label())
                : currency.name() + " " + typeLabel;

        meta.displayName(Component.empty()
                .append(TextUtil.gradientRaw(formattedValue + " ", tier.titleColor(), tier.titleGradientEnd(), true))
                .append(TextUtil.label(viewer, billLabel, tier.nameColor(), false)));

        meta.setCustomModelData(currency.modelDataBase() + tier.modelDataOffset());

        if (plugin.getConfig().getBoolean("notes.glow-effect", true)) {
            meta.addEnchant(Enchantment.LUCK_OF_THE_SEA, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        ZoneId zone = ZoneId.of(plugin.getConfig().getString("time.zone", "America/New_York"));
        String date = DateTimeFormatter.ofPattern(plugin.getConfig().getString("time.date-format", "dd.MM.yyyy"))
                .withZone(zone).format(Instant.ofEpochMilli(now));

        Component divider = TextUtil.stripedDivider(tier.resolvedDivider(), tier.borderColor(), tier.accentColor());

        List<Component> lore = new ArrayList<>();
        lore.add(divider);
        lore.add(TextUtil.gradient(viewer, plugin.getConfig().getString("branding.server-name", "FRIENDLY: NEW ERA"),
                plugin.getConfig().getString("branding.title-gradient-start", "#5CE1FF"),
                plugin.getConfig().getString("branding.title-gradient-end", "#1E90FF"), true));
        lore.add(TextUtil.label(viewer, tier.label(), tier.nameColor(), true));
        if (tier.hasFlavor()) {
            lore.add(TextUtil.label(viewer, tier.flavor(), muted, false));
        }
        lore.add(Component.empty());
        lore.add(Component.empty()
                .append(TextUtil.text("▌ ", tier.borderColor()))
                .append(TextUtil.label(viewer, "information", headerWhite, true)));
        lore.add(kv(viewer, "value", formattedValue, tier.titleColor(), muted));
        lore.add(kv(viewer, "note id", noteId, accentPrimary, muted));
        lore.add(kv(viewer, "issued", date, "#A5F3FF", muted));
        if (currency.tax().applyOnDeposit() && currency.tax().percent() > 0) {
            long taxAmount = currency.tax().calculateTax(value);
            long net = Math.max(0, value - taxAmount);
            lore.add(kv(viewer, "deposit tax", currency.tax().displayPercent()
                    + " (-" + currency.format(taxAmount) + " -> " + currency.format(net) + ")", negativeHex, muted));
        } else {
            lore.add(kv(viewer, "tax", "0%", "#55FF88", muted));
        }
        lore.add(Component.empty());
        lore.add(TextUtil.label(viewer, "right-click to redeem", tier.borderColor(), true));
        lore.add(TextUtil.label(viewer, "sneak + left-click to split", muted, false));
        lore.add(divider);
        meta.lore(lore);

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(validator.markerKey(), PersistentDataType.BYTE, (byte) 1);
        pdc.set(validator.idKey(), PersistentDataType.STRING, noteId);
        pdc.set(validator.currencyKey(), PersistentDataType.STRING, currency.id());
        pdc.set(validator.valueKey(), PersistentDataType.INTEGER, value);
        pdc.set(validator.createdKey(), PersistentDataType.LONG, now);
        pdc.set(validator.issuedToKey(), PersistentDataType.STRING, issuedToName == null ? "" : issuedToName);
        pdc.set(validator.signatureKey(), PersistentDataType.STRING,
                validator.sign(currency.id(), value, noteId, now));

        item.setItemMeta(meta);
        return item;
    }

    private Component kv(Player viewer, String key, String value, String valueHex, String mutedHex) {
        return Component.empty()
                .append(TextUtil.text("» ", valueHex))
                .append(TextUtil.label(viewer, key + ": ", mutedHex, false))
                .append(TextUtil.text(value, valueHex));
    }

    private void applySkullTexture(SkullMeta meta, String base64) {
        if (base64 == null || base64.isBlank()) return;
        try {
            String decoded = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
            int start = decoded.indexOf("\"url\":\"");
            if (start < 0) return;
            start += 7;
            int end = decoded.indexOf('"', start);
            if (end <= start) return;
            String url = decoded.substring(start, end);
            PlayerProfile profile = plugin.getServer().createPlayerProfile(
                    UUID.nameUUIDFromBytes(base64.getBytes(StandardCharsets.UTF_8)), "FriendlyWallet");
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(new URL(url));
            profile.setTextures(textures);
            meta.setOwnerProfile(profile);
        } catch (Throwable ignored) {
            // Gracefully skip invalid skull textures
        }
    }
}
