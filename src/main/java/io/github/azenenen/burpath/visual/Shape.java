package io.github.azenenen.burpath.visual;

import java.util.function.Supplier;
import org.bukkit.Location;

/** One part of a visual, as written in visuals.yml. */
public interface Shape {

    /**
     * Begins it.
     *
     * @param place the middle of it, which can move
     * @return {@code null} if it cannot be shown right now
     */
    Scene open(Stage stage, Supplier<Location> place, Spot spot);

    /** Whether it can be heard and not seen. */
    default boolean isSound() {
        return false;
    }
}
