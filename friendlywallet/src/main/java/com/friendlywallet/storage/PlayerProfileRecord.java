package com.friendlywallet.storage;

public record PlayerProfileRecord(
        String uuid,
        String name,
        long firstJoined,
        long lastSeen,
        long playtimeTicks,
        double mainBalance,
        long xpBalance,
        double totalEarned,
        double totalSpent,
        double biggestSale,
        long oresSold,
        long claimBlocksBought,
        long mobKills,
        long playerKills,
        long distanceCm,
        long deaths,
        long blocksMined,
        int loginStreak,
        String lastLoginDate,
        String lastClaimDate,
        String referredBy,
        int referralCount
) {
}
