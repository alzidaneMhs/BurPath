package io.github.azenenen.burpath.data;

import java.util.Locale;

/**
 * Why data changes. Kept in the history.
 *
 * @param actor who did it: the name of a player, or "console"
 */
public record Change(Kind kind, String actor) {

    public enum Kind {
        SELECT, ADVANCE, SET_PATH, SET_TIER, RESET;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
