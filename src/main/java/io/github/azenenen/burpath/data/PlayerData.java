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
 */
public record PlayerData(UUID id, String path, int tier, Instant selectedAt, Instant tierSince) {

    public static PlayerData empty(UUID id) {
        return new PlayerData(id, null, 0, null, null);
    }

    public boolean hasPath() {
        return path != null;
    }

    /** Changes the Path. A first Path starts at Tier 0; a changed one keeps the Tier. */
    public PlayerData withPath(String newPath, Instant now) {
        return new PlayerData(id, newPath, tier, now, hasPath() ? tierSince : now);
    }

    public PlayerData withTier(int newTier, Instant now) {
        return new PlayerData(id, path, newTier, selectedAt, now);
    }
}
