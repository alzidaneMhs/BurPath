package io.github.azenenen.burpath.ability;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.util.Vector;

/** Remembers where players last stood safely, to bring them back out of the void. */
final class SafeGround {

    private static final int REMEMBERED = 6;
    private static final double APART = 3;

    private final Powers powers;
    private final Map<UUID, Deque<Location>> spots = new HashMap<>();

    SafeGround(Powers powers) {
        this.powers = powers;
    }

    /** Called again and again for whoever may need it. */
    void note(Player player) {
        Location here = player.getLocation();
        if (player.isInsideVehicle() || !powers.platform().isSafe(here)) {
            return;
        }
        Deque<Location> known = spots.computeIfAbsent(player.getUniqueId(), id -> new ArrayDeque<>());
        known.removeIf(spot -> !spot.getWorld().equals(here.getWorld())
                || spot.distanceSquared(here) < APART * APART);
        known.addFirst(new Location(here.getWorld(), here.getBlockX() + 0.5, here.getBlockY(),
                here.getBlockZ() + 0.5));
        if (known.size() > REMEMBERED) {
            known.removeLast();
        }
    }

    void forget(Player player) {
        spots.remove(player.getUniqueId());
    }

    /** Brings a player to the last of those places that is still safe, or to where they would respawn. */
    boolean rescue(Player player) {
        List<Location> goals = new ArrayList<>(spots.getOrDefault(player.getUniqueId(), new ArrayDeque<>()));
        goals.add(player.getWorld().getSpawnLocation());
        goals.add(player.getRespawnLocation());
        goals.removeIf(goal -> goal == null || !powers.platform().isSafe(goal));
        // Better a place that may be in the open than the void.
        goals.add(player.getServer().getWorlds().getFirst().getSpawnLocation());
        player.leaveVehicle();
        for (Location goal : goals) {
            Location place = goal.clone();
            place.setYaw(player.getLocation().getYaw());
            if (player.teleport(place, TeleportCause.PLUGIN)) {
                player.setFallDistance(0);
                player.setVelocity(new Vector());
                return true;
            }
        }
        return false;
    }
}
