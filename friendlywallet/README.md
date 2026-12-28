# FriendlyWallet (Paper 1.21.11)

Replacement for SmartWithdraw built for **FRIENDLY: NEW ERA**.

## One-Click Build on GitHub Actions
1. Upload this entire folder to a GitHub repository.
2. Open the **Actions** tab → select **Build FriendlyWallet**.
3. Click **Run workflow** (uses `workflow_dispatch` — no new files needed).
4. When it finishes, download **FriendlyWallet-jar** from the run's **Artifacts** section.
5. Extract `FriendlyWallet.jar` into your Paper 1.21.11 server's `plugins/` folder.

## Features
- Two enabled currencies: **Aurel (`coins`)** via ExcellentEconomy 2.8.0 / Vault with **15% deposit tax**, and **Experience (`xp`)** points.
- Unique-ID, HMAC-signed, single-use banknotes with per-tier colours (`1` green, `5` blue, `10` beige/off-white, `20` pink, `50` red, `100` cyan, `500` white/black, `1000` matte black).
- Reflective ExcellentEconomy 2.8.0 event hook (no double-logging Vault calls), forever-retained async SQLite ledger with flush on shutdown.
- Menus (`/friendlywallet` / `/fw`): Home, Withdraw (with Paper 1.21.11 Dialog custom input & auto-split), History (personal + date filter), Player Directory (richest first), Profiles (balances first + expandable stats, login streak, referrals), and Op-only Staff Search.
- No `/pay` and no selling commands.
- Automatic Floodgate Bedrock plain-text fallback.
