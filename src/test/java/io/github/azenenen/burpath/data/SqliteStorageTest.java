package io.github.azenenen.burpath.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.data.Change.Kind;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteStorageTest {

    private static final Instant NOW = Instant.ofEpochMilli(1_700_000_000_123L);
    private static final List<String> FIRST = List.of("CREATE TABLE players (uuid TEXT PRIMARY KEY, path TEXT "
            + "NOT NULL, tier INTEGER NOT NULL, selected_at INTEGER NOT NULL, tier_since INTEGER NOT NULL)",
            "CREATE TABLE history (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT, at INTEGER, kind TEXT, path TEXT, "
            + "tier INTEGER, actor TEXT)");

    private final UUID id = UUID.randomUUID();
    private final PlayerData walker = PlayerData.empty(id).withPath("sun", NOW).withTier(3, NOW.plusSeconds(60));

    @TempDir
    private Path folder;

    private Path file() {
        return folder.resolve("data/burpath.db");
    }

    @Test
    void playersAreKeptWhenTheFileIsOpenedAgain() throws Exception {
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            assertEquals(PlayerData.empty(id), storage.load(id));
            storage.save(walker, new Change(Kind.SELECT, "Tester"));
        }
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            assertEquals(walker, storage.load(id));
            assertFalse(storage.load(UUID.randomUUID()).hasPath());
        }
    }

    @Test
    void theHistorySurvivesAReset() throws Exception {
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            storage.save(walker, new Change(Kind.ADVANCE, "Tester"));
            storage.save(PlayerData.empty(id), new Change(Kind.RESET, "console"));
            assertFalse(storage.load(id).hasPath());
            List<HistoryEntry> history = storage.history(id, 10);
            assertEquals(List.of("reset", "advance"), history.stream().map(HistoryEntry::kind).toList());
            assertNull(history.get(0).path());
            assertEquals("console", history.get(0).actor());
            assertEquals("sun", history.get(1).path());
            assertEquals(3, history.get(1).tier());
            assertEquals(1, storage.history(id, 1).size());
        }
    }

    @Test
    void olderFilesAreBackedUpAndBroughtUpToDate() throws Exception {
        createFirstVersion();
        Path backup = folder.resolve("data/burpath.db.v1.bak");
        assertFalse(Files.exists(backup));
        for (int time = 0; time < 2; time++) {
            try (SqliteStorage storage = SqliteStorage.open(file())) {
                assertEquals(walker.withXp(PlayerData.NOT_COUNTED), storage.load(id));
            }
        }
        assertEquals(List.of("sun 3"), readFirstVersion(backup));
    }

    /** A file as the first version of BurPath left it, with one player. */
    private void createFirstVersion() throws Exception {
        SqliteStorage.open(file(), List.of(FIRST)).close();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file());
             Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO players VALUES ('" + id + "', 'sun', 3, " + NOW.toEpochMilli() + ", "
                    + NOW.plusSeconds(60).toEpochMilli() + ")");
        }
    }

    private static List<String> readFirstVersion(Path file) throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT * FROM players")) {
            assertEquals(5, result.getMetaData().getColumnCount());
            List<String> players = new ArrayList<>();
            while (result.next()) {
                players.add(result.getString("path") + " " + result.getInt("tier"));
            }
            return players;
        }
    }

    @Test
    void aFailedUpdateLeavesTheOldFormatIntact() throws Exception {
        createFirstVersion();
        assertThrows(SQLException.class, () -> SqliteStorage.open(file(), List.of(FIRST,
                List.of("DELETE FROM players", "THIS IS NOT SQL"))));
        assertEquals(List.of("sun 3"), readFirstVersion(file()));
    }

    @Test
    void experienceAndQuestsAreKept() throws Exception {
        PlayerData further = walker.withXp(12_345_678_901L).withQuest(42);
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            storage.save(walker, new Change(Kind.SELECT, "Tester"));
            storage.saveProgress(List.of(further));
        }
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            assertEquals(further, storage.load(id));
            assertEquals(1, storage.history(id, 10).size(), "This is not worth an entry");
        }
    }

    @Test
    void theTopStartsWithTheHighestTierAndThenTheMostExperience() throws Exception {
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            assertEquals(List.of(), storage.top(10));
            PlayerData last = PlayerData.empty(UUID.randomUUID()).withPath("sun", NOW).withXp(1_000_000);
            PlayerData later = PlayerData.empty(UUID.randomUUID()).withPath("end", NOW)
                    .withTier(3, NOW.plusSeconds(90)).withXp(500);
            PlayerData earlier = walker.withXp(500);
            PlayerData first = PlayerData.empty(UUID.randomUUID()).withPath("void", NOW).withTier(3, NOW).withXp(501);
            storage.saveProgress(List.of(last, later, earlier, first));
            assertEquals(List.of(first, earlier, later, last), storage.top(10));
            assertEquals(List.of(first, earlier), storage.top(2));
        }
    }

    @Test
    void filesOfNewerVersionsAreRefused() throws Exception {
        SqliteStorage.open(file()).close();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file());
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = 99");
        }
        SQLException refusal = assertThrows(SQLException.class, () -> SqliteStorage.open(file()));
        assertTrue(refusal.getMessage().contains("newer version"));
    }

    @Test
    void aPlayerAndTheHistoryAreSavedTogetherOrNotAtAll() throws Exception {
        try (SqliteStorage storage = SqliteStorage.open(file())) {
            storage.save(walker, new Change(Kind.SELECT, "Tester"));
            // The history needs somebody who did it.
            assertThrows(SQLException.class, () -> storage.save(walker.withTier(5, NOW), new Change(Kind.ADVANCE, null)));
            assertEquals(walker, storage.load(id));
            assertEquals(1, storage.history(id, 10).size());
        }
    }
}
