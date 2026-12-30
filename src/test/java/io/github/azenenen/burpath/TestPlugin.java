package io.github.azenenen.burpath;

import io.github.azenenen.burpath.data.Change;
import io.github.azenenen.burpath.data.HistoryEntry;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.Storage;
import io.github.azenenen.burpath.util.Platform;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** The plugin with replacements for what the simulated server lacks, and with a storage that can fail. */
public class TestPlugin extends BurPathPlugin {

    /** Asks for no history, but completes {@link #storageReached}. */
    static final int REACH_ONLY = -1;

    final FakePlatform platform = new FakePlatform();
    volatile boolean storageFails;
    /** Completed on the storage thread as soon as it gets there. */
    volatile CompletableFuture<Void> storageReached;

    @Override
    protected Platform createPlatform() {
        return platform;
    }

    @Override
    protected Storage createStorage(Path file) throws SQLException, IOException {
        Storage real = super.createStorage(file);
        return new Storage() {
            private void check() throws SQLException {
                if (storageFails) {
                    throw new SQLException("The disk is full (test)");
                }
            }

            @Override
            public PlayerData load(UUID id) throws SQLException {
                check();
                return real.load(id);
            }

            @Override
            public void save(PlayerData data, Change change) throws SQLException {
                check();
                real.save(data, change);
            }

            @Override
            public void saveProgress(List<PlayerData> players) throws SQLException {
                check();
                real.saveProgress(players);
            }

            @Override
            public List<PlayerData> top(int limit) throws SQLException {
                check();
                return real.top(limit);
            }

            @Override
            public List<HistoryEntry> history(UUID id, int limit) throws SQLException {
                if (limit == REACH_ONLY) {
                    storageReached.complete(null);
                    return List.of();
                }
                return real.history(id, limit);
            }

            @Override
            public void close() throws SQLException {
                real.close();
            }
        };
    }
}
