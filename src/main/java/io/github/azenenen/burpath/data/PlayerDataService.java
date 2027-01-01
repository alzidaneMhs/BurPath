package io.github.azenenen.burpath.data;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
 *
 * <p>Experience and quests change too often for that. What a player gains is collected in memory and added to the
 * database once a minute, together with every other change of the player, and when the player leaves.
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

    /** @param edited {@code false} if the edit decided against a change */
    private record Saved(PlayerData data, boolean edited) {
    }

    /**
     * A part of what a player gained that is on its way to the database.
     *
     * @param step the Path and Tier it was gained with. The quest part only counts for these
     */
    private record Part(PlayerData step, long xp, int quest) {

        private PlayerData addTo(PlayerData current) {
            if (!current.hasPath()) {
                return current;
            }
            // Whoever is not counted yet starts with all experience they have, and this is part of it.
            long points = current.xp() == PlayerData.NOT_COUNTED ? current.xp() : current.xp() + xp;
            return current.withXp(points).withQuest(current.quest() + (current.isSameStep(step) ? quest : 0));
        }

        private boolean isEmpty() {
            return xp == 0 && quest == 0;
        }
    }

    /** What a player who is online gained and what is not known to be saved. Only for the main thread. */
    private static final class Gains {
        private long xp;
        private int quest;
        private final Set<Part> underway = Collections.newSetFromMap(new IdentityHashMap<>());

        private Part take(PlayerData step) {
            Part part = new Part(step, xp, quest);
            xp = 0;
            quest = 0;
            // Compared by identity, because two equal parts can be underway.
            underway.add(part);
            return part;
        }

        private void giveBack(Part part, PlayerData step) {
            if (underway.remove(part)) {
                xp += part.xp();
                quest += part.step().isSameStep(step) ? part.quest() : 0;
            }
        }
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
    /** The same with what was gained since then. A copy for each change, so that other threads can read it. */
    private final Map<UUID, PlayerData> live = new ConcurrentHashMap<>();
    private final Map<UUID, Gains> gains = new HashMap<>();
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

    /**
     * The data of an online player, including what was gained but not saved yet, or empty while it is not loaded.
     * Works on every thread.
     */
    public Optional<PlayerData> get(UUID id) {
        return Optional.ofNullable(live.get(id));
    }

    /** Adds experience or progress in the quest to an online player who has a Path. */
    public void gain(Player player, long xp, int quest) {
        UUID id = player.getUniqueId();
        if (online.containsKey(id) && online.get(id).hasPath()) {
            Gains gained = gains.computeIfAbsent(id, key -> new Gains());
            gained.xp += xp;
            gained.quest += quest;
            refresh(id);
        }
    }

    private void refresh(UUID id) {
        PlayerData current = online.get(id);
        Gains gained = gains.get(id);
        if (gained != null && current.hasPath()) {
            for (Part part : gained.underway) {
                current = part.addTo(current);
            }
            if (gained.xp != 0 || gained.quest != 0) {
                current = new Part(current, gained.xp, gained.quest).addTo(current);
            }
        }
        live.put(id, current);
    }

    /** Saves what the players who are online have gained. */
    public void saveGains() {
        save(gains.keySet().stream().filter(online::containsKey).toList());
    }

    private void save(Collection<UUID> players) {
        Map<UUID, Part> parts = new HashMap<>();
        for (UUID id : players) {
            Gains gained = gains.get(id);
            if (gained != null && (gained.xp != 0 || gained.quest != 0)) {
                parts.put(id, gained.take(online.get(id)));
            }
        }
        if (parts.isEmpty()) {
            return;
        }
        Map<UUID, Gains> owners = new HashMap<>();
        parts.keySet().forEach(id -> owners.put(id, gains.get(id)));
        run(() -> {
            List<PlayerData> changed = new ArrayList<>();
            for (Map.Entry<UUID, Part> entry : parts.entrySet()) {
                PlayerData current = storage.load(entry.getKey());
                if (current.hasPath()) {
                    changed.add(entry.getValue().addTo(current));
                }
            }
            storage.saveProgress(changed);
            changed.forEach(this::updatePreloaded);
            return changed;
        }, error -> plugin.getLogger().log(Level.SEVERE, "Could not save what players gained. It is tried again for "
                + "those who stay online. " + describe(parts), error)).whenComplete((changed, error) -> {
            owners.forEach((id, owner) -> settle(id, owner, parts.get(id), error == null));
            if (error == null) {
                changed.forEach(this::accept);
            }
        });
    }

    private static String describe(Map<UUID, Part> parts) {
        List<String> texts = new ArrayList<>();
        parts.forEach((id, part) -> texts.add(id + ": " + part.xp() + " XP, " + part.quest() + " of the quest"));
        return String.join("; ", texts);
    }

    /** Ends the way of a part, before the new data replaces the old one. */
    private void settle(UUID id, Gains owner, Part part, boolean saved) {
        if (saved) {
            owner.underway.remove(part);
        } else if (online.containsKey(id)) {
            owner.giveBack(part, online.get(id));
        }
        if (gains.get(id) == owner && online.containsKey(id)) {
            refresh(id);
        }
    }

    /** Takes over saved data that only has more experience or more of the quest, without telling anybody. */
    private void accept(PlayerData changed) {
        if (online.containsKey(changed.id())) {
            online.put(changed.id(), changed);
            refresh(changed.id());
        }
    }

    private void updatePreloaded(PlayerData changed) {
        // Somebody may be connecting right now with what was loaded before.
        preloaded.computeIfPresent(changed.id(), (key, entry) -> new Preloaded(changed, entry.nanos()));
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
            // Whoever has left and come back in the meantime is a new player for the server.
            Player present = plugin.getServer().getPlayer(id);
            if (present == null || online.containsKey(id)) {
                return;
            }
            if (error == null) {
                publish(present, data);
            } else {
                plugin.getLogger().log(Level.SEVERE, "Could not load " + player.getName() + ". BurPath stays off for "
                        + "this player and tries again.", error);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    Player waiting = plugin.getServer().getPlayer(id);
                    if (waiting != null && !online.containsKey(id)) {
                        loadOnline(waiting);
                    }
                }, retryTicks);
            }
        });
    }

    private void publish(Player player, PlayerData data) {
        UUID id = player.getUniqueId();
        PlayerData before = online.put(id, data);
        Gains gained = gains.get(id);
        if (gained != null && (before == null || !before.isSameStep(data))) {
            // It was for the Tier before.
            gained.quest = 0;
        }
        refresh(id);
        onChange.accept(player);
    }

    public void quit(Player player) {
        UUID id = player.getUniqueId();
        if (online.containsKey(id)) {
            save(List.of(id));
        }
        gains.remove(id);
        online.remove(id);
        live.remove(id);
    }

    /** Loads the saved data of any player. The result arrives on the main thread. */
    public CompletableFuture<PlayerData> load(UUID id) {
        return run(() -> storage.load(id));
    }

    public CompletableFuture<List<HistoryEntry>> history(UUID id, int limit) {
        return run(() -> storage.history(id, limit));
    }

    /** The players who got furthest, the first one first, with what those who are online gained until now. */
    public CompletableFuture<List<PlayerData>> top(int limit) {
        saveGains();
        return run(() -> storage.top(limit));
    }

    /**
     * Changes the data of any player. The result arrives on the main thread after everything is saved and an
     * online player has the new data. It is {@code null} if the edit decided against a change.
     *
     * @param change for the history, or {@code null} if it does not belong there
     */
    public CompletableFuture<PlayerData> update(UUID id, Change change, Edit edit) {
        Gains owner = gains.get(id);
        Part part = owner == null || !online.containsKey(id) ? null : owner.take(online.get(id));
        return run(() -> {
            PlayerData current = storage.load(id);
            PlayerData complete = part == null || part.isEmpty() ? current : part.addTo(current);
            PlayerData changed = edit.apply(complete);
            if (changed == null) {
                if (complete != current) {
                    storage.saveProgress(List.of(complete));
                    updatePreloaded(complete);
                }
                return new Saved(complete, false);
            }
            if (change == null) {
                storage.saveProgress(List.of(changed));
            } else {
                storage.save(changed, change);
            }
            updatePreloaded(changed);
            if (change != null && logging.getAsBoolean()) {
                try {
                    log.write(changed, change);
                } catch (IOException exception) {
                    plugin.getLogger().log(Level.WARNING, "Could not write the progression log", exception);
                }
            }
            return new Saved(changed, true);
        }, error -> {
            if (part != null && !part.isEmpty()) {
                plugin.getLogger().warning("Not saved yet: " + describe(Map.of(id, part)));
            }
        }).whenComplete((saved, error) -> {
            if (part != null) {
                settle(id, owner, part, error == null);
            }
            Player player = plugin.getServer().getPlayer(id);
            if (error == null && player != null && online.containsKey(id)) {
                if (saved.edited()) {
                    publish(player, saved.data());
                } else {
                    accept(saved.data());
                }
            }
        }).thenApply(saved -> saved.edited() ? saved.data() : null);
    }

    private interface Query<T> {
        T run() throws SQLException;
    }

    private <T> CompletableFuture<T> run(Query<T> query) {
        return run(query, error -> { });
    }

    /**
     * Runs a query on the storage thread and completes on the main thread.
     *
     * @param failed called on the storage thread, also if the server is stopping and nothing completes any more
     */
    private <T> CompletableFuture<T> run(Query<T> query, Consumer<Exception> failed) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    T value = query.run();
                    onMainThread(() -> result.complete(value));
                } catch (SQLException | RuntimeException exception) {
                    failed.accept(exception);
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
        live.clear();
        gains.clear();
        preloaded.clear();
    }
}
