package io.github.azenenen.burpath.progression;

import io.github.azenenen.burpath.api.PathSelectEvent;
import io.github.azenenen.burpath.api.TierAdvanceEvent;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.Change;
import io.github.azenenen.burpath.data.Change.Kind;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.path.PathDefinition;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.entity.Player;

/**
 * Chooses Paths and raises Tiers. Every rule is checked here again, no matter what a menu has shown, and once more
 * against the saved data at the moment of saving.
 */
public final class ProgressionService {

    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;
    private final Announcer announcer;
    private final Logger logger;
    /** Players whose choice or advancement is being saved. */
    private final Set<UUID> busy = new HashSet<>();

    public ProgressionService(Supplier<Configuration> configuration, PlayerDataService data, Announcer announcer,
                              Logger logger) {
        this.configuration = configuration;
        this.data = data;
        this.announcer = announcer;
        this.logger = logger;
    }

    /** The Path of a player, or empty without one, while loading, or if it is no longer in the configuration. */
    public Optional<PathDefinition> path(Player player) {
        return data.get(player.getUniqueId()).filter(PlayerData::hasPath)
                .map(saved -> configuration.get().paths().get(saved.path()));
    }

    /** The Tier that counts right now, 0 without a Path. */
    public int tier(Player player) {
        return data.get(player.getUniqueId()).map(saved -> configuration.get().tiers().effective(saved.tier()))
                .orElse(0);
    }

    /** Whether a player could advance, and if not, why. */
    public Outcome check(Player player) {
        Optional<PlayerData> saved = data.get(player.getUniqueId());
        if (saved.isEmpty()) {
            return Outcome.NOT_LOADED;
        }
        if (!saved.get().hasPath()) {
            return Outcome.NO_PATH;
        }
        if (path(player).isEmpty()) {
            return Outcome.UNKNOWN_PATH;
        }
        TierTable tiers = configuration.get().tiers();
        if (saved.get().tier() >= tiers.maxTier()) {
            return Outcome.MAX_TIER;
        }
        if (!tiers.levelFits(player.getLevel(), tiers.tier(saved.get().tier() + 1).level())) {
            return tiers.exactLevel() ? Outcome.LEVEL_NOT_EXACT : Outcome.LEVEL_TOO_LOW;
        }
        return Outcome.DONE;
    }

    /** Gives a player their first Path. */
    public CompletableFuture<Outcome> choose(Player player, String pathId) {
        UUID id = player.getUniqueId();
        Optional<PlayerData> saved = data.get(id);
        PathDefinition path = configuration.get().paths().get(pathId);
        if (saved.isEmpty()) {
            return result(Outcome.NOT_LOADED);
        }
        if (saved.get().hasPath()) {
            return result(Outcome.HAS_PATH);
        }
        if (path == null || !path.selectable()) {
            return result(Outcome.UNKNOWN_PATH);
        }
        if (busy.contains(id)) {
            return result(Outcome.BUSY);
        }
        if (!new PathSelectEvent(player, pathId).callEvent()) {
            return result(Outcome.CANCELLED);
        }
        busy.add(id);
        return data.update(id, new Change(Kind.SELECT, player.getName()),
                current -> current.hasPath() ? null : current.withPath(pathId, Instant.now()))
                .handle((changed, error) -> {
                    busy.remove(id);
                    Outcome outcome = outcome(changed, error);
                    if (outcome == Outcome.DONE && player.isOnline()) {
                        announcer.chosen(player, path);
                    }
                    return outcome;
                });
    }

    /** Raises the Tier of a player by one. */
    public CompletableFuture<Outcome> advance(Player player) {
        UUID id = player.getUniqueId();
        if (busy.contains(id)) {
            return result(Outcome.BUSY);
        }
        Outcome check = check(player);
        if (check != Outcome.DONE) {
            return result(check);
        }
        PlayerData before = data.get(id).orElseThrow();
        int next = before.tier() + 1;
        if (!new TierAdvanceEvent(player, before.path(), next).callEvent()) {
            return result(Outcome.CANCELLED);
        }
        // Other plugins may have changed something during the event.
        check = check(player);
        if (check != Outcome.DONE) {
            return result(check);
        }
        TierTable tiers = configuration.get().tiers();
        int price = tiers.consumeLevels() ? tiers.tier(next).level() : 0;
        // Taken before saving, so that the same levels cannot be spent elsewhere in the meantime.
        player.setLevel(player.getLevel() - price);
        busy.add(id);
        return data.update(id, new Change(Kind.ADVANCE, player.getName()),
                current -> before.path().equals(current.path()) && current.tier() == before.tier()
                        ? current.withTier(next, Instant.now()) : null)
                .handle((changed, error) -> {
                    busy.remove(id);
                    Outcome outcome = outcome(changed, error);
                    if (outcome != Outcome.DONE) {
                        giveBack(player, price);
                    } else if (player.isOnline()) {
                        announcer.advanced(player, configuration.get().paths().get(changed.path()), next, price);
                    }
                    return outcome;
                });
    }

    private void giveBack(Player player, int levels) {
        if (levels > 0) {
            if (player.isOnline()) {
                player.setLevel(player.getLevel() + levels);
                announcer.levelsReturned(player, levels);
            } else {
                logger.warning(player.getName() + " left before " + levels
                        + " levels of a failed advancement could be returned.");
            }
        }
    }

    private Outcome outcome(PlayerData changed, Throwable error) {
        if (error != null) {
            logger.log(Level.SEVERE, "Could not save a change", error);
            return Outcome.STORAGE_FAILED;
        }
        return changed == null ? Outcome.CHANGED : Outcome.DONE;
    }

    private static CompletableFuture<Outcome> result(Outcome outcome) {
        return CompletableFuture.completedFuture(outcome);
    }

    /** Sets the Path of any player. Without a Path so far, the player starts at Tier 0; otherwise the Tier stays. */
    public CompletableFuture<Outcome> setPath(UUID id, String pathId, String actor) {
        return administrate(id, new Change(Kind.SET_PATH, actor),
                current -> pathId.equals(current.path()) ? current : current.withPath(pathId, Instant.now()),
                Outcome.CHANGED);
    }

    /** Sets the Tier of any player who has a Path. */
    public CompletableFuture<Outcome> setTier(UUID id, int tier, String actor) {
        return administrate(id, new Change(Kind.SET_TIER, actor),
                current -> current.hasPath() ? current.withTier(tier, Instant.now()) : null, Outcome.NO_PATH);
    }

    /** Removes Path and Tier of any player. The history stays. */
    public CompletableFuture<Outcome> reset(UUID id, String actor) {
        return administrate(id, new Change(Kind.RESET, actor),
                current -> current.hasPath() ? PlayerData.empty(id) : null, Outcome.NO_PATH);
    }

    private CompletableFuture<Outcome> administrate(UUID id, Change change, PlayerDataService.Edit edit,
                                                    Outcome unchanged) {
        return data.update(id, change, edit).handle((changed, error) -> {
            Outcome outcome = outcome(changed, error);
            return outcome == Outcome.CHANGED ? unchanged : outcome;
        });
    }
}
