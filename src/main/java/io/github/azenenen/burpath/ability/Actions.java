package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.Spot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** The actions that abilities.yml can use. */
public final class Actions {

    private static final int MOST_MARKED = 24;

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
     * Throws the player in the direction they look, but never into the ground.
     *
     * @param flat whether it goes straight ahead, however high the player looks
     * @param up   whether it goes straight up instead
     * @param soft whether the fall after it does not hurt
     */
    public record Leap(double strength, boolean flat, boolean up, boolean soft) implements Action {

        private static final double LEAST_LIFT = 0.35;

        @Override
        public boolean run(Context context) {
            Player player = context.player();
            if (player.isInsideVehicle()) {
                return false;
            }
            Location view = player.getLocation();
            if (flat) {
                view.setPitch(0);
            }
            Vector way = up ? new Vector(0, strength, 0) : view.getDirection().multiply(strength);
            player.setVelocity(way.setY(Math.max(LEAST_LIFT, way.getY())));
            player.setFallDistance(0);
            if (soft) {
                context.powers().whirls().leap(player);
            }
            return true;
        }
    }

    /** Frees the player from ice, thorns, rock and water. */
    public record BreakFree() implements Action {
        @Override
        public boolean run(Context context) {
            return context.powers().holds().breakFree(context.player());
        }

        @Override
        public boolean breaksFree() {
            return true;
        }
    }

    /**
     * Calls wolves that go for whoever has set off the ability.
     *
     * @param ticks    how long they stay
     * @param damage   of a bite. Armor makes it less
     * @param toPlayer the same, for players
     */
    public record Pack(int count, int ticks, double damage, double toPlayer, double health) implements Action {
        @Override
        public boolean run(Context context) {
            return context.powers().packs().call(this, context.player(), context.cause());
        }
    }

    public record Extinguish() implements Action {
        @Override
        public boolean run(Context context) {
            boolean burning = context.player().getFireTicks() > 0;
            if (burning) {
                context.player().setFireTicks(0);
            }
            return burning;
        }
    }

    /**
     * Moves the player to a safe place that can be seen from here, away from the attacker if possible. Walls,
     * the world border, unloaded chunks and regions that forbid it are respected.
     *
     * @param ahead  whether it goes where the player looks instead
     * @param hidden whether it turns around a corner, if there is one, to where the attacker cannot see the player.
     *               Creatures lose the player either way
     */
    public record Blink(double distance, boolean ahead, boolean hidden) implements Action {

        private static final int ATTEMPTS = 40;
        private static final int CORNERS = 24;
        private static final int VERTICAL = 3;
        private static final double EYES = 1.6;
        private static final Hide LOST = new Hide(40, 3 * 20);

        @Override
        public boolean run(Context context) {
            Player player = context.player();
            if (player.isInsideVehicle() || !context.regions().canTeleport(player, player.getLocation())) {
                return false;
            }
            Location start = player.getLocation();
            boolean hunted = hidden && context.cause() instanceof LivingEntity hunter && hunter.isValid()
                    && hunter.getWorld().equals(start.getWorld());
            for (int attempt = hunted ? -CORNERS : 0; attempt < ATTEMPTS; attempt++) {
                Location goal = attempt < 0 ? corner(context, start, (LivingEntity) context.cause())
                        : candidate(context, start, attempt);
                // Region plugins know how to deny ender pearls, also those that BurPath does not know.
                if (goal != null && player.teleport(goal, TeleportCause.ENDER_PEARL)) {
                    player.setFallDistance(0);
                    if (hidden) {
                        LOST.run(context);
                    }
                    return true;
                }
            }
            return false;
        }

        /**
         * A place that the hunter cannot see. It takes two steps to get there, each of them in sight of the one
         * before, so this does not lead through walls either.
         */
        private Location corner(Context context, Location start, LivingEntity hunter) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Vector first = new Vector(0, 0, distance * random.nextDouble(0.3, 0.7))
                    .rotateAroundY(random.nextDouble(2 * Math.PI));
            Location turn = near(context, start, start.clone().add(first));
            if (turn == null) {
                return null;
            }
            double angle = random.nextDouble(Math.toRadians(30), Math.toRadians(120));
            Vector second = first.clone().normalize().multiply(distance * random.nextDouble(0.4, 0.8))
                    .rotateAroundY(random.nextBoolean() ? angle : -angle);
            Location goal = near(context, turn, turn.clone().add(second), turn.clone().add(0, EYES, 0));
            return goal == null || goal.distanceSquared(hunter.getLocation()) < distance * distance / 4
                    || context.platform().isClear(hunter.getEyeLocation(), goal.clone().add(0, EYES, 0)) ? null : goal;
        }

