package io.github.azenenen.burpath.ability;

/** What sets off a triggered ability. */
public enum Trigger {
    /** The player was hurt by anything and lives. */
    DAMAGED,
    /** The player was hurt by a creature or player, also from a distance, and lives. */
    ATTACKED,
    /** A creature starts to hunt the player. */
    TARGETED,
    /** The player starts to sprint. */
    SPRINT
}
