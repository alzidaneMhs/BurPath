package io.github.azenenen.burpath.data;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.entity.Player;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Keeps the data of players who are online and changes it. The database is always changed first and the memory
 * only after that, one change at a time, so nothing can be granted twice or be lost.
 */
public final class PlayerDataService {

    /** Decides on the storage thread what the data becomes. */
    public interface Edit {

        /**
         * @param current what is saved at this moment
         * @return the new data, or {@code null} to change nothing
         */
        PlayerData apply(PlayerData current);
    }

    private record Preloaded(PlayerData data, long nanos) {
    }

    private static final long PRELOAD_LIFETIME = TimeUnit.MINUTES.toNanos(2);

    private final JavaPlugin plugin;
    private final Storage storage;
    private final ProgressionLog log;
    private final BooleanSupplier logging;
    private final int retryTicks;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            task -> new Thread(task, "BurPath storage"));
    /** Loaded while the player was connecting. */
    private final Map<UUID, Preloaded> preloaded = new ConcurrentHashMap<>();
    /** Also read by the chat, which runs on other threads. */
    private final Map<UUID, PlayerData> online = new ConcurrentHashMap<>();
    private Consumer<Player> onChange = player -> { };

    /** @param logging whether changes are also written to a readable file */
    public PlayerDataService(JavaPlugin plugin, Storage storage, Path logFolder, BooleanSupplier logging,
                             int retryTicks) {
        this.plugin = plugin;
        this.storage = storage;
        this.log = new ProgressionLog(logFolder);
        this.logging = logging;
        this.retryTicks = retryTicks;
    }

    /** Called on the main thread when the data of an online player was loaded or has changed. */
    public void onChange(Consumer<Player> listener) {
        onChange = listener;
    }

    /** The data of an online player, or empty while it is not loaded. Works on every thread. */
    public Optional<PlayerData> get(UUID id) {
        return Optional.ofNullable(online.get(id));
    }

    /** Loads a connecting player. Waits for it, so it must not run on the main thread. */
    public void preload(UUID id) {
        long now = System.nanoTime();
        preloaded.values().removeIf(entry -> now - entry.nanos() > PRELOAD_LIFETIME);
        try {
            executor.submit(() -> preloaded.put(id, new Preloaded(storage.load(id), System.nanoTime())))
                    .get(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
            // Joining tries it again and keeps trying.
            plugin.getLogger().log(Level.WARNING, "Could not load " + id + " while connecting", exception.getCause());
        } catch (TimeoutException | RejectedExecutionException exception) {
            plugin.getLogger().warning("Loading " + id + " takes long, the player joins without it for now.");
        }
    }

    /** Makes the data of a player available, right away if it was loaded while connecting. */
    public void join(Player player) {
        Preloaded ready = preloaded.remove(player.getUniqueId());
        if (ready != null) {
            publish(player, ready.data());
        } else {
            loadOnline(player);
        }
    }

    private void loadOnline(Player player) {
        UUID id = player.getUniqueId();
        load(id).whenComplete((data, error) -> {
            if (!player.isOnline() || online.containsKey(id)) {
                return;
            }
            if (error == null) {
                publish(player, data);
            } else {
                plugin.getLogger().log(Level.SEVERE, "Could not load " + player.getName() + ". BurPath stays off for "
                        + "this player and tries again.", error);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline() && !online.containsKey(id)) {
                        loadOnline(player);
                    }
                }, retryTicks);
            }
        });
    }

    private void publish(Player player, PlayerData data) {
        online.put(player.getUniqueId(), data);
        onChange.accept(player);
    }

    public void quit(Player player) {
        online.remove(player.getUniqueId());
    }

    /** Loads the saved data of any player. The result arrives on the main thread. */
    public CompletableFuture<PlayerData> load(UUID id) {
        return run(() -> storage.load(id));
    }

    public CompletableFuture<List<HistoryEntry>> history(UUID id, int limit) {
        return run(() -> storage.history(id, limit));
    }

    /**
     * Changes the data of any player. The result arrives on the main thread after everything is saved and an
     * online player has the new data. It is {@code null} if the edit decided against a change.
     */
    public CompletableFuture<PlayerData> update(UUID id, Change change, Edit edit) {
        return run(() -> {
            PlayerData changed = edit.apply(storage.load(id));
            if (changed == null) {
                return null;
            }
            storage.save(changed, change);
            // Somebody may be connecting right now with what was loaded before.
            preloaded.computeIfPresent(id, (key, entry) -> new Preloaded(changed, entry.nanos()));
            if (logging.getAsBoolean()) {
                try {
                    log.write(changed, change);
                } catch (IOException exception) {
                    plugin.getLogger().log(Level.WARNING, "Could not write the progression log", exception);
                }
            }
            return changed;
        }).thenApply(changed -> {
            Player player = plugin.getServer().getPlayer(id);
            if (changed != null && player != null && online.containsKey(id)) {
                publish(player, changed);
            }
            return changed;
        });
    }

    private interface Query<T> {
        T run() throws SQLException;
    }

    /** Runs a query on the storage thread and completes on the main thread. */
    private <T> CompletableFuture<T> run(Query<T> query) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    T value = query.run();
                    onMainThread(() -> result.complete(value));
                } catch (SQLException | RuntimeException exception) {
                    onMainThread(() -> result.completeExceptionally(exception));
                }
            });
        } catch (RejectedExecutionException exception) {
            result.completeExceptionally(new CompletionException("BurPath is shutting down", exception));
        }
        return result;
    }

    private void onMainThread(Runnable task) {
        try {
            plugin.getServer().getScheduler().runTask(plugin, task);
        } catch (IllegalPluginAccessException exception) {
            // The server is stopping. Everything is saved, and nobody is left to be told.
        }
    }

    /** Finishes what is still to be saved and closes the storage. */
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                plugin.getLogger().severe("Not everything could be saved in time.");
                executor.shutdownNow();
            }
            storage.close();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (SQLException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not close the storage", exception);
        }
        online.clear();
        preloaded.clear();
    }
}
