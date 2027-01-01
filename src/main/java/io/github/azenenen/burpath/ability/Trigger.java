package io.github.azenenen.burpath.ability;

/** What sets off a triggered ability. */
public enum Trigger {
    /** The player was hurt by anything and lives. */
    DAMAGED,
    /** The player was hurt by a creature or player, also from a distance, and lives. */
    ATTACKED,
    /** The player has hit a creature or player, also from a distance. */
    HIT,
    /** The same, but whoever it was looked somewhere else. */
    BACKSTAB,
    /** A creature or player is about to hit the player. If something happens, the blow misses. */
    BLOW,
    /** A creature starts to hunt the player. */
    TARGETED,
    /** The player starts to sprint. */
    SPRINT,
    /** The player would die from what hurts them. If something happens, they do not. */
    FATAL,
    /** The player falls out of the world. If something happens, that does not hurt them. */
    VOID
}
