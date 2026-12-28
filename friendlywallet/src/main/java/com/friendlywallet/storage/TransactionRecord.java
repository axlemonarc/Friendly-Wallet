package com.friendlywallet.storage;

public record TransactionRecord(
        long id,
        long timestamp,
        String playerUuid,
        String playerName,
        String currency,
        double amount,
        double taxAmount,
        double beforeBalance,
        double afterBalance,
        String source,
        String reason,
        String noteId,
        String meta
) {
}
