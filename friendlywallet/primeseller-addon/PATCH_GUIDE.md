# PrimeSeller-Fork Integration Guide (Honest Patch — No Guessed Source)

Because I cannot read the internal `.java` files of `https://github.com/flyawaymaking/PrimeSeller-Fork`
directly in this environment, I did **not** fabricate a modified PrimeSeller jar or guess its class names.

Instead, drop `FriendlyWalletBridge.java` into your `PrimeSeller-Fork` source tree and make two tiny edits:

### 1. In PrimeSeller-Fork's `plugin.yml`
Add `FriendlyWallet` to `softdepend` (so it still works cleanly without FriendlyWallet):
```yaml
softdepend:
  - Vault
  - ExcellentEconomy
  - FriendlyWallet
```

### 2. Around PrimeSeller-Fork's economy deposit call when an item/ore is sold
Wrap the exact line that deposits money to the player (`economy.depositPlayer(...)` or ExcellentEconomy deposit):
```java
FriendlyWalletBridge.tagOreSale(player.getUniqueId(), material.name(), amountSold, totalPayout);
try {
    // existing PrimeSeller deposit call goes here (Vault or ExcellentEconomy)
    depositResult = depositToPlayer(player, totalPayout);
    if (depositResult) {
        FriendlyWalletBridge.recordSale(player.getUniqueId(), material.name(), amountSold, totalPayout);
    }
} finally {
    FriendlyWalletBridge.clearTag(player.getUniqueId());
}
```

### 3. In your PrimeSeller `config.yml`
If you want PrimeSeller to talk directly to ExcellentEconomy instead of Vault:
```yaml
economy:
  excellent-economy:
    enable: true
    currency: "coins" # must match your ExcellentEconomy currency ID for Aurel
```
*(Or leave `enable: false` to keep using Vault — FriendlyWallet logs Vault-routed ExcellentEconomy changes once without double-logging!)*