        private Location candidate(Context context, Location start, int attempt) {
            if (ahead) {
                // As far as possible first, then closer and closer.
                Vector way = start.getDirection().multiply(distance * (1 - (double) attempt / ATTEMPTS));
                return way.length() < 2 ? null : near(context, start, start.clone().add(way));
            }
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
            return near(context, start, start.clone().add(away.normalize().multiply(length)));
        }

        /** A safe place at, above or below a point that the player can see, or {@code null}. */
        private static Location near(Context context, Location start, Location around) {
            return near(context, start, around, context.player().getEyeLocation());
        }

        /** @param eyes where it has to be visible from */
        private static Location near(Context context, Location start, Location around, Location eyes) {
            if (!around.isChunkLoaded() || !around.getWorld().getWorldBorder().isInside(around)) {
                return null;
            }
            for (int step = 0; step <= 2 * VERTICAL; step++) {
                int height = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
                Location goal = new Location(around.getWorld(), around.getBlockX() + 0.5,
                        around.getBlockY() + height, around.getBlockZ() + 0.5, start.getYaw(), start.getPitch());
                if (goal.getY() > goal.getWorld().getMinHeight() && goal.getY() < goal.getWorld().getMaxHeight() - 2
                        && context.platform().isSafe(goal)
                        && context.platform().isClear(eyes, goal.clone().add(0, EYES, 0))
                        && wayIsAllowed(context, start, goal)) {
                    return goal;
                }
            }
            return null;
        }

        /** Where a player can return to who stood, swam or jumped here a moment ago, or {@code null}. */
        static Location below(Context context, Location place) {
            for (int height = 0; height <= VERTICAL; height++) {
                Location goal = place.clone().subtract(0, height, 0);
                goal.setY(height == 0 ? place.getY() : goal.getBlockY());
                if (goal.getY() > goal.getWorld().getMinHeight() && context.platform().isSafe(goal)) {
                    return goal;
                }
            }
            return null;
        }

