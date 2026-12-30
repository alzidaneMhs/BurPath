package io.github.azenenen.burpath.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One SQLite file. The driver is part of Paper. */
public final class SqliteStorage implements Storage {

    /**
     * Statements that bring the file from one version to the next. Never change an entry that has been
     * released; add a new one.
     */
    private static final List<List<String>> MIGRATIONS = List.of(
            List.of("""
                    CREATE TABLE players (
                        uuid TEXT PRIMARY KEY,
                        path TEXT NOT NULL,
                        tier INTEGER NOT NULL,
                        selected_at INTEGER NOT NULL,
                        tier_since INTEGER NOT NULL
                    )""", """
                    CREATE TABLE history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        at INTEGER NOT NULL,
                        kind TEXT NOT NULL,
                        path TEXT,
                        tier INTEGER NOT NULL,
                        actor TEXT NOT NULL
                    )""",
                    "CREATE INDEX history_by_player ON history (uuid, id)"),
            List.of("ALTER TABLE players ADD COLUMN xp INTEGER NOT NULL DEFAULT " + PlayerData.NOT_COUNTED,
                    "ALTER TABLE players ADD COLUMN quest INTEGER NOT NULL DEFAULT 0"));

    private static final String COLUMNS = "uuid, path, tier, selected_at, tier_since, xp, quest";

    private final Path file;
    private Connection connection;

    private SqliteStorage(Path file) {
        this.file = file;
    }

    /** Opens the file, creates it if necessary and brings it up to date. */
    public static SqliteStorage open(Path file) throws SQLException, IOException {
        return open(file, MIGRATIONS);
    }

    static SqliteStorage open(Path file, List<List<String>> migrations) throws SQLException, IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        SqliteStorage storage = new SqliteStorage(file);
        try {
            storage.migrate(migrations);
        } catch (SQLException | IOException | RuntimeException exception) {
            storage.close();
            throw exception;
        }
        return storage;
    }

    private Connection connection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException exception) {
                throw new SQLException("This server has no SQLite driver", exception);
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                // Everything is written before a change counts as saved, also if the computer crashes.
                statement.execute("PRAGMA synchronous = FULL");
            }
        }
        return connection;
    }

    private void migrate(List<List<String>> migrations) throws SQLException, IOException {
        int version;
        try (Statement statement = connection().createStatement();
             ResultSet result = statement.executeQuery("PRAGMA user_version")) {
            version = result.next() ? result.getInt(1) : 0;
        }
        if (version > migrations.size()) {
            throw new SQLException(file.getFileName() + " was written by a newer version of BurPath (format " + version
                    + ", this version knows up to " + migrations.size() + ")");
        }
        if (version > 0 && version < migrations.size()) {
            Path backup = file.resolveSibling(file.getFileName() + ".v" + version + ".bak");
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        }
        for (int next = version; next < migrations.size(); next++) {
            List<String> statements = migrations.get(next);
            int newVersion = next + 1;
            transaction(() -> {
                try (Statement statement = connection().createStatement()) {
                    for (String sql : statements) {
                        statement.execute(sql);
                    }
                    statement.execute("PRAGMA user_version = " + newVersion);
                }
            });
        }
    }

    private interface Work {
        void run() throws SQLException;
    }

    private void transaction(Work work) throws SQLException {
        Connection current = connection();
        current.setAutoCommit(false);
        try {
            work.run();
            current.commit();
        } catch (SQLException | RuntimeException exception) {
            try {
                current.rollback();
            } catch (SQLException failure) {
                exception.addSuppressed(failure);
            }
            throw exception;
        } finally {
            current.setAutoCommit(true);
        }
    }

    @Override
    public PlayerData load(UUID id) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT " + COLUMNS + " FROM players WHERE uuid = ?")) {
            statement.setString(1, id.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? read(result) : PlayerData.empty(id);
            }
        }
    }

    private static PlayerData read(ResultSet result) throws SQLException {
        return new PlayerData(UUID.fromString(result.getString(1)), result.getString(2), result.getInt(3),
                Instant.ofEpochMilli(result.getLong(4)), Instant.ofEpochMilli(result.getLong(5)), result.getLong(6),
                result.getInt(7));
    }

    @Override
    public List<PlayerData> top(int limit) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement("SELECT " + COLUMNS
                + " FROM players ORDER BY tier DESC, xp DESC, tier_since, uuid LIMIT ?")) {
            statement.setInt(1, limit);
            try (ResultSet result = statement.executeQuery()) {
                List<PlayerData> players = new ArrayList<>();
                while (result.next()) {
                    players.add(read(result));
                }
                return players;
            }
        }
    }

    @Override
    public void save(PlayerData data, Change change) throws SQLException {
        transaction(() -> {
            if (data.hasPath()) {
                write(data);
            } else {
                delete(data.id());
            }
            log(data, change);
        });
    }

    @Override
    public void saveProgress(List<PlayerData> players) throws SQLException {
        transaction(() -> {
            for (PlayerData player : players) {
                write(player);
            }
        });
    }

    private void write(PlayerData data) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement("""
                INSERT INTO players (uuid, path, tier, selected_at, tier_since, xp, quest)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (uuid) DO UPDATE SET path = excluded.path, tier = excluded.tier,
                    selected_at = excluded.selected_at, tier_since = excluded.tier_since,
                    xp = excluded.xp, quest = excluded.quest""")) {
            statement.setString(1, data.id().toString());
            statement.setString(2, data.path());
            statement.setInt(3, data.tier());
            statement.setLong(4, data.selectedAt().toEpochMilli());
            statement.setLong(5, data.tierSince().toEpochMilli());
            statement.setLong(6, data.xp());
            statement.setInt(7, data.quest());
            statement.executeUpdate();
        }
    }

    private void delete(UUID id) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement("DELETE FROM players WHERE uuid = ?")) {
            statement.setString(1, id.toString());
            statement.executeUpdate();
        }
    }

    private void log(PlayerData data, Change change) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "INSERT INTO history (uuid, at, kind, path, tier, actor) VALUES (?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, data.id().toString());
            statement.setLong(2, System.currentTimeMillis());
            statement.setString(3, change.kind().id());
            if (data.hasPath()) {
                statement.setString(4, data.path());
            } else {
                statement.setNull(4, Types.VARCHAR);
            }
            statement.setInt(5, data.tier());
            statement.setString(6, change.actor());
            statement.executeUpdate();
        }
    }

    @Override
    public List<HistoryEntry> history(UUID id, int limit) throws SQLException {
        try (PreparedStatement statement = connection().prepareStatement(
                "SELECT at, kind, path, tier, actor FROM history WHERE uuid = ? ORDER BY id DESC LIMIT ?")) {
            statement.setString(1, id.toString());
            statement.setInt(2, limit);
            try (ResultSet result = statement.executeQuery()) {
                List<HistoryEntry> entries = new ArrayList<>();
                while (result.next()) {
                    entries.add(new HistoryEntry(Instant.ofEpochMilli(result.getLong(1)), result.getString(2),
                            result.getString(3), result.getInt(4), result.getString(5)));
                }
                return entries;
            }
        }
    }

    @Override
    public void close() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }
}
