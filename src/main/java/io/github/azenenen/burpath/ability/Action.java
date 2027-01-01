package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.integration.RegionGuard;
import io.github.azenenen.burpath.util.Platform;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** Something an ability does at one moment. */
public interface Action {

    /**
     * Where and why an ability runs.
     *
     * @param cause     the attacker or hunter, or {@code null}
     * @param place     where the middle of it is, which is the player unless a zone stays where it is
     * @param start     where the player was when it began
     * @param reached   everybody that the ability has reached so far
     * @param situation what conditions are checked with
     * @param hide      keeps creatures from noticing the player for a number of ticks
     */
    record Context(Powers powers, Ability ability, Player player, Entity cause, Supplier<Location> place,
                   Location start, Set<LivingEntity> reached, Supplier<Condition.Situation> situation,
                   IntConsumer hide) {

        Context at(Supplier<Location> elsewhere) {
            return new Context(powers, ability, player, cause, elsewhere, start, reached, situation, hide);
        }

        Platform platform() {
            return powers.platform();
        }

        RegionGuard regions() {
            return powers.regions();
        }

        Settings settings() {
            return powers.settings();
        }

        Messages messages() {
            return powers.configuration().messages();
        }

        boolean allows(List<Condition> conditions) {
            return conditions.isEmpty() || Condition.all(conditions, situation.get());
        }
    }

    /** Returns whether anything happened. If not, the ability does not start its cooldown. */
    boolean run(Context context);

    /** Whether the action shows a text above the hotbar itself. */
    default boolean hasOwnText() {
        return false;
    }

    /** Whether it can be started by somebody who is frozen, because it frees them. */
    default boolean breaksFree() {
        return false;
    }

    /** Whether it does nothing at all outside of a fight, unless the player starts it themself. */
    default boolean needsFight() {
        return false;
    }

    /** How far it looks for somebody around the player, or 0 if it does not. */
    default double reach() {
        return 0;
    }

    /** Runs all of them. Returns whether anything happened. */
    static boolean runAll(List<Action> actions, Context context) {
        boolean worked = false;
        for (Action action : actions) {
            worked |= action.run(context);
        }
        return worked;
    }
}
