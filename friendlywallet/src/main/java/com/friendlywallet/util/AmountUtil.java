package com.friendlywallet.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Exact BigDecimal amount parsing and formatting (no floating point rounding exploits).
 */
public final class AmountUtil {

    private static final Pattern PLAIN = Pattern.compile("\\d{1,12}");
    private static final Pattern SHORT = Pattern.compile("(\\d{1,10}(?:\\.\\d{1,6})?)([kmbt])", Pattern.CASE_INSENSITIVE);
    private static final BigDecimal MAX_LONG = BigDecimal.valueOf(Integer.MAX_VALUE);

    private AmountUtil() {
    }

    public static OptionalLong parsePositiveWhole(String raw, boolean allowShorthand) {
        if (raw == null) return OptionalLong.empty();
        String s = raw.trim().replace(",", "");
        if (s.isEmpty() || s.length() > 24) return OptionalLong.empty();

        if (PLAIN.matcher(s).matches()) {
            long val = Long.parseLong(s);
            return (val > 0 && val <= Integer.MAX_VALUE) ? OptionalLong.of(val) : OptionalLong.empty();
        }
        if (!allowShorthand) return OptionalLong.empty();

        Matcher m = SHORT.matcher(s);
        if (!m.matches()) return OptionalLong.empty();
        long mult = switch (Character.toLowerCase(m.group(2).charAt(0))) {
            case 'k' -> 1_000L;
            case 'm' -> 1_000_000L;
            case 'b' -> 1_000_000_000L;
            default -> 1_000_000_000_000L;
        };
        BigDecimal bd = new BigDecimal(m.group(1)).multiply(BigDecimal.valueOf(mult));
        if (bd.signum() <= 0 || bd.stripTrailingZeros().scale() > 0 || bd.compareTo(MAX_LONG) > 0) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(bd.longValueExact());
    }

    public static String formatNumber(double value) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        DecimalFormat df = (value == Math.floor(value) && !Double.isInfinite(value))
                ? new DecimalFormat("#,##0", sym)
                : new DecimalFormat("#,##0.##", sym);
        return df.format(value);
    }

    public static String formatCompact(long amount, int maxDecimals) {
        int decimals = Math.max(0, Math.min(3, maxDecimals));
        if (amount < 1_000L) return Long.toString(amount);
        long unit;
        String suffix;
        if (amount >= 1_000_000_000_000L) { unit = 1_000_000_000_000L; suffix = "T"; }
        else if (amount >= 1_000_000_000L) { unit = 1_000_000_000L; suffix = "B"; }
        else if (amount >= 1_000_000L) { unit = 1_000_000L; suffix = "M"; }
        else { unit = 1_000L; suffix = "K"; }
        return BigDecimal.valueOf(amount)
                .divide(BigDecimal.valueOf(unit), decimals, RoundingMode.DOWN)
                .stripTrailingZeros()
                .toPlainString() + suffix;
    }

    public static String formatDistanceBlocks(long cmValue) {
        double blocks = cmValue / 100.0;
        if (blocks >= 1000.0) {
            return new DecimalFormat("#,##0.0", new DecimalFormatSymbols(Locale.US)).format(blocks / 1000.0) + " km";
        }
        return new DecimalFormat("#,##0", new DecimalFormatSymbols(Locale.US)).format(blocks) + " m";
    }

    public static String formatPlaytimeTicks(long ticks) {
        long totalSeconds = Math.max(0, ticks / 20L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        return minutes + "m";
    }
}
