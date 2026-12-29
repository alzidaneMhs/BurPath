package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.integration.RegionGuard;
import io.github.azenenen.burpath.util.Platform;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/** Something an ability does at one moment. */
public interface Action {

    /**
     * Where and why an ability runs.
     *
     * @param cause         the attacker or hunter, or {@code null}
     * @param detectPlayers whether players may be found
     * @param particles     whether particles are allowed
     * @param hide          keeps creatures from noticing the player for a number of ticks
     */
    record Context(Player player, Entity cause, Platform platform, RegionGuard regions, Messages messages,
                   boolean detectPlayers, boolean particles, java.util.function.IntConsumer hide) {
    }

    /** Returns whether anything happened. If not, the ability does not start its cooldown. */
    boolean run(Context context);

    /** Whether the action shows a text above the hotbar itself. */
    default boolean hasOwnText() {
        return false;
    }
}
