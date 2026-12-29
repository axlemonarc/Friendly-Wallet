# FriendlyWallet 1.1.1 (Paper 1.21.11)

Replacement for SmartWithdraw built for **FRIENDLY: NEW ERA**.

## One-Click Build on GitHub Actions
1. Upload the unzipped contents of this folder (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/`, `.github/`) to a GitHub repository.
2. Open the **Actions** tab → select **Build FriendlyWallet**.
3. Click **Run workflow** (uses `workflow_dispatch` — Gradle `9.0.0`, auto-detects project root).
4. When it finishes, download **FriendlyWallet-jar** from the run's **Artifacts** section.
5. Place `FriendlyWallet-1.1.1.jar` into your Paper 1.21.11 server's `plugins/` folder (folder name stays `plugins/FriendlyWallet/` so configs and SQLite history stay intact).

## What's in 1.1.1
- **Stackable Banknotes (up to 64)**: Removed note IDs and issued dates from bills so identical currency + denomination notes stack cleanly. HMAC-SHA256 prevents forgery, with Right-Click (redeem 1), Shift + Right-Click (redeem stack in 1 log row), and Sneak + Left-Click (split 1). Verified v1.0 notes auto-migrate on join when expiry is disabled.
- **Per-Denomination Coloured Tiers**: 8 Aurel tiers (`1` green, `5` blue, `10` beige/off-white, `20` pink, `50` red, `100` cyan, `500` ivory obsidian, `1000` obsidian matte) and 4 Experience (`xp`) tiers with gradient values and two-tone dividers.
- **Built-In Ore Sell Shop (`/fw sell [hand|all]`)**: Config-driven `sell.yml` with your exact 10 ores (5×2 symmetric grid, centered **Sell All Ores** button, no mob drops). Removes items first, refunds on failure, logs 1 ledger row, and updates `ores_sold` & `biggest_sale`.
- **Built-In Daily Rewards (`/friendlywallet daily` / `/fw daily`)**: Balanced 7-day repeating Aurel + XP cycle (`$50/$75/$100/$150/$200/$300/$500` + `15/20/30/40/50/75/120 XP`) plus `$250` 30-day streak milestone bonus. Join popup explicitly lists both `/friendlywallet daily` and `/fw daily`.
- **Symmetric 6×9 Menus & Smart Back Navigation**: 3×2 Home grid (`20, 22, 24` / `29, 31, 33`) with Staff Records cleanly in slot `53` (zero gap for non-ops), 4+4 Aurel withdraw grid (`19,21,23,25,28,30,32,34`), Profile History/Staff Ledger at slot `53`, and Profile **Back** remembers whether you came from **Home** or **Directory**.
- **Accurate Earned & Spent**: Internal note principal withdrawals/redemptions are excluded from `total_earned`/`total_spent` (deposit tax still counts as spent).
- **Balanced Small Caps & Bedrock**: Small-caps chat prefix `ꜰʀɪᴇɴᴅʟʏ: ɴᴇᴡ ᴇʀᴀ »` on Java with plain readable bodies, and automatic Floodgate plain-text fallback for Bedrock players.
- **Public API (`FriendlyWalletAPI.java`)**: Exposes `tag(UUID, String, String)` and `clearTag(UUID)` for external plugins. Still intentionally has **no `/pay`** command.
