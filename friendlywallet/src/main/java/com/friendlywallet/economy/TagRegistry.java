package com.friendlywallet.economy;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe, TTL-expiring registry for FriendlyWalletAPI.tag()/clearTag().
 * Prevents forgotten tags from polluting later unrelated balance changes.
 */
public final class TagRegistry {

    public record TagEntry(String source, String reason, Map<String, String> meta, long expiresAt) {
        public boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }

    private final Map<UUID, TagEntry> pending = new ConcurrentHashMap<>();
    private final long ttlMillis;

    public TagRegistry(int ttlSeconds) {
        this.ttlMillis = Math.max(1, ttlSeconds) * 1000L;
    }

    public void tag(UUID player, String source, String reason, Map<String, String> meta) {
        if (player == null) return;
        String safeSource = (source == null || source.isBlank()) ? "Unknown" : source;
        String safeReason = (reason == null || reason.isBlank()) ? "Unknown" : reason;
        Map<String, String> safeMeta = meta == null ? Map.of() : Collections.unmodifiableMap(meta);
        pending.put(player, new TagEntry(safeSource, safeReason, safeMeta, System.currentTimeMillis() + ttlMillis));
    }

    public TagEntry peek(UUID player) {
        if (player == null) return null;
        TagEntry entry = pending.get(player);
        if (entry == null) return null;
        if (entry.isExpired()) {
            pending.remove(player, entry);
            return null;
        }
        return entry;
    }

    public TagEntry consume(UUID player) {
        if (player == null) return null;
        TagEntry entry = pending.remove(player);
        if (entry == null || entry.isExpired()) return null;
        return entry;
    }

    public void clearTag(UUID player) {
        if (player != null) pending.remove(player);
    }
}
