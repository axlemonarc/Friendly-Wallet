package com.friendlywallet.integration;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

/**
 * Drop-in zero-dependency bridge for PrimeSeller-Fork (or any other plugin).
 * Works identically whether FriendlyWallet is installed or NOT installed.
 *
 * Copy this single file into PrimeSeller-Fork's source tree and wrap the
 * ore payout deposit call using the pattern shown in PATCH_GUIDE.md.
 */
public final class FriendlyWalletBridge {

    private static final String API_CLASS = "com.friendlywallet.api.FriendlyWalletAPI";
    private static boolean initialized = false;
    private static Method tagMetaMethod;
    private static Method clearTagMethod;
    private static Method recordSaleMethod;

    private FriendlyWalletBridge() {
    }

    private static void init() {
        if (initialized) return;
        initialized = true;
        try {
            Class<?> api = Class.forName(API_CLASS);
            tagMetaMethod = api.getMethod("tag", UUID.class, String.class, String.class, Map.class);
            clearTagMethod = api.getMethod("clearTag", UUID.class);
            recordSaleMethod = api.getMethod("recordSale", UUID.class, String.class, int.class, double.class);
        } catch (Throwable ignored) {
            // FriendlyWallet is not installed — silently no-op so PrimeSeller keeps working standalone.
        }
    }

    public static void tagOreSale(UUID player, String materialName, int quantity, double payout) {
        init();
        if (tagMetaMethod == null || player == null) return;
        try {
            String reason = "Sold " + quantity + "x " + materialName;
            tagMetaMethod.invoke(null, player, "PrimeSeller", reason, Map.of(
                    "item", materialName,
                    "amount", String.valueOf(quantity),
                    "payout", String.valueOf(payout)
            ));
        } catch (Throwable ignored) {
        }
    }

    public static void clearTag(UUID player) {
        init();
        if (clearTagMethod == null || player == null) return;
        try {
            clearTagMethod.invoke(null, player);
        } catch (Throwable ignored) {
        }
    }

    public static void recordSale(UUID player, String materialName, int quantity, double payout) {
        init();
        if (recordSaleMethod == null || player == null) return;
        try {
            recordSaleMethod.invoke(null, player, materialName, quantity, payout);
        } catch (Throwable ignored) {
        }
    }
}
