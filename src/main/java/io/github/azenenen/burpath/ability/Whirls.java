package io.github.azenenen.burpath.ability;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * What a tornado does to whoever a zone has reached: it carries them up and around its middle. Nothing keeps them
 * there but the wind itself, so they fall as soon as it ends, whatever the reason is. It also remembers which players
 * the wind has thrown into the air, because such a fall hurts them less than others.
 */
public final class Whirls {

    /**
     * @param height  how far up it carries them, in blocks
     * @param hardest the most damage that falling out of it does to players. Creatures fall like from anywhere else
     */
    public record Whirl(double height, double hardest) {
    }

    /** Blocks per tick, all of them. */
    private static final double RISING = 1;
    private static final double SPINNING = 0.35;
    private static final double INWARD = 0.4;
    /** How far from the middle they fly, in blocks. */
    private static final double WIDTH = 2.5;
    /** The part of the remaining way for one tick. With more, players with a slow connection would be shaken. */
    private static final double SHARE = 0.15;
    /**
     * They go up and down at the top. This looks like wind, and Minecraft throws players out of the server who hang in
     * the air for four seconds.
     */
    private static final double SWAY = 0.8;
    private static final double SWAY_SPEED = 0.3;
    /** Whoever is so many blocks outside has got away, for example with an ender pearl. */
    private static final double ESCAPED = 3;
    /** Everybody around has to be told about each push, and creatures move just as well with every second one. */
    private static final int CREATURE_INTERVAL = 2;
    /** In ticks. Whoever takes longer to come down does not fall because of the wind any more. */
    private static final int LONGEST_FALL = 10 * 20;
    /** In ticks. With a slow connection, it takes a moment until the server knows that somebody has left the ground. */
    private static final int TAKE_OFF = 15;
    private static final int NEVER = -2;

    /**
     * A player who was thrown into the air and has not landed yet.
     *
     * @param carried when a tornado had them for the last time
     * @param begun   from when on it is over as soon as they stand on the ground
     */
    private record Flight(Player player, World world, double hardest, int carried, int begun) {
    }

    private final Powers powers;
    private final Map<UUID, Flight> flights = new HashMap<>();

    Whirls(Powers powers) {
        this.powers = powers;
    }

    /**
     * Carries them a little further. Has to be called in every tick.
     *
     * @param caught everybody who is in it. Whoever has got away is taken out
     * @param foot   the middle of it, on the ground
     * @param radius how wide it is there
     */
    void carry(Set<LivingEntity> caught, Location foot, double radius, Whirl whirl) {
        caught.removeIf(target -> target.isDead() || !target.isValid() || hasEscaped(target, foot, radius)
                || target instanceof Player player && !Fliers.canFall(player));
        for (LivingEntity target : caught) {
            double strength = Wind.strength(target);
            if (strength == 0 || Powers.isBoss(target) || powers.holds().isHeld(target)) {
                continue;
            }
            // Riders go along with their mount.
            boolean rides = target.getVehicle() instanceof LivingEntity mount && caught.contains(mount);
            if (!rides && !isLoose(target)) {
                continue;
            }
            if (target instanceof Player player) {
                land(player);
                flights.put(player.getUniqueId(), new Flight(player, player.getWorld(), whirl.hardest(),
                        powers.now(), powers.now() + 1));
            } else if ((powers.now() + target.getEntityId()) % CREATURE_INTERVAL != 0) {
                continue;
            }
            if (!rides) {
                target.setVelocity(way(target.getLocation(), foot, whirl.height()).multiply(strength));
            }
        }
    }

    /** The fall after a leap does not hurt, however high it was. */
    void leap(Player player) {
        flights.put(player.getUniqueId(),
                new Flight(player, player.getWorld(), 0, NEVER, powers.now() + TAKE_OFF));
    }

    private static boolean hasEscaped(LivingEntity target, Location foot, double radius) {
        Location place = target.getLocation();
        return !place.getWorld().equals(foot.getWorld())
                || Math.hypot(place.getX() - foot.getX(), place.getZ() - foot.getZ()) > radius + ESCAPED;
    }

    /**
     * Whether the wind can move somebody on their own. Out of boats and minecarts, it only takes players and monsters,
     * because villagers and animals sit there on purpose.
     */
    private static boolean isLoose(LivingEntity target) {
        return target.getVehicle() == null
                || (target instanceof Player || target instanceof Enemy) && target.leaveVehicle();
    }

    /** Around the middle, a bit closer to where they belong, and up. */
    private Vector way(Location place, Location foot, double height) {
        Vector out = place.toVector().subtract(foot.toVector()).setY(0);
        double distance = out.length();
        // Right in the middle, every direction is as good as the others.
        out = distance < 0.01 ? new Vector(1, 0, 0) : out.multiply(1 / distance);
        double inward = Math.clamp((distance - WIDTH) * SHARE, -INWARD, INWARD);
        double goal = height - SWAY + SWAY * Math.sin(powers.now() * SWAY_SPEED);
        double up = Math.clamp((goal - place.getY() + foot.getY()) * SHARE, -INWARD, RISING);
        return new Vector(-out.getZ() * SPINNING - out.getX() * inward, up,
                out.getX() * SPINNING - out.getZ() * inward);
    }

    /** Wings are of no use in there, but whoever falls out of it can open them again at once. */
    private static void land(Player player) {
        if (player.isGliding()) {
            player.setGliding(false);
        }
        if (player.isRiptiding()) {
            player.setRiptiding(false);
        }
        if (player.isFlying()) {
            player.setFlying(false);
        }
    }

    void tick() {
        if (!flights.isEmpty()) {
            flights.values().removeIf(flight -> {
                Player player = flight.player();
                int since = powers.now() - flight.begun();
                return player.isDead() || !player.isOnline() || !player.getWorld().equals(flight.world())
                        || since > LONGEST_FALL || since > 0 && (isOnGround(player) || player.isGliding());
            });
        }
    }

    /** What the client of a player says about it. Whoever lies would only fall harder. */
    private static boolean isOnGround(Entity one) {
        return one.isOnGround();
    }

    /** Whether the wind has a player right now. */
    public boolean isCarried(Entity entity) {
        Flight flight = flights.get(entity.getUniqueId());
        return flight != null && powers.now() <= flight.carried() + 1;
    }

    /** The most damage that a fall may do to somebody. Players in a tornado did not choose to be up there. */
    public double hardestFall(Entity entity) {
        Flight flight = flights.get(entity.getUniqueId());
        return flight == null ? Double.MAX_VALUE : flight.hardest();
    }

    public void forget(Entity entity) {
        flights.remove(entity.getUniqueId());
    }

    void clear() {
        flights.clear();
    }
}
