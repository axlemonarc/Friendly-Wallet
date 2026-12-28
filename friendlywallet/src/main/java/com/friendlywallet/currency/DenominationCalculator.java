package com.friendlywallet.currency;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DenominationCalculator {

    private DenominationCalculator() {
    }

    /**
     * Greedy largest-first split across the currency's configured denominations.
     * Any leftover smaller than the smallest denomination becomes a custom-value note.
     */
    public static Map<Integer, Integer> calculate(int amount, List<Integer> denominations) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        if (amount <= 0) return result;

        List<Integer> desc = denominations.stream()
                .filter(d -> d != null && d > 0)
                .sorted(Comparator.reverseOrder())
                .toList();

        int remaining = amount;
        for (int denom : desc) {
            int count = remaining / denom;
            if (count > 0) {
                result.put(denom, count);
                remaining %= denom;
            }
        }
        if (remaining > 0) {
            result.merge(remaining, 1, Integer::sum);
        }
        return result;
    }

    public static int totalNoteCount(Map<Integer, Integer> breakdown) {
        int total = 0;
        for (int count : breakdown.values()) total += count;
        return total;
    }

    /**
     * Splits a single note value into strictly smaller denominations.
     */
    public static Map<Integer, Integer> splitDown(int value, List<Integer> denominations) {
        List<Integer> smaller = denominations.stream()
                .filter(d -> d != null && d > 0 && d < value)
                .toList();
        if (smaller.isEmpty()) return Map.of();
        return calculate(value, smaller);
    }
}
