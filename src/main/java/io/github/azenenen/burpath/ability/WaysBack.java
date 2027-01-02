package io.github.azenenen.burpath.ability;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.util.Vector;

/** Places that players have just teleported away from, and can return to for a moment. */
public final class WaysBack {

    /** @param context how the ability began */
    private record Way(Location goal, int since, int until, Action.Context context) {
    }

    /** Whoever was brought somewhere else in the meantime, for example by a command, is not brought back. */
    private static final double FURTHEST = 64;

    private static final int PAUSE = 10;

    private final Powers powers;
    private final Map<UUID, Way> open = new HashMap<>();

    WaysBack(Powers powers) {
        this.powers = powers;
    }

    void open(Location goal, int ticks, Action.Context context) {
        open.put(context.player().getUniqueId(), new Way(goal, powers.now(), powers.now() + ticks, context));
    }

    /** For how many ticks the player can return to where this ability began, or 0. */
    int ticksLeft(Player player, Ability ability) {
        Way way = open.get(player.getUniqueId());
        if (way == null || !way.context().ability().id().equals(ability.id())) {
            return 0;
        }
        if (powers.now() >= way.until() || !player.getWorld().equals(way.goal().getWorld())
                || player.getLocation().distanceSquared(way.goal()) > FURTHEST * FURTHEST) {
            open.remove(player.getUniqueId());
            return 0;
        }
        return way.until() - powers.now();
    }

    /** Whoever presses the key twice by accident does not return at once. */
    boolean isReady(Player player, Ability ability) {
        return ticksLeft(player, ability) > 0
                && open.get(player.getUniqueId()).since() + PAUSE <= powers.now();
    }

    /**
     * Takes the player back. It works once, and without a view of the place, because they have just been there. The
     * place can have changed since then, so it is looked at again.
     */
    boolean take(Player player) {
        Way way = open.get(player.getUniqueId());
        Location here = player.getLocation();
        if (way == null || player.isInsideVehicle() || powers.holds().isHeld(player)
                || !way.goal().isChunkLoaded() || !here.getWorld().getWorldBorder().isInside(way.goal())
                || !powers.platform().isSafe(way.goal())
                || !powers.regions().canTeleport(player, here)
                || !Actions.Blink.wayIsAllowed(way.context(), here, way.goal())) {
            return false;
        }
        Location goal = way.goal().clone();
        goal.setRotation(here.getYaw(), here.getPitch());
        if (!player.teleport(goal, TeleportCause.ENDER_PEARL)) {
            return false;
        }
        open.remove(player.getUniqueId());
        player.setFallDistance(0);
        player.setVelocity(new Vector());
        return true;
    }

    public void forget(Entity entity) {
        open.remove(entity.getUniqueId());
    }

    void clear() {
        open.clear();
    }
}
