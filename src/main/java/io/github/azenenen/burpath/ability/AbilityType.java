package io.github.azenenen.burpath.ability;

public enum AbilityType {
    /** Always on. */
    PASSIVE,
    /** On while the conditions are met. */
    CONDITIONAL,
    /** Runs again and again while the conditions are met. */
    PERIODIC,
    /** Runs when something happens, then waits. */
    TRIGGERED,
    /** Runs when the player sneaks and presses the key that swaps the hands, then waits. */
    ACTIVE;

    /** Whether it has to rest after it ran. */
    public boolean needsRest() {
        return this == TRIGGERED || this == ACTIVE;
    }

    /** Whether it has effects that stay, rather than actions. */
    public boolean isLasting() {
        return this == PASSIVE || this == CONDITIONAL;
    }
}
