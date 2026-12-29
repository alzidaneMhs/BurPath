package io.github.azenenen.burpath.ability;

public enum AbilityType {
    /** Always on. */
    PASSIVE,
    /** On while the conditions are met. */
    CONDITIONAL,
    /** Runs again and again while the conditions are met. */
    PERIODIC,
    /** Runs when something happens, then waits. */
    TRIGGERED;

    /** Whether it has effects that stay, rather than actions. */
    public boolean isLasting() {
        return this == PASSIVE || this == CONDITIONAL;
    }
}
