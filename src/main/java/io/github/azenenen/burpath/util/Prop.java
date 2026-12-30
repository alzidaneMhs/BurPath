package io.github.azenenen.burpath.util;

import org.bukkit.Location;

/** Something that can only be seen, and that must be taken away again. */
@FunctionalInterface
public interface Prop {

    void remove();

    /** Follows a creature that it belongs to. */
    default void moveTo(Location location) {
    }
}
