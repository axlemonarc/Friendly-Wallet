package com.friendlywallet.currency;

import com.friendlywallet.util.AmountUtil;

import java.util.List;
import java.util.Map;

public record CurrencyConfig(
        String id,
        boolean enabled,
        boolean isDefault,
        String symbol,
        String name,
        String namePlural,
        String format,
        CurrencyBackend backend,
        String excellentEconomyId,
        List<Integer> denominations,
        int modelDataBase,
        int expiryDays,
        long dailyLimit,
        List<String> allowedWorlds,
        TaxConfig tax,
        Map<Integer, NoteTier> tiers,
        NoteTier defaultTier
) {
    public String format(long amount) {
        return format(amount, false, 2);
    }

    public String format(long amount, boolean shorthand, int maxDecimals) {
        String num = shorthand ? AmountUtil.formatCompact(amount, maxDecimals) : AmountUtil.formatNumber(amount);
        return format
                .replace("%symbol%", symbol)
                .replace("%amount%", num)
                .replace("%name%", amount == 1 ? name : namePlural);
    }

    public String formatDouble(double amount) {
        return format
                .replace("%symbol%", symbol)
                .replace("%amount%", AmountUtil.formatNumber(amount))
                .replace("%name%", Math.abs(amount - 1.0) < 0.0001 ? name : namePlural);
    }

    public NoteTier tierFor(int value) {
        NoteTier exact = tiers.get(value);
        if (exact != null) return exact;
        // Pick the highest configured tier threshold <= value
        int best = -1;
        NoteTier bestTier = defaultTier;
        for (Map.Entry<Integer, NoteTier> entry : tiers.entrySet()) {
            if (entry.getKey() <= value && entry.getKey() > best) {
                best = entry.getKey();
                bestTier = entry.getValue();
            }
        }
        return bestTier;
    }

    public boolean isWorldAllowed(String world) {
        if (allowedWorlds == null || allowedWorlds.isEmpty()) return true;
        return allowedWorlds.stream().anyMatch(w -> w.equalsIgnoreCase(world));
    }

    public boolean hasDailyLimit() {
        return dailyLimit > 0L;
    }
}
