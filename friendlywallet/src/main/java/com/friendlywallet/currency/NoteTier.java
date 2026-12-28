package com.friendlywallet.currency;

/**
 * Visual tier definition for a banknote denomination.
 * Every denomination can have its own label, colours, model data offset, and skull texture.
 */
public record NoteTier(
        String label,
        String titleColor,
        String accentColor,
        String borderColor,
        int modelDataOffset,
        String skullTexture
) {
}
