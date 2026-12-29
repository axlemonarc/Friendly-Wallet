package com.friendlywallet.storage;

import com.friendlywallet.FriendlyWallet;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Forever-retention SQLite database with a single-threaded FIFO async writer
 * and synchronous flush on server shutdown.
 */
public final class SqliteDatabase {

    private final FriendlyWallet plugin;
    private final File dbFile;
    private final ExecutorService executor;
    private Connection connection;

    public SqliteDatabase(FriendlyWallet plugin) {
        this.plugin = plugin;
        this.dbFile = new File(plugin.getDataFolder(), "friendlywallet.db");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "FriendlyWallet-SQLite");
            t.setDaemon(false);
            return t;
        });
    }

    public void init() throws SQLException {
        if (!plugin.getDataFolder().exists()) {
            //noinspection ResultOfMethodCallIgnored
            plugin.getDataFolder().mkdirs();
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL;");
            st.execute("PRAGMA synchronous=NORMAL;");
            st.execute("PRAGMA busy_timeout=5000;");

            st.execute("""
                    CREATE TABLE IF NOT EXISTS transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        ts_epoch INTEGER NOT NULL,
                        player_uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        amount REAL NOT NULL,
                        tax_amount REAL NOT NULL DEFAULT 0,
                        before_balance REAL NOT NULL,
                        after_balance REAL NOT NULL,
                        source TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        note_id TEXT NOT NULL DEFAULT '',
                        meta TEXT NOT NULL DEFAULT ''
                    );
                    """);
            st.execute("CREATE INDEX IF NOT EXISTS idx_tx_player_ts ON transactions(player_uuid, ts_epoch DESC);");
            st.execute("CREATE INDEX IF NOT EXISTS idx_tx_ts ON transactions(ts_epoch DESC);");
            st.execute("CREATE INDEX IF NOT EXISTS idx_tx_note ON transactions(note_id);");

            st.execute("""
                    CREATE TABLE IF NOT EXISTS players (
                        uuid TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        first_joined INTEGER NOT NULL,
                        last_seen INTEGER NOT NULL,
                        playtime_ticks INTEGER NOT NULL DEFAULT 0,
                        main_balance REAL NOT NULL DEFAULT 0,
                        xp_balance INTEGER NOT NULL DEFAULT 0,
                        total_earned REAL NOT NULL DEFAULT 0,
                        total_spent REAL NOT NULL DEFAULT 0,
                        biggest_sale REAL NOT NULL DEFAULT 0,
                        ores_sold INTEGER NOT NULL DEFAULT 0,
                        claim_blocks_bought INTEGER NOT NULL DEFAULT 0,
                        mob_kills INTEGER NOT NULL DEFAULT 0,
                        player_kills INTEGER NOT NULL DEFAULT 0,
                        distance_cm INTEGER NOT NULL DEFAULT 0,
                        deaths INTEGER NOT NULL DEFAULT 0,
                        blocks_mined INTEGER NOT NULL DEFAULT 0,
                        login_streak INTEGER NOT NULL DEFAULT 0,
                        last_login_date TEXT NOT NULL DEFAULT '',
                        last_claim_date TEXT NOT NULL DEFAULT '',
                        referred_by TEXT NOT NULL DEFAULT '',
                        referral_count INTEGER NOT NULL DEFAULT 0
                    );
                    """);
            // Safe schema migration for databases created on FriendlyWallet 1.0.x
            try {
                st.execute("ALTER TABLE players ADD COLUMN last_claim_date TEXT NOT NULL DEFAULT '';");
            } catch (SQLException ignored) {
                // Column already exists
            }

            st.execute("""
                    CREATE TABLE IF NOT EXISTS redeemed_notes (
                        note_id TEXT PRIMARY KEY,
                        currency TEXT NOT NULL,
                        face_value INTEGER NOT NULL,
                        tax_deducted INTEGER NOT NULL DEFAULT 0,
                        net_credited INTEGER NOT NULL,
                        redeemed_by TEXT NOT NULL,
                        redeemed_at INTEGER NOT NULL,
                        action TEXT NOT NULL DEFAULT 'REDEEM'
                    );
                    """);

            st.execute("""
                    CREATE TABLE IF NOT EXISTS referrals (
                        referred_uuid TEXT PRIMARY KEY,
                        referrer_uuid TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    );
                    """);
        }
    }

    public void closeAndFlush() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Timed out waiting for pending SQLite writes to flush.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("Error closing SQLite connection: " + e.getMessage());
        }
    }

    // ── Single-use note redemption lock (atomic PK constraint) ────────

    public boolean tryClaimNoteSync(String noteId, String currency, int faceValue,
                                    int taxDeducted, int netCredited, String redeemedByUuid,
                                    String action) {
        String sql = """
                INSERT OR IGNORE INTO redeemed_notes
                (note_id, currency, face_value, tax_deducted, net_credited, redeemed_by, redeemed_at, action)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?);
                """;
        synchronized (this) {
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, noteId);
                ps.setString(2, currency);
                ps.setInt(3, faceValue);
                ps.setInt(4, taxDeducted);
                ps.setInt(5, netCredited);
                ps.setString(6, redeemedByUuid);
                ps.setLong(7, System.currentTimeMillis());
                ps.setString(8, action);
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to claim note " + noteId + ": " + e.getMessage());
                return false;
            }
        }
    }

    public void releaseNoteClaimSync(String noteId) {
        synchronized (this) {
            try (PreparedStatement ps = connection.prepareStatement("DELETE FROM redeemed_notes WHERE note_id = ?;")) {
                ps.setString(1, noteId);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("Failed to rollback note claim " + noteId + ": " + e.getMessage());
            }
        }
    }

    // ── Async ledger logging ─────────────────────────────────────────

    public void logTransactionAsync(String playerUuid, String playerName, String currency,
                                    double amount, double taxAmount, double beforeBal, double afterBal,
                                    String source, String reason, String noteId, String meta) {
        long now = System.currentTimeMillis();
        executor.execute(() -> {
            String sql = """
                    INSERT INTO transactions
                    (ts_epoch, player_uuid, player_name, currency, amount, tax_amount,
                     before_balance, after_balance, source, reason, note_id, meta)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                    """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setLong(1, now);
                    ps.setString(2, playerUuid);
                    ps.setString(3, playerName == null ? "Unknown" : playerName);
                    ps.setString(4, currency);
                    ps.setDouble(5, amount);
                    ps.setDouble(6, taxAmount);
                    ps.setDouble(7, beforeBal);
                    ps.setDouble(8, afterBal);
                    ps.setString(9, source == null || source.isBlank() ? "Unknown" : source);
                    ps.setString(10, reason == null || reason.isBlank() ? "Unknown" : reason);
                    ps.setString(11, noteId == null ? "" : noteId);
                    ps.setString(12, meta == null ? "" : meta);
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().warning("SQLite tx insert failed: " + e.getMessage());
                }

                // Update running main-currency totals when logging main currency.
                // Internal FriendlyWallet banknote withdrawals/redemptions do NOT inflate
                // total_earned or total_spent — only real income, spending, and deposit taxes count.
                String mainCurrency = plugin.getCurrencyManager().getDefault() != null
                        ? plugin.getCurrencyManager().getDefault().id() : "coins";
                if (currency.equalsIgnoreCase(mainCurrency)) {
                    String safeSource = source == null ? "" : source;
                    String safeReason = reason == null ? "" : reason;
                    String safeMeta = meta == null ? "" : meta;
                    boolean isInternalTransfer = safeMeta.contains("internal_transfer=true")
                            || (safeSource.equalsIgnoreCase("FriendlyWallet")
                                && (safeReason.startsWith("Withdrew ") || safeReason.startsWith("Redeemed ")));

                    double earnedDelta = (!isInternalTransfer && amount > 0) ? amount : 0.0;
                    double spentDelta = isInternalTransfer
                            ? Math.max(0.0, taxAmount)
                            : (amount < 0 ? Math.abs(amount) : 0.0);

                    String up = """
                            INSERT INTO players (uuid, name, first_joined, last_seen, main_balance, total_earned, total_spent)
                            VALUES (?, ?, ?, ?, ?, ?, ?)
                            ON CONFLICT(uuid) DO UPDATE SET
                                name = excluded.name,
                                last_seen = excluded.last_seen,
                                main_balance = excluded.main_balance,
                                total_earned = total_earned + ?,
                                total_spent = total_spent + ?;
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(up)) {
                        ps.setString(1, playerUuid);
                        ps.setString(2, playerName == null ? "Unknown" : playerName);
                        ps.setLong(3, now);
                        ps.setLong(4, now);
                        ps.setDouble(5, afterBal);
                        ps.setDouble(6, earnedDelta);
                        ps.setDouble(7, spentDelta);
                        ps.setDouble(8, earnedDelta);
                        ps.setDouble(9, spentDelta);
                        ps.executeUpdate();
                    } catch (SQLException e) {
                        plugin.getLogger().warning("SQLite player balance update failed: " + e.getMessage());
                    }
                }
            }
        });
    }

    // ── Profile, Streaks, Stats, Referrals ───────────────────────────

    public CompletableFuture<Integer> recordJoinAndStreakAsync(UUID uuid, String name,
                                                               long firstJoined, double mainBal, long xpBal,
                                                               ZoneId zone, boolean updateStreak) {
        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            String today = LocalDate.now(zone).toString();
            String yesterday = LocalDate.now(zone).minusDays(1).toString();
            int streak = 1;

            synchronized (this) {
                try (PreparedStatement select = connection.prepareStatement(
                        "SELECT login_streak, last_login_date FROM players WHERE uuid = ?;")) {
                    select.setString(1, uuid.toString());
                    try (ResultSet rs = select.executeQuery()) {
                        if (rs.next()) {
                            int prev = rs.getInt("login_streak");
                            String lastDate = rs.getString("last_login_date");
                            if (!updateStreak) {
                                streak = prev;
                            } else if (today.equals(lastDate)) {
                                streak = Math.max(1, prev);
                            } else if (yesterday.equals(lastDate)) {
                                streak = Math.max(1, prev) + 1;
                            } else {
                                streak = 1;
                            }
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed reading streak: " + e.getMessage());
                }

                String sql = """
                        INSERT INTO players (uuid, name, first_joined, last_seen, main_balance, xp_balance, login_streak, last_login_date)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET
                            name = excluded.name,
                            first_joined = CASE WHEN players.first_joined = 0 THEN excluded.first_joined ELSE players.first_joined END,
                            last_seen = excluded.last_seen,
                            main_balance = excluded.main_balance,
                            xp_balance = excluded.xp_balance,
                            login_streak = excluded.login_streak,
                            last_login_date = excluded.last_login_date;
                        """;
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, uuid.toString());
                    ps.setString(2, name);
                    ps.setLong(3, firstJoined);
                    ps.setLong(4, now);
                    ps.setDouble(5, mainBal);
                    ps.setLong(6, xpBal);
                    ps.setInt(7, streak);
                    ps.setString(8, updateStreak ? today : "");
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed upserting player profile: " + e.getMessage());
                }
            }
            return streak;
        }, executor);
    }

    public boolean tryMarkDailyClaimSync(UUID uuid, String todayIso) {
        synchronized (this) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE players SET last_claim_date = ? WHERE uuid = ? AND last_claim_date != ?;")) {
                ps.setString(1, todayIso);
                ps.setString(2, uuid.toString());
                ps.setString(3, todayIso);
                if (ps.executeUpdate() > 0) return true;
            } catch (SQLException e) {
                plugin.getLogger().warning("Failed marking daily claim: " + e.getMessage());
                return false;
            }
            // Handle brand-new player row if not yet inserted
            try (PreparedStatement ins = connection.prepareStatement(
                    "INSERT OR IGNORE INTO players (uuid, name, first_joined, last_seen, login_streak, last_claim_date) VALUES (?, ?, ?, ?, 1, ?);")) {
                long now = System.currentTimeMillis();
                ins.setString(1, uuid.toString());
                ins.setString(2, "Unknown");
                ins.setLong(3, now);
                ins.setLong(4, now);
                ins.setString(5, todayIso);
                return ins.executeUpdate() > 0;
            } catch (SQLException e) {
                return false;
            }
        }
    }

    public void syncStatsAsync(UUID uuid, String name, double mainBal, long xpBal,
                               long playtimeTicks, long mobKills, long playerKills,
                               long distanceCm, long deaths, long blocksMined) {
        executor.execute(() -> {
            String sql = """
                    UPDATE players SET
                        name = ?, last_seen = ?, main_balance = ?, xp_balance = ?,
                        playtime_ticks = ?, mob_kills = ?, player_kills = ?,
                        distance_cm = ?, deaths = ?, blocks_mined = ?
                    WHERE uuid = ?;
                    """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, name);
                    ps.setLong(2, System.currentTimeMillis());
                    ps.setDouble(3, mainBal);
                    ps.setLong(4, xpBal);
                    ps.setLong(5, playtimeTicks);
                    ps.setLong(6, mobKills);
                    ps.setLong(7, playerKills);
                    ps.setLong(8, distanceCm);
                    ps.setLong(9, deaths);
                    ps.setLong(10, blocksMined);
                    ps.setString(11, uuid.toString());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed syncing player stats: " + e.getMessage());
                }
            }
        });
    }

    public void recordSaleAsync(UUID uuid, String materialName, int qty, double payout) {
        executor.execute(() -> {
            String sql = """
                    UPDATE players SET
                        ores_sold = ores_sold + ?,
                        biggest_sale = MAX(biggest_sale, ?)
                    WHERE uuid = ?;
                    """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setLong(1, Math.max(0, qty));
                    ps.setDouble(2, Math.max(0.0, payout));
                    ps.setString(3, uuid.toString());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed recording sale stat: " + e.getMessage());
                }
            }
        });
    }

    public void addClaimBlocksAsync(UUID uuid, int blocks) {
        executor.execute(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE players SET claim_blocks_bought = claim_blocks_bought + ? WHERE uuid = ?;")) {
                    ps.setLong(1, blocks);
                    ps.setString(2, uuid.toString());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed recording claim blocks: " + e.getMessage());
                }
            }
        });
    }

    public CompletableFuture<Boolean> tryRegisterReferralAsync(UUID referred, UUID referrer) {
        return CompletableFuture.supplyAsync(() -> {
            if (referred.equals(referrer)) return false;
            synchronized (this) {
                try (PreparedStatement check = connection.prepareStatement(
                        "SELECT 1 FROM referrals WHERE referred_uuid = ?;")) {
                    check.setString(1, referred.toString());
                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) return false;
                    }
                } catch (SQLException e) {
                    return false;
                }
                try (PreparedStatement ins = connection.prepareStatement(
                        "INSERT INTO referrals (referred_uuid, referrer_uuid, created_at) VALUES (?, ?, ?);")) {
                    ins.setString(1, referred.toString());
                    ins.setString(2, referrer.toString());
                    ins.setLong(3, System.currentTimeMillis());
                    ins.executeUpdate();
                } catch (SQLException e) {
                    return false;
                }
                try (PreparedStatement u1 = connection.prepareStatement(
                        "UPDATE players SET referred_by = ? WHERE uuid = ?;")) {
                    u1.setString(1, referrer.toString());
                    u1.setString(2, referred.toString());
                    u1.executeUpdate();
                } catch (SQLException ignored) {
                }
                try (PreparedStatement u2 = connection.prepareStatement(
                        "UPDATE players SET referral_count = referral_count + 1 WHERE uuid = ?;")) {
                    u2.setString(1, referrer.toString());
                    u2.executeUpdate();
                } catch (SQLException ignored) {
                }
                return true;
            }
        }, executor);
    }

    // ── Queries (always async) ───────────────────────────────────────

    public CompletableFuture<List<PlayerProfileRecord>> fetchDirectoryAsync(String searchQuery, int limit, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            List<PlayerProfileRecord> list = new ArrayList<>();
            boolean hasQuery = searchQuery != null && !searchQuery.isBlank();
            String sql = hasQuery
                    ? "SELECT * FROM players WHERE LOWER(name) LIKE ? ORDER BY main_balance DESC, name ASC LIMIT ? OFFSET ?;"
                    : "SELECT * FROM players ORDER BY main_balance DESC, name ASC LIMIT ? OFFSET ?;";
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    int idx = 1;
                    if (hasQuery) ps.setString(idx++, "%" + searchQuery.toLowerCase() + "%");
                    ps.setInt(idx++, limit);
                    ps.setInt(idx, offset);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) list.add(mapProfile(rs));
                    }
                } catch (SQLException e) {
                    plugin.getLogger().warning("Directory query failed: " + e.getMessage());
                }
            }
            return list;
        }, executor);
    }

    public CompletableFuture<PlayerProfileRecord> fetchProfileAsync(String uuid) {
        return CompletableFuture.supplyAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM players WHERE uuid = ?;")) {
                    ps.setString(1, uuid);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) return mapProfile(rs);
                    }
                } catch (SQLException e) {
                    plugin.getLogger().warning("Profile query failed: " + e.getMessage());
                }
            }
            return null;
        }, executor);
    }

    public CompletableFuture<PlayerProfileRecord> findProfileByNameAsync(String name) {
        return CompletableFuture.supplyAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(
                        "SELECT * FROM players WHERE LOWER(name) = LOWER(?) LIMIT 1;")) {
                    ps.setString(1, name);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) return mapProfile(rs);
                    }
                } catch (SQLException e) {
                    plugin.getLogger().warning("Profile lookup failed: " + e.getMessage());
                }
            }
            return null;
        }, executor);
    }

    public CompletableFuture<List<TransactionRecord>> fetchTransactionsAsync(
            String playerUuid, String currencyFilter, String searchText,
            Long fromEpoch, Long toEpoch, int limit, int offset) {
        return CompletableFuture.supplyAsync(() -> {
            List<TransactionRecord> list = new ArrayList<>();
            StringBuilder sql = new StringBuilder("SELECT * FROM transactions WHERE 1=1");
            List<Object> params = new ArrayList<>();

            if (playerUuid != null && !playerUuid.isBlank()) {
                sql.append(" AND player_uuid = ?");
                params.add(playerUuid);
            }
            if (currencyFilter != null && !currencyFilter.isBlank() && !currencyFilter.equalsIgnoreCase("all")) {
                sql.append(" AND LOWER(currency) = LOWER(?)");
                params.add(currencyFilter);
            }
            if (searchText != null && !searchText.isBlank()) {
                sql.append(" AND (LOWER(player_name) LIKE ? OR LOWER(source) LIKE ? OR LOWER(reason) LIKE ? OR LOWER(note_id) LIKE ?)");
                String pattern = "%" + searchText.toLowerCase() + "%";
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
                params.add(pattern);
            }
            if (fromEpoch != null) {
                sql.append(" AND ts_epoch >= ?");
                params.add(fromEpoch);
            }
            if (toEpoch != null) {
                sql.append(" AND ts_epoch <= ?");
                params.add(toEpoch);
            }
            sql.append(" ORDER BY ts_epoch DESC, id DESC LIMIT ? OFFSET ?;");
            params.add(limit);
            params.add(offset);

            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
                    for (int i = 0; i < params.size(); i++) {
                        ps.setObject(i + 1, params.get(i));
                    }
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            list.add(new TransactionRecord(
                                    rs.getLong("id"),
                                    rs.getLong("ts_epoch"),
                                    rs.getString("player_uuid"),
                                    rs.getString("player_name"),
                                    rs.getString("currency"),
                                    rs.getDouble("amount"),
                                    rs.getDouble("tax_amount"),
                                    rs.getDouble("before_balance"),
                                    rs.getDouble("after_balance"),
                                    rs.getString("source"),
                                    rs.getString("reason"),
                                    rs.getString("note_id"),
                                    rs.getString("meta")
                            ));
                        }
                    }
                } catch (SQLException e) {
                    plugin.getLogger().warning("Transaction query failed: " + e.getMessage());
                }
            }
            return list;
        }, executor);
    }

    private PlayerProfileRecord mapProfile(ResultSet rs) throws SQLException {
        return new PlayerProfileRecord(
                rs.getString("uuid"),
                rs.getString("name"),
                rs.getLong("first_joined"),
                rs.getLong("last_seen"),
                rs.getLong("playtime_ticks"),
                rs.getDouble("main_balance"),
                rs.getLong("xp_balance"),
                rs.getDouble("total_earned"),
                rs.getDouble("total_spent"),
                rs.getDouble("biggest_sale"),
                rs.getLong("ores_sold"),
                rs.getLong("claim_blocks_bought"),
                rs.getLong("mob_kills"),
                rs.getLong("player_kills"),
                rs.getLong("distance_cm"),
                rs.getLong("deaths"),
                rs.getLong("blocks_mined"),
                rs.getInt("login_streak"),
                rs.getString("last_login_date"),
                rs.getString("last_claim_date"),
                rs.getString("referred_by"),
                rs.getInt("referral_count")
        );
    }
}
