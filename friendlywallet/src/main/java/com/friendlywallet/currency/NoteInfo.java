package com.friendlywallet.currency;

/**
 * Validated metadata for a stackable FriendlyWallet banknote.
 * createdAt is 0 when expiry is disabled so identical bills stack cleanly up to 64.
 */
public record NoteInfo(
        CurrencyConfig currency,
        int value,
        long createdAt
) {
}
