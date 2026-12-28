package com.friendlywallet.currency;

public record NoteInfo(
        String noteId,
        CurrencyConfig currency,
        int value,
        long createdAt,
        String issuedTo
) {
}
