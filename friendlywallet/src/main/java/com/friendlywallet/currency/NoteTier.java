package com.friendlywallet.currency;

/**
 * Visual tier definition for a banknote denomination.
 * Every denomination has its own name colour, gradient, divider, flavour line,
 * optional display-name override, model data offset, and skull texture.
 */
public record NoteTier(
        String label,
        String displayName,
        String titleColor,
        String titleGradientEnd,
        String nameColor,
        String accentColor,
        String borderColor,
        String divider,
        String flavor,
        int modelDataOffset,
        String skullTexture
) {
    public boolean hasDisplayName() {
        return displayName != null && !displayName.isBlank();
    }

    public boolean hasFlavor() {
        return flavor != null && !flavor.isBlank();
    }

    public String resolvedDivider() {
        return (divider == null || divider.isBlank()) ? "━━━━━━━━━━━━━━━━━━━━" : divider;
    }
}
