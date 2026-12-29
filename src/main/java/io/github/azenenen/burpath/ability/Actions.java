package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

/** The actions that abilities.yml can use. */
public final class Actions {

    private static final int MOST_MARKED = 16;

    private Actions() {
    }

    /** Gives the player a potion effect for a while. Minecraft keeps a stronger one that is already there. */
    public record PotionBurst(PotionEffect effect) implements Action {
        @Override
        public boolean run(Context context) {
            context.player().addPotionEffect(effect);
            return true;
        }
    }

    public record Heal(double amount) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            if (player.getHealth() >= EffectKeeper.maxHealth(player)) {
                return false;
            }
            player.heal(amount);
            return true;
        }
    }

    /**
     * Moves the player to a safe place that can be seen from here, away from the attacker if possible. Walls,
     * the world border, unloaded chunks and regions that forbid it are respected.
     */
    public record Blink(double distance) implements Action {

        private static final int ATTEMPTS = 40;
        private static final int VERTICAL = 3;

        @Override
        public boolean run(Context context) {
            Player player = context.player();
            if (player.isInsideVehicle() || !context.regions().canTeleport(player, player.getLocation())) {
                return false;
            }
            Location start = player.getLocation();
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                Location goal = candidate(context, start, attempt);
                // Region plugins know how to deny ender pearls, also those that BurPath does not know.
                if (goal != null && player.teleport(goal, TeleportCause.ENDER_PEARL)) {
                    player.setFallDistance(0);
                    return true;
                }
            }
            return false;
        }

        private Location candidate(Context context, Location start, int attempt) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Vector away = new Vector(random.nextDouble(-1, 1), 0, random.nextDouble(-1, 1));
            // Try to get away from the attacker first, then take any direction.
            if (attempt < ATTEMPTS / 2 && context.cause() != null
                    && context.cause().getWorld().equals(start.getWorld())) {
                Vector flight = start.toVector().subtract(context.cause().getLocation().toVector()).setY(0);
                if (flight.lengthSquared() > 0.01) {
                    away = flight.normalize().add(away.multiply(0.6));
                }
            }
            if (away.lengthSquared() < 0.01) {
                return null;
            }
            double length = distance * (1 - 0.6 * attempt / ATTEMPTS);
            Location around = start.clone().add(away.normalize().multiply(length));
            if (!around.isChunkLoaded() || !around.getWorld().getWorldBorder().isInside(around)) {
                return null;
            }
            for (int step = 0; step <= 2 * VERTICAL; step++) {
                int height = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
                Location goal = new Location(around.getWorld(), around.getBlockX() + 0.5,
                        start.getBlockY() + height, around.getBlockZ() + 0.5, start.getYaw(), start.getPitch());
                if (goal.getY() > goal.getWorld().getMinHeight() && goal.getY() < goal.getWorld().getMaxHeight() - 2
                        && context.platform().isSafe(goal)
                        && context.platform().isClear(context.player().getEyeLocation(), goal.clone().add(0, 1.6, 0))
                        && wayIsAllowed(context, start, goal)) {
                    return goal;
                }
            }
            return null;
        }

        private static boolean wayIsAllowed(Context context, Location start, Location goal) {
            Vector way = goal.toVector().subtract(start.toVector());
            int steps = Math.max(1, (int) Math.ceil(way.length()));
            for (int step = 1; step <= steps; step++) {
                Location point = start.clone().add(way.clone().multiply((double) step / steps));
                if (!context.regions().canTeleport(context.player(), point)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Affects hostile creatures around the player, and never players, animals or pets. */
    public record Aura(double radius, boolean undeadOnly, List<PotionEffect> potions, int ignite, int freeze,
                       double knockback) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            List<LivingEntity> targets = around(player, radius, entity -> entity instanceof Enemy
                    && !entity.isInvulnerable()
                    && (!undeadOnly || Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(entity.getType())));
            for (LivingEntity target : targets) {
                target.addPotionEffects(potions);
                if (ignite > 0) {
                    target.setFireTicks(Math.max(target.getFireTicks(), ignite));
                }
                if (freeze > 0) {
                    target.setFreezeTicks(Math.max(target.getFreezeTicks(), freeze));
                }
                Vector way = target.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
                if (knockback > 0 && way.lengthSquared() > 0.01) {
                    context.platform().push(target, way.normalize(), knockback);
                }
            }
            return !targets.isEmpty();
        }
    }

    /** Makes hostile creatures lose the player and not notice them again for a while. */
    public record Hide(double radius, int ticks) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            context.hide().accept(ticks);
            for (LivingEntity entity : around(player, radius, entity -> entity instanceof Enemy)) {
                if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                    mob.setTarget(null);
                }
            }
            return true;
        }
    }

    public enum SenseTarget {
        HOSTILE, ANIMALS, PLAYERS;

        private boolean matches(Player player, LivingEntity entity) {
            return switch (this) {
                case HOSTILE -> entity instanceof Enemy;
                case ANIMALS -> entity instanceof Animals;
                case PLAYERS -> entity instanceof Player other && player.canSee(other) && !other.isSneaking()
                        && !other.isInvisible() && other.getGameMode() != GameMode.SPECTATOR;
            };
        }
    }

    /** Tells the player what is around. Nobody else sees it. */
    public record Sense(double radius, Set<SenseTarget> targets, boolean marks) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            List<LivingEntity> found = around(player, radius, entity -> targets.stream()
                    .filter(target -> target != SenseTarget.PLAYERS || context.detectPlayers())
                    .anyMatch(target -> target.matches(player, entity)));
            if (found.isEmpty()) {
                return false;
            }
            if (marks && context.particles()) {
                found.stream().limit(MOST_MARKED).forEach(entity -> mark(player, entity));
            }
            player.sendActionBar(describe(context, "ability.sense", found.getFirst(), found.size()));
            return true;
        }

        @Override
        public boolean hasOwnText() {
            return true;
        }
    }

    /** Tells the player who caused this and where they are. */
    public record Warn() implements Action {
        @Override
        public boolean run(Context context) {
            if (!(context.cause() instanceof LivingEntity hunter)
                    || !hunter.getWorld().equals(context.player().getWorld())) {
                return false;
            }
            if (context.particles()) {
                mark(context.player(), hunter);
            }
            context.player().sendActionBar(describe(context, "ability.warn", hunter, 1));
            return true;
        }

        @Override
        public boolean hasOwnText() {
            return true;
        }
    }

    private static void mark(Player player, LivingEntity entity) {
        player.spawnParticle(Particle.END_ROD, entity.getLocation().add(0, entity.getHeight() + 0.4, 0), 4,
                0.15, 0.15, 0.15, 0.01);
    }

    private static Component describe(Action.Context context, String message, LivingEntity entity, int count) {
        Location here = context.player().getLocation();
        long distance = Math.round(here.distance(entity.getLocation()));
        return context.messages().text(message, "count", count, "name", Text.upright(entity.name()),
                "distance", distance, "direction",
                context.messages().text("ability.directions." + direction(here, entity.getLocation())));
    }

    /** From where the player looks, or "above" and "below" if that is what matters. */
    static String direction(Location from, Location to) {
        Vector way = to.toVector().subtract(from.toVector());
        double flat = Math.hypot(way.getX(), way.getZ());
        if (Math.abs(way.getY()) > Math.max(2, flat)) {
            return way.getY() > 0 ? "above" : "below";
        }
        // Yaw 0 looks along the z axis, and grows clockwise.
        double angle = Math.toDegrees(Math.atan2(-way.getX(), way.getZ())) - from.getYaw();
        return switch (Math.floorMod(Math.round(angle / 90), 4)) {
            case 0 -> "front";
            case 1 -> "right";
            case 2 -> "behind";
            default -> "left";
        };
    }

    /** Living entities in a sphere, nearest first. */
    private static List<LivingEntity> around(Player player, double radius,
                                             java.util.function.Predicate<LivingEntity> filter) {
        Location center = player.getLocation();
        List<LivingEntity> found = new ArrayList<>(center.getWorld().getNearbyLivingEntities(center, radius,
                entity -> !entity.equals(player) && !entity.isDead() && !entity.hasMetadata("NPC")
                        && entity.getLocation().distanceSquared(center) <= radius * radius && filter.test(entity)));
        found.sort(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(center)));
        return found;
    }
}
