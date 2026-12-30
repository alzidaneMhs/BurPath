package io.github.azenenen.burpath.ability;

/** Which creatures an ability reaches, from few to many. */
public enum Creatures {
    NONE,
    /** Monsters, and whatever hunts the player. */
    HOSTILE,
    /** Every one, also animals, villagers, golems and calm Endermen. */
    ALL;

    Creatures atMost(Creatures limit) {
        return compareTo(limit) < 0 ? this : limit;
    }
}
