package io.github.azenenen.burpath.data;

import java.time.Instant;
import java.util.UUID;

/**
 * What is saved about a player.
 *
 * @param path       ID of the chosen Path, or {@code null} if the player has not chosen yet
 * @param tier       the saved Tier, which can be higher than the highest one that is configured
 * @param selectedAt when the Path was chosen, or {@code null}
 * @param tierSince  when the Tier was reached, or {@code null}
 * @param xp         experience points collected on the Path, or {@link #NOT_COUNTED}
 * @param quest      how much of the quest for the next Tier is done
 */
public record PlayerData(UUID id, String path, int tier, Instant selectedAt, Instant tierSince, long xp, int quest) {

    /** The player chose the Path before BurPath counted experience. */
    public static final long NOT_COUNTED = -1;

    public static PlayerData empty(UUID id) {
        return new PlayerData(id, null, 0, null, null, 0, 0);
    }

    public boolean hasPath() {
        return path != null;
    }

    /** The experience points that count. */
    public long points() {
        return Math.max(0, xp);
    }

    /** Whether something that was done for the next Tier of one of them also counts for the other. */
    public boolean isSameStep(PlayerData other) {
        return hasPath() && path.equals(other.path) && tier == other.tier;
    }

    /** Changes the Path. A first Path starts at Tier 0; a changed one keeps the Tier and experience. */
    public PlayerData withPath(String newPath, Instant now) {
        return new PlayerData(id, newPath, tier, now, hasPath() ? tierSince : now, xp, 0);
    }

    /** Changes the Tier. The quest for the one after it starts from the beginning. */
    public PlayerData withTier(int newTier, Instant now) {
        return new PlayerData(id, path, newTier, selectedAt, now, xp, 0);
    }

    public PlayerData withXp(long points) {
        return new PlayerData(id, path, tier, selectedAt, tierSince, points, quest);
    }

    public PlayerData withQuest(int done) {
        return new PlayerData(id, path, tier, selectedAt, tierSince, xp, done);
    }
}
