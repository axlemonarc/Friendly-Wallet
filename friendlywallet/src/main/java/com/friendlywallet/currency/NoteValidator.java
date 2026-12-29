package com.friendlywallet.currency;

import com.friendlywallet.FriendlyWallet;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/**
 * Cryptographic HMAC-SHA256 verification for stackable FriendlyWallet banknotes.
 * - When expiry-days <= 0: signs "currencyId:value" so identical notes stack up to 64.
 * - When expiry-days > 0: signs "currencyId:value:createdAt" to enforce expiry safely.
 */
public final class NoteValidator {

    private static final String ALGO = "HmacSHA256";

    private final FriendlyWallet plugin;
    private final NamespacedKey markerKey;
    private final NamespacedKey currencyKey;
    private final NamespacedKey valueKey;
    private final NamespacedKey createdKey;
    private final NamespacedKey signatureKey;
    // Legacy v1.0 keys kept only so pre-1.1.0 notes can be verified and stripped safely on join.
    private final NamespacedKey legacyIdKey;
    private final NamespacedKey legacyIssuedToKey;
    private byte[] secretKey;

    public NoteValidator(FriendlyWallet plugin) {
        this.plugin = plugin;
        this.markerKey = new NamespacedKey(plugin, "fw_note");
        this.currencyKey = new NamespacedKey(plugin, "fw_currency");
        this.valueKey = new NamespacedKey(plugin, "fw_value");
        this.createdKey = new NamespacedKey(plugin, "fw_created");
        this.signatureKey = new NamespacedKey(plugin, "fw_signature");
        this.legacyIdKey = new NamespacedKey(plugin, "fw_note_id");
        this.legacyIssuedToKey = new NamespacedKey(plugin, "fw_issued_to");
        loadSecret();
    }

    public void loadSecret() {
        String stored = plugin.getConfig().getString("security.secret", "");
        if (stored == null || stored.isBlank()) {
            byte[] fresh = new byte[32];
            new SecureRandom().nextBytes(fresh);
            plugin.getConfig().set("security.secret", Base64.getEncoder().encodeToString(fresh));
            plugin.saveConfig();
            this.secretKey = fresh;
            plugin.getLogger().info("Generated a fresh note-signing secret key.");
        } else {
            this.secretKey = Base64.getDecoder().decode(stored);
        }
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance(ALGO);
            mac.init(new SecretKeySpec(secretKey, ALGO));
            return Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign FriendlyWallet note", e);
        }
    }

    public String sign(String currencyId, int value) {
        return hmac(currencyId + ":" + value);
    }

    public String signWithTimestamp(String currencyId, int value, long createdAt) {
        return hmac(currencyId + ":" + value + ":" + createdAt);
    }

    private String legacySign(String currencyId, int value, String noteId, long createdAt) {
        return hmac(currencyId + ":" + value + ":" + noteId + ":" + createdAt);
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public boolean isAnyNoteMarker(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(markerKey, PersistentDataType.BYTE);
    }

    public Optional<NoteInfo> validate(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return Optional.empty();
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return Optional.empty();

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (!pdc.has(markerKey, PersistentDataType.BYTE)
                || !pdc.has(currencyKey, PersistentDataType.STRING)
                || !pdc.has(valueKey, PersistentDataType.INTEGER)
                || !pdc.has(signatureKey, PersistentDataType.STRING)) {
            return Optional.empty();
        }

        String currencyId = pdc.get(currencyKey, PersistentDataType.STRING);
        Integer value = pdc.get(valueKey, PersistentDataType.INTEGER);
        String sig = pdc.get(signatureKey, PersistentDataType.STRING);
        if (currencyId == null || value == null || value <= 0 || sig == null) {
            return Optional.empty();
        }

        Optional<CurrencyConfig> currencyOpt = plugin.getCurrencyManager().get(currencyId);
        if (currencyOpt.isEmpty()) return Optional.empty();
        CurrencyConfig currency = currencyOpt.get();

        // Timeless stackable note signature
        if (constantTimeEquals(sig, sign(currencyId, value))) {
            if (currency.expiryDays() > 0 && pdc.has(createdKey, PersistentDataType.LONG)) {
                long createdAt = pdc.getOrDefault(createdKey, PersistentDataType.LONG, 0L);
                return Optional.of(new NoteInfo(currency, value, createdAt));
            }
            return Optional.of(new NoteInfo(currency, value, 0L));
        }

        // Timestamped note signature (when expiry-days > 0)
        if (pdc.has(createdKey, PersistentDataType.LONG)) {
            long createdAt = pdc.getOrDefault(createdKey, PersistentDataType.LONG, 0L);
            if (constantTimeEquals(sig, signWithTimestamp(currencyId, value, createdAt))) {
                return Optional.of(new NoteInfo(currency, value, createdAt));
            }
        }

        // Verify legacy v1.0 unique-ID signature so old player notes remain redeemable
        if (pdc.has(legacyIdKey, PersistentDataType.STRING) && pdc.has(createdKey, PersistentDataType.LONG)) {
            String legacyId = pdc.get(legacyIdKey, PersistentDataType.STRING);
            long createdAt = pdc.getOrDefault(createdKey, PersistentDataType.LONG, 0L);
            if (legacyId != null && constantTimeEquals(sig, legacySign(currencyId, value, legacyId, createdAt))) {
                return Optional.of(new NoteInfo(currency, value, currency.expiryDays() > 0 ? createdAt : 0L));
            }
        }

        return Optional.empty();
    }

    /**
     * Re-signs verified legacy v1.0 notes without note-ID/owner/timestamp metadata when
     * expiry is disabled, allowing older banknotes to stack cleanly with 1.1.0 notes.
     */
    public boolean migrateLegacyToStackable(ItemStack item, org.bukkit.entity.Player viewer) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (!pdc.has(legacyIdKey, PersistentDataType.STRING) && !pdc.has(legacyIssuedToKey, PersistentDataType.STRING)) {
            return false;
        }
        Optional<NoteInfo> infoOpt = validate(item);
        if (infoOpt.isEmpty()) return false;
        NoteInfo info = infoOpt.get();
        if (info.currency().expiryDays() > 0) return false;

        ItemStack fresh = plugin.getNoteFactory().createNote(viewer, info.currency(), info.value());
        fresh.setAmount(item.getAmount());
        item.setItemMeta(fresh.getItemMeta());
        return true;
    }

    public boolean isExpired(NoteInfo info) {
        int days = info.currency().expiryDays();
        if (days <= 0 || info.createdAt() <= 0L) return false;
        return System.currentTimeMillis() > info.createdAt() + days * 86_400_000L;
    }

    public long daysRemaining(NoteInfo info) {
        int days = info.currency().expiryDays();
        if (days <= 0 || info.createdAt() <= 0L) return -1L;
        long expiresAt = info.createdAt() + days * 86_400_000L;
        long diffMs = expiresAt - System.currentTimeMillis();
        return diffMs <= 0 ? 0L : (long) Math.ceil(diffMs / 86_400_000.0);
    }

    public NamespacedKey markerKey() { return markerKey; }
    public NamespacedKey currencyKey() { return currencyKey; }
    public NamespacedKey valueKey() { return valueKey; }
    public NamespacedKey createdKey() { return createdKey; }
    public NamespacedKey signatureKey() { return signatureKey; }
}
