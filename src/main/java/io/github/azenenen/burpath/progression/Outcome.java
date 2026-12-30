package io.github.azenenen.burpath.progression;

import java.util.Locale;

/** What came of choosing a Path, advancing or a change by an administrator. */
public enum Outcome {
    DONE, NOT_LOADED, STORAGE_FAILED, BUSY, HAS_PATH, NO_PATH, UNKNOWN_PATH, MAX_TIER, LEVEL_TOO_LOW,
    LEVEL_NOT_EXACT, QUEST_OPEN, CANCELLED, CHANGED;

    /** The text in messages.yml that explains it to the player. There is none for {@link #DONE}. */
    public String message() {
        return "result." + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
