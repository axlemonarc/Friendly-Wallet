package com.friendlywallet.api;

import com.friendlywallet.FriendlyWallet;

import java.util.Map;
import java.util.UUID;

/**
 * Public tagging API for FriendlyWallet.
 *
 * Other plugins (PrimeSeller, claim plugins, shops, crates, etc.) can call
 * tag(...) right before modifying a player's balance and clearTag(...) in a
 * finally block afterward. FriendlyWallet attaches that source/reason/metadata
 * to the next ExcellentEconomy balance event for that player.
 *
 * Untagged balance changes are automatically logged as "Unknown".
 */
public final class FriendlyWalletAPI {

    private FriendlyWalletAPI() {
    }

    /**
     * Tags the next balance change for the given player.
     *
     * @param player player UUID
     * @param source plugin or system name (e.g. "PrimeSeller", "Claims")
     * @param reason human-readable reason (e.g. "Sold 64x Diamond")
     */
    public static void tag(UUID player, String source, String reason) {
        tag(player, source, reason, Map.of());
    }

    /**
     * Tags the next balance change with optional structured metadata
     * (e.g. {"item": "DIAMOND", "amount": "64", "sale": "true"}).
     */
    public static void tag(UUID player, String source, String reason, Map<String, String> meta) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        if (plugin == null || !plugin.isEnabled() || player == null) return;
        plugin.getTagRegistry().tag(player, source, reason, meta);
    }

    /**
     * Clears any pending tag for the given player. Always call in a finally block.
     */
    public static void clearTag(UUID player) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        if (plugin == null || !plugin.isEnabled() || player == null) return;
        plugin.getTagRegistry().clearTag(player);
    }

    /**
     * Records an item/ore sale metric for the player's profile stats
     * (biggest sale + ores sold counter). Does NOT alter balances.
     */
    public static void recordSale(UUID player, String materialName, int quantity, double payout) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        if (plugin == null || !plugin.isEnabled() || player == null) return;
        plugin.getDatabase().recordSaleAsync(player, materialName, quantity, payout);
    }

    /**
     * Records claim blocks purchased for the player's profile stats.
     * Does NOT alter balances.
     */
    public static void recordClaimBlocks(UUID player, int blocks) {
        FriendlyWallet plugin = FriendlyWallet.getInstance();
        if (plugin == null || !plugin.isEnabled() || player == null || blocks <= 0) return;
        plugin.getDatabase().addClaimBlocksAsync(player, blocks);
    }
}
