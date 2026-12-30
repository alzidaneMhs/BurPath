package io.github.azenenen.burpath.visual;

import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Where a visual is, and because of whom.
 *
 * @param place  where it is right now
 * @param start  where the player was when it began
 * @param source where it comes from, for example the player whose lightning hits somebody
 * @param owner  whoever cannot see this player does not see the visual either
 * @param anchor whoever the visual goes with
 */
public record Spot(Supplier<Location> place, Location start, Location source, Player owner, Entity anchor) {

    /** Around a player. */
    public static Spot around(Player player) {
        return around(player, player.getLocation());
    }

    /** Around a player who may have been elsewhere when it began. */
    public static Spot around(Player player, Location start) {
        return new Spot(player::getLocation, start, start, player, player);
    }

    /** At somebody the player has reached with something. */
    public static Spot at(Entity target, Player player) {
        return new Spot(target::getLocation, target.getLocation(), player.getLocation(), player, target);
    }

    /** At a place that never changes. */
    public static Spot at(Location place, Player player) {
        Location still = place.clone();
        return new Spot(still::clone, still, still, player, player);
    }

    /** Whether it still makes sense. What goes with somebody ends with them. */
    boolean isThere(boolean follows) {
        return owner.isOnline() && !owner.isDead()
                && (!follows || anchor.isValid() && anchor.getWorld().equals(start.getWorld()));
    }
}
