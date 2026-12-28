package com.friendlywallet.currency;

public record TaxConfig(double percent, boolean applyOnWithdraw, boolean applyOnDeposit) {

    public static final TaxConfig NONE = new TaxConfig(0.0, false, false);

    public TaxConfig {
        if (percent < 0.0) percent = 0.0;
        if (percent > 100.0) percent = 100.0;
    }

    public long calculateTax(long value) {
        if (percent <= 0.0 || value <= 0L) return 0L;
        return (long) Math.floor(value * percent / 100.0);
    }

    public String displayPercent() {
        if (percent == Math.floor(percent)) {
            return ((int) percent) + "%";
        }
        return percent + "%";
    }
}