        static boolean wayIsAllowed(Context context, Location start, Location goal) {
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

    /**
     * Lets the player return to where the ability began, with the same key. Only after a teleport that has worked.
     *
     * @param ticks how long they can
     */
    public record WayBack(int ticks) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            Location start = context.start();
            if (!player.getWorld().equals(start.getWorld()) || player.getLocation().distanceSquared(start) < 1) {
                return false;
            }
            Location goal = Blink.below(context, start);
            if (goal == null) {
                return false;
            }
            Powers powers = context.powers();
            powers.waysBack().open(goal, ticks, context);
            // Whoever follows can see it as well, and wait there.
            powers.stage().play(powers.stage().look(context.ability().id()).charge(), Spot.at(goal, player));
            return true;
        }
    }

    /**
     * Moves the player behind whoever has set off the ability, with a view of their back. Like {@link Blink}, it
     * only goes to safe places that can be seen from here.
     *
     * @param distance how far behind them
     * @param reach    how far away they can be
     */
    public record StepBehind(double distance, double reach) implements Action {

        /** How far to the side it goes if there is no room right behind them, in degrees. */
        private static final int[] SIDES = {0, 30, -30, 60, -60, 90, -90};
        private static final double PLAYER_WIDTH = 0.6;

        @Override
        public boolean run(Context context) {
            Player player = context.player();
            Location start = player.getLocation();
            if (!(context.cause() instanceof LivingEntity target) || target.isDead() || !target.isValid()
                    || !target.getWorld().equals(start.getWorld())
                    || target.getLocation().distanceSquared(start) > reach * reach
                    || player.isInsideVehicle() || player.isGliding() || context.powers().holds().isHeld(player)
                    || !context.regions().canTeleport(player, start)) {
                return false;
            }
            Location view = target.getLocation();
            view.setPitch(0);
            // Large creatures need more room.
            Vector back = view.getDirection()
                    .multiply(-distance - Math.max(0, (target.getWidth() - PLAYER_WIDTH) / 2));
            for (int side : SIDES) {
                Location goal = Blink.near(context, start,
                        view.clone().add(back.clone().rotateAroundY(Math.toRadians(side))));
                if (goal != null && player.teleport(
                        goal.setDirection(target.getLocation().toVector().subtract(goal.toVector()).setY(0)),
                        TeleportCause.ENDER_PEARL)) {
                    player.setFallDistance(0);
                    // The blow has thrown the player, but they are somewhere else now.
                    player.setVelocity(new Vector());
                    if (context.powers().isEnemy(player, target, Creatures.ALL, Powers.Rivals.ALL)) {
                        // What comes next can be for them, and does not happen without the step.
                        context.reached().add(target);
                    }
                    return true;
                }
            }
            return false;
        }
    }

    /** Runs another action, but only in the right situation. */
    public record When(List<Condition> conditions, Action action) implements Action {
        @Override
        public boolean run(Context context) {
            return context.allows(conditions) && action.run(context);
        }

        @Override
        public boolean hasOwnText() {
            return action.hasOwnText();
        }

        @Override
        public boolean breaksFree() {
            return action.breaksFree();
        }

        @Override
        public boolean needsFight() {
            return action.needsFight();
        }

        @Override
        public double reach() {
            return action.reach();
        }
    }

    /** Goes on after a moment, if the player still fulfils the conditions then. */
    public record Later(int delay, List<Condition> conditions, List<Action> actions) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            context.powers().later(delay, () -> {
                if (player.isOnline() && !player.isDead() && player.getWorld().equals(context.start().getWorld())
                        && context.allows(conditions)) {
                    Action.runAll(actions, context);
                }
            });
            // Whether it was worth it depends on what happened before.
            return false;
        }
    }

    /**
     * Gives potion effects to friends who are badly hurt, and to the player as well if they are hurt at all.
     *
     * @param belowHealth share of the health below which somebody is badly hurt
     */
    public record Mend(double radius, double belowHealth, List<PotionEffect> potions) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            List<LivingEntity> hurt = Powers.around(player, context.place().get(), radius,
                    entity -> context.powers().isFriend(player, entity)
                            && Condition.healthShare(entity) < belowHealth);
            hurt.forEach(this::give);
            double own = Condition.healthShare(player);
            if (own < 1) {
                give(player);
            }
            return !hurt.isEmpty() || own < belowHealth;
        }

        private void give(LivingEntity target) {
            for (PotionEffect potion : potions) {
                // Starting it again and again would make it heal faster.
                if (!target.hasPotionEffect(potion.getType())) {
                    target.addPotionEffect(potion);
                }
            }
        }
    }

    /** Lets creatures go for the player instead of others. Those that never fight just look at them. */
    public record Taunt(double radius) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            Powers powers = context.powers();
            List<LivingEntity> found = Powers.around(player, player.getLocation(), radius,
                    entity -> powers.isEnemy(player, entity, Creatures.ALL, Powers.Rivals.NONE)
                            && !powers.isCalm(entity, Creatures.ALL));
            found.forEach(entity -> ((Mob) entity).setTarget(player));
            return !found.isEmpty();
        }
    }

    /** Leaves the player with this much health. Only for a blow that would have killed them. */
    public record Endure(double health) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            player.setHealth(Math.min(health, EffectKeeper.maxHealth(player)));
            // The blow does not land, so Minecraft would not give the short rest that follows every other one. A
            // second attacker in the same moment would then kill the player after all.
            player.setNoDamageTicks(player.getMaximumNoDamageTicks());
            player.setLastDamage(Math.max(player.getLastDamage(), EffectKeeper.maxHealth(player)));
            return true;
        }
    }

    /** Brings the player back to where they last stood safely. */
    public record Rescue() implements Action {
        @Override
        public boolean run(Context context) {
            return context.powers().ground().rescue(context.player());
        }
    }

    /**
     * Shows certain blocks through walls. Nobody else sees it.
     *
     * @param ticks how long they can be seen
     */
    public record Ores(double radius, Set<Material> blocks, int ticks) implements Action {

        private static final int MOST_SHOWN = 32;

        @Override
        public boolean run(Context context) {
            Player player = context.player();
            Location center = player.getLocation();
            World world = center.getWorld();
            int reach = (int) radius;
            List<Block> found = new ArrayList<>();
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    // Only what is within the ball, because this is by far the longest search of all abilities.
                    double left = radius * radius - x * x - z * z;
                    if (left < 0) {
                        continue;
                    }
                    int high = (int) Math.sqrt(left);
                    int top = Math.min(world.getMaxHeight() - 1, center.getBlockY() + high);
                    for (int y = Math.max(world.getMinHeight(), center.getBlockY() - high); y <= top; y++) {
                        if (blocks.contains(world.getType(center.getBlockX() + x, y, center.getBlockZ() + z))) {
                            found.add(world.getBlockAt(center.getBlockX() + x, y, center.getBlockZ() + z));
                        }
                    }
                }
            }
            found.sort(Comparator.comparingDouble(block -> block.getLocation().distanceSquared(center)));
            for (Block block : found.subList(0, Math.min(MOST_SHOWN, found.size()))) {
                context.powers().outlines().show(player, block, color(block.getType()), ticks);
            }
            // Looking costs time, so it also waits after finding nothing.
            return true;
        }

        private static Color color(Material ore) {
            String name = ore.name();
            for (OreColor color : OreColor.values()) {
                if (name.contains(color.name())) {
                    return color.color;
                }
            }
            return Color.WHITE;
        }
    }

    /** By a part of the name of the block. */
    private enum OreColor {
        DIAMOND(0x4AEDD9), EMERALD(0x17DD62), GOLD(0xFDD835), IRON(0xD8AF93), COPPER(0xE77C56), REDSTONE(0xFF2A1A),
        LAPIS(0x3466E8), COAL(0x5A5A5A), DEBRIS(0xB0705A);

        private final Color color;

        OreColor(int color) {
            this.color = Color.fromRGB(color);
        }
    }

    /** Makes everything that hunts the player lose them and not notice them again for a while. */
    public record Hide(double radius, int ticks) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            context.hide().accept(ticks);
            Powers.around(player, player.getLocation(), radius,
                    entity -> entity instanceof Mob mob && player.equals(mob.getTarget()))
                    .forEach(hunter -> ((Mob) hunter).setTarget(null));
            return true;
        }
    }

    public enum SenseTarget {
        /** All of them, as far as config.yml allows it. */
        CREATURES,
        HOSTILE,
        ANIMALS,
        PLAYERS;

        private boolean matches(Action.Context context, LivingEntity entity) {
            Player player = context.player();
            return switch (this) {
                case CREATURES -> entity instanceof Mob mob && switch (context.powers().allowed(Creatures.ALL)) {
                    case NONE -> false;
                    case HOSTILE -> Powers.isHostile(player, mob);
                    case ALL -> true;
                };
                case HOSTILE -> entity instanceof Enemy;
                case ANIMALS -> entity instanceof Animals;
                case PLAYERS -> context.settings().detectPlayers() && entity instanceof Player other
                        && player.canSee(other) && !other.isSneaking() && !other.isInvisible()
                        && other.getGameMode() != GameMode.SPECTATOR;
            };
        }
    }

    /**
     * Tells the player what is around.
     *
     * @param marks whether particles mark it, which nobody else sees
     * @param glow  how long it glows through walls, in ticks. Everybody sees that
     */
    public record Sense(double radius, Set<SenseTarget> targets, boolean marks, int glow) implements Action {
        @Override
        public boolean run(Context context) {
            Player player = context.player();
            // The player's own dog would always be the closest one.
            List<LivingEntity> found = Powers.around(player, player.getLocation(), radius,
                    entity -> !context.powers().isCompanion(player, entity)
                            && targets.stream().anyMatch(target -> target.matches(context, entity)));
            if (found.isEmpty()) {
                return false;
            }
            for (LivingEntity entity : found.subList(0, Math.min(MOST_MARKED, found.size()))) {
                if (marks && context.settings().particles()) {
                    mark(player, entity);
                }
                if (glow > 0) {
                    entity.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, glow, 0, true, false, false));
                }
            }
            player.sendActionBar(describe(context, "ability.sense", found.getFirst(), found.size(),
                    found.stream().filter(entity -> entity instanceof Enemy).count()));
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
            if (context.settings().particles()) {
                mark(context.player(), hunter);
            }
            context.player().sendActionBar(describe(context, "ability.warn", hunter, 1, 1));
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

    private static Component describe(Action.Context context, String message, LivingEntity entity, int count,
                                      long hostile) {
        Location here = context.player().getLocation();
        long distance = Math.round(here.distance(entity.getLocation()));
        return context.messages().text(message, "count", count, "hostile", hostile, "name", Text.upright(entity.name()),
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
}
