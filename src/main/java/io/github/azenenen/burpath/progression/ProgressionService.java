package io.github.azenenen.burpath.progression;

import io.github.azenenen.burpath.api.PathSelectEvent;
import io.github.azenenen.burpath.api.TierAdvanceEvent;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.Change;
import io.github.azenenen.burpath.data.Change.Kind;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.quest.Quest;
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

    /** Whether BurPath does something for this player here. */
    public boolean isOn(Player player) {
        return path(player).isPresent() && player.hasPermission("burpath.use")
                && !configuration.get().settings().disabledWorlds().contains(player.getWorld().getName());
    }

    /** The level that counts for the next Tier. */
    public int level(Player player) {
        return !configuration.get().tiers().pathLevels() ? player.getLevel()
                : data.get(player.getUniqueId()).map(saved -> Experience.level(saved.points())).orElse(0);
    }

    /** What a player still has to do for the next Tier. */
    public Optional<Quest> openQuest(Player player) {
        return isOn(player) ? openQuest(data.get(player.getUniqueId()).orElseThrow()) : Optional.empty();
    }

    /** How much a player has done for the quest of the next Tier, never more than it needs. */
    public int questDone(Player player, Quest quest) {
        return Math.min(quest.amount(), data.get(player.getUniqueId()).map(PlayerData::quest).orElse(0));
    }

    private Optional<Quest> openQuest(PlayerData saved) {
        return configuration.get().nextQuest(saved).filter(quest -> saved.quest() < quest.amount());
    }

    /** Adds experience to the Path of a player. */
    public void gain(Player player, int points) {
        gain(player, points, 0);
    }

    /** Adds something that a player did for a quest that is still open. */
    public void workOn(Player player, Quest quest, int amount) {
        int before = data.get(player.getUniqueId()).orElseThrow().quest();
        int added = Math.min(amount, quest.amount() - before);
        announcer.quest(player, quest, before, before + added);
        gain(player, 0, added);
    }

    private void gain(Player player, int points, int quest) {
        boolean ready = check(player) == Outcome.DONE;
        data.gain(player, points, quest);
        if (!ready && check(player) == Outcome.DONE) {
            announcer.available(player, tier(player) + 1);
        }
    }

    /** Lets those who chose their Path before experience was counted start with what they have. */
    public void startCounting(Player player) {
        UUID id = player.getUniqueId();
        if (data.get(id).filter(saved -> saved.hasPath() && saved.xp() == PlayerData.NOT_COUNTED).isEmpty()) {
            return;
        }
        long points = Experience.of(player);
        TierTable tiers = configuration.get().tiers();
        data.update(id, null, current -> !current.hasPath() || current.xp() != PlayerData.NOT_COUNTED ? null
                : current.withXp(Math.max(points, tiers.points(current.tier())))).exceptionally(error -> {
                    logger.log(Level.SEVERE, "Could not save the first experience of " + player.getName(), error);
                    return null;
                });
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
        if (!tiers.levelFits(level(player), tiers.tier(saved.get().tier() + 1).level())) {
            return tiers.exactLevel() ? Outcome.LEVEL_NOT_EXACT : Outcome.LEVEL_TOO_LOW;
        }
        return openQuest(saved.get()).isPresent() ? Outcome.QUEST_OPEN : Outcome.DONE;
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
        long points = Experience.of(player);
        return data.update(id, new Change(Kind.SELECT, player.getName()),
                current -> current.hasPath() ? null : current.withPath(pathId, Instant.now()).withXp(points))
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
                current -> current.isSameStep(before) ? withTier(current, next, tiers) : null)
                .handle((changed, error) -> {
                    busy.remove(id);
                    Outcome outcome = outcome(changed, error);
                    if (outcome != Outcome.DONE) {
                        giveBack(player, price);
                    } else if (player.isOnline()) {
                        // The files may have been changed in the meantime.
                        PathDefinition path = configuration.get().paths().get(changed.path());
                        if (path != null) {
                            announcer.advanced(player, path, next, price);
                        }
                    }
                    return outcome;
                });
    }

    /** Nobody at a Tier has less experience than it takes to get there, so that the next one is not further away. */
    private static PlayerData withTier(PlayerData current, int tier, TierTable tiers) {
        PlayerData changed = current.withTier(tier, Instant.now());
        // Who is not counted yet gets the same when they join, see startCounting.
        return current.xp() == PlayerData.NOT_COUNTED ? changed
                : changed.withXp(Math.max(current.xp(), tiers.points(tier)));
    }

    private void giveBack(Player player, int levels) {
        if (levels > 0) {
            // Whoever has left and come back in the meantime is a new player for the server.
            Player present = player.getServer().getPlayer(player.getUniqueId());
            if (present != null) {
                present.setLevel(present.getLevel() + levels);
                announcer.levelsReturned(present, levels);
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
        TierTable tiers = configuration.get().tiers();
        return administrate(id, new Change(Kind.SET_TIER, actor),
                current -> current.hasPath() ? withTier(current, tier, tiers) : null, Outcome.NO_PATH);
    }

    /** Sets the level that any player who has a Path has reached on it. */
    public CompletableFuture<Outcome> setLevel(UUID id, int level, String actor) {
        return administrate(id, new Change(Kind.SET_LEVEL, actor),
                current -> current.hasPath() ? current.withXp(Experience.points(level)) : null, Outcome.NO_PATH);
    }

    /** Sets how much any player who has a Path has done for the quest of the next Tier. */
    public CompletableFuture<Outcome> setQuest(UUID id, int done, String actor) {
        return administrate(id, new Change(Kind.SET_QUEST, actor),
                current -> current.hasPath() ? current.withQuest(done) : null, Outcome.NO_PATH);
    }

    /** Removes Path, Tier and experience of any player. The history stays. */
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
