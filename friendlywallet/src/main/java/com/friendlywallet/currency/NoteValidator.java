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
 * Cryptographic HMAC-SHA256 verification for unique-ID FriendlyWallet banknotes.
 * Each note signs: currencyId:value:noteId:createdAt
 */
public final class NoteValidator {

    private static final String ALGO = "HmacSHA256";

    private final FriendlyWallet plugin;
    private final NamespacedKey markerKey;
    private final NamespacedKey idKey;
    private final NamespacedKey currencyKey;
    private final NamespacedKey valueKey;
    private final NamespacedKey createdKey;
    private final NamespacedKey issuedToKey;
    private final NamespacedKey signatureKey;
    private byte[] secretKey;

    public NoteValidator(FriendlyWallet plugin) {
        this.plugin = plugin;
        this.markerKey = new NamespacedKey(plugin, "fw_note");
        this.idKey = new NamespacedKey(plugin, "fw_note_id");
        this.currencyKey = new NamespacedKey(plugin, "fw_currency");
        this.valueKey = new NamespacedKey(plugin, "fw_value");
        this.createdKey = new NamespacedKey(plugin, "fw_created");
        this.issuedToKey = new NamespacedKey(plugin, "fw_issued_to");
        this.signatureKey = new NamespacedKey(plugin, "fw_signature");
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

    public String sign(String currencyId, int value, String noteId, long createdAt) {
        try {
            Mac mac = Mac.getInstance(ALGO);
            mac.init(new SecretKeySpec(secretKey, ALGO));
            String payload = currencyId + ":" + value + ":" + noteId + ":" + createdAt;
            return Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign FriendlyWallet note", e);
        }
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
                || !pdc.has(idKey, PersistentDataType.STRING)
                || !pdc.has(currencyKey, PersistentDataType.STRING)
                || !pdc.has(valueKey, PersistentDataType.INTEGER)
                || !pdc.has(createdKey, PersistentDataType.LONG)
                || !pdc.has(signatureKey, PersistentDataType.STRING)) {
            return Optional.empty();
        }

        String noteId = pdc.get(idKey, PersistentDataType.STRING);
        String currencyId = pdc.get(currencyKey, PersistentDataType.STRING);
        Integer value = pdc.get(valueKey, PersistentDataType.INTEGER);
        Long createdAt = pdc.get(createdKey, PersistentDataType.LONG);
        String sig = pdc.get(signatureKey, PersistentDataType.STRING);
        String issuedTo = pdc.getOrDefault(issuedToKey, PersistentDataType.STRING, "");

        if (noteId == null || currencyId == null || value == null || value <= 0 || createdAt == null || sig == null) {
            return Optional.empty();
        }

        String expected = sign(currencyId, value, noteId, createdAt);
        boolean ok = MessageDigest.isEqual(
                sig.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
        if (!ok) return Optional.empty();

        return plugin.getCurrencyManager().get(currencyId)
                .map(currency -> new NoteInfo(noteId, currency, value, createdAt, issuedTo));
    }

    public boolean isExpired(NoteInfo info) {
        int days = info.currency().expiryDays();
        if (days <= 0) return false;
        return System.currentTimeMillis() > info.createdAt() + days * 86_400_000L;
    }

    public NamespacedKey markerKey() { return markerKey; }
    public NamespacedKey idKey() { return idKey; }
    public NamespacedKey currencyKey() { return currencyKey; }
    public NamespacedKey valueKey() { return valueKey; }
    public NamespacedKey createdKey() { return createdKey; }
    public NamespacedKey issuedToKey() { return issuedToKey; }
    public NamespacedKey signatureKey() { return signatureKey; }
}
