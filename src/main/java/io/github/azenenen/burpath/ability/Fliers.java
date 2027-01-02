package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.util.Durations;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/**
 * Players who were brought down from the air and cannot fly for a while. Nobody hangs in the air because of it: they
 * sink until they reach the ground or the time is over, whatever comes first, and the fall does not hurt them.
 */
public final class Fliers {

    /** With so many empty blocks below their feet, somebody is higher than a jump. */
    private static final int ALOFT = 2;
    /** Blocks per tick. Faster than slow falling, but slow enough to see what happens. */
    private static final double SINKING = 0.9;
    /** Nobody is pulled into the void. There is enough time left to open the wings again. */
    private static final double SINKING_OVER_VOID = 0.1;

    private static final class Fall {
        private final Player player;
        private final World world;
        private int until;
        private boolean sinking;
        private double speed;

        private Fall(Player player) {
            this.player = player;
            this.world = player.getWorld();
        }
    }

    private final Powers powers;
    private final Map<UUID, Fall> down = new HashMap<>();

    Fliers(Powers powers) {
        this.powers = powers;
    }

    /** Whether somebody flies, glides, or is at least higher than they can jump. */
    static boolean isAloft(LivingEntity one) {
        if (one instanceof Player player && (player.isGliding() || player.isRiptiding() || player.isFlying())) {
            return true;
        }
        return isAbove(one, ALOFT);
    }

    /** Whether there is nothing but air for so many blocks below somebody. */
    static boolean isAbove(LivingEntity one, int blocks) {
        if (isOnGround(one)) {
            return false;
        }
        Block block = one.getLocation().getBlock();
        // Their own block counts as well, because nobody flies who is on a ladder or in the water.
        for (int i = 0; i <= blocks; i++) {
            if (!block.isEmpty()) {
                return false;
            }
            block = block.getRelative(BlockFace.DOWN);
        }
        return true;
    }

    /** What the client of a player says about it is good enough here. Nobody gains anything from a lie. */
    private static boolean isOnGround(Entity one) {
        return one.isOnGround();
    }

    /**
     * Ends the flight of somebody. Players cannot fly again for a while, creatures only lose some height.
     *
     * @param wanted how long, in ticks. Whoever is held for less time than others is free sooner here as well
     */
    void bringDown(LivingEntity target, int wanted) {
        boolean aloft = isAloft(target);
        if (!(target instanceof Player player)) {
            if (aloft && !Powers.isBoss(target)) {
                target.setVelocity(new Vector(0, -SINKING, 0));
            }
            return;
        }
        int ticks = (int) (wanted * powers.holdLeft(player, Look.NONE));
        if (ticks <= 0) {
            return;
        }
        Fall fall = down.get(player.getUniqueId());
        if (fall == null || !fall.world.equals(player.getWorld())) {
            fall = new Fall(player);
            down.put(player.getUniqueId(), fall);
        }
        fall.until = Math.max(fall.until, powers.now() + ticks);
        if (!aloft) {
            return;
        }
        player.leaveVehicle();
        // The boost of a firework rocket ends together with the gliding.
        if (player.isGliding()) {
            player.setGliding(false);
        }
        if (player.isRiptiding()) {
            player.setRiptiding(false);
        }
        if (player.isFlying()) {
            player.setFlying(false);
        }
        fall.sinking = true;
        fall.speed = hasGround(player.getLocation()) ? SINKING : SINKING_OVER_VOID;
        sink(fall);
        tell(fall);
    }

    private static boolean hasGround(Location place) {
        World world = place.getWorld();
        for (int y = place.getBlockY(); y >= world.getMinHeight(); y--) {
            if (!world.getType(place.getBlockX(), y, place.getBlockZ()).isAir()) {
                return true;
            }
        }
        return false;
    }

    private static void sink(Fall fall) {
        fall.player.setVelocity(new Vector(0, -fall.speed, 0));
        fall.player.setFallDistance(0);
    }

    private void tell(Fall fall) {
        Messages messages = powers.configuration().messages();
        fall.player.sendActionBar(messages.text("ability.grounded", "time",
                Durations.write(messages, fall.until - powers.now())));
    }

    void tick() {
        if (down.isEmpty()) {
            return;
        }
        for (Fall fall : List.copyOf(down.values())) {
            Player player = fall.player;
            if (powers.now() >= fall.until || player.isDead() || !player.isOnline()
                    || !player.getWorld().equals(fall.world) || !canFall(player)) {
                down.remove(player.getUniqueId());
            } else if (fall.sinking) {
                fall.sinking = !isOnGround(player) && player.getLocation().getBlock().isEmpty();
                if (fall.sinking) {
                    sink(fall);
                }
            }
        }
    }

    /** Somebody who changes to another game mode on the way down is no longer part of the fight. */
    private static boolean canFall(Player player) {
        return player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
    }

    public boolean isDown(Entity entity) {
        return down.containsKey(entity.getUniqueId());
    }

    /** Whether somebody who was brought down has not reached the ground yet. */
    public boolean isSinking(Entity entity) {
        Fall fall = down.get(entity.getUniqueId());
        return fall != null && fall.sinking;
    }

    /** Whether somebody must not begin to fly. If so, they are told for how long. */
    public boolean refuses(Entity entity) {
        Fall fall = down.get(entity.getUniqueId());
        if (fall == null) {
            return false;
        }
        tell(fall);
        return true;
    }

    public void forget(Entity entity) {
        down.remove(entity.getUniqueId());
    }

    void clear() {
        down.clear();
    }
}
