package io.github.azenenen.burpath.data;

import java.time.Instant;

/** One change of a player, with the Path and Tier afterwards. The Path is {@code null} after a reset. */
public record HistoryEntry(Instant at, String kind, String path, int tier, String actor) {
}
