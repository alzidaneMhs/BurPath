package io.github.azenenen.burpath.data;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** Saves players. Only the storage thread may use it. */
public interface Storage extends AutoCloseable {

    /** Loads a player. Players who are not saved get empty data. */
    PlayerData load(UUID id) throws SQLException;

    /** Saves a player and the history entry together, or neither of them. */
    void save(PlayerData data, Change change) throws SQLException;

    /** Saves players without a history entry, for what changes all the time. All of them or none. */
    void saveProgress(List<PlayerData> players) throws SQLException;

    /** The players who got furthest, the first one first. */
    List<PlayerData> top(int limit) throws SQLException;

    /** The latest entries first. */
    List<HistoryEntry> history(UUID id, int limit) throws SQLException;

    @Override
    void close() throws SQLException;
}
