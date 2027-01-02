package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.visual.Spot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.ShulkerBullet;
import org.bukkit.util.Vector;

/** The zones that are open right now. */
public final class Zones {

    private static final int DRAW_INTERVAL = 5;
    private static final int WELCOME_INTERVAL = 20;
    /** So many blocks below the player, a tornado still finds the ground. */
    private static final int DEEPEST = 8;

    private static final class Open {
        private final Zone shape;
        private final Player owner;
        private final Action.Context context;
        private final int until;
        private int nextRun;
        private Location center;
        /** Projectiles that hang in the air, and whether they would fall. */
        private final Map<Projectile, Boolean> caught = new HashMap<>();
        private Mirage ground;
        private Block groundCenter;

        private Open(Zone shape, Action.Context context, int now) {
            this.shape = shape;
            this.owner = context.player();
            this.until = now + shape.duration();
            // With "only-if-needed", the first time was the reason to open it.
            this.nextRun = shape.onlyIfNeeded() ? now + shape.interval() : now;
            this.center = owner.getLocation();
            // Everybody can be reached again each time.
            this.context = new Action.Context(context.powers(), context.ability(), owner, context.cause(),
                    () -> center, context.start(), new HashSet<>(), context.situation(), context.hide());
        }

        private boolean contains(Entity entity) {
            Location place = entity.getLocation();
            return place.getWorld().equals(center.getWorld())
                    && place.distanceSquared(center) <= shape.radius() * shape.radius();
        }
    }

    private final Powers powers;
    private final List<Open> open = new ArrayList<>();

    Zones(Powers powers) {
        this.powers = powers;
    }

    void open(Zone shape, Action.Context context) {
        Open zone = new Open(shape, context, powers.now());
        open.add(zone);
        if (shape.whirl() != null) {
            zone.center = foot(zone.center);
            powers.stage().play(powers.stage().look(context.ability().id()).charge(),
                    Spot.at(zone.center, zone.owner));
        }
        // Not only with the next tick, so that whoever presses the key sees it at once.
        update(zone);
    }

    /** A tornado stands on the ground, also if the player was in the air. */
    private Location foot(Location place) {
        Block block = place.getBlock();
        for (int i = 0; i < DEEPEST; i++) {
            Block below = block.getRelative(BlockFace.DOWN);
            if (below.isLiquid() || !powers.platform().isPassable(below)) {
                Location foot = place.clone();
                foot.setY(Math.min(place.getY(), block.getY()));
                return foot;
            }
            block = below;
        }
        return place;
    }

    void tick() {
        if (open.isEmpty()) {
            return;
        }
        for (Open zone : List.copyOf(open)) {
            Player owner = zone.owner;
            if (powers.now() >= zone.until || !owner.isOnline() || owner.isDead()
                    || !owner.getWorld().equals(zone.center.getWorld())) {
                close(zone);
            } else {
                update(zone);
            }
        }
    }

    private void update(Open zone) {
        Zone shape = zone.shape;
        if (shape.follows()) {
            zone.center = zone.owner.getLocation();
        }
        if (shape.ground() != null && !zone.center.getBlock().equals(zone.groundCenter)) {
            zone.groundCenter = zone.center.getBlock();
            zone.ground = zone.ground == null ? new Mirage(zone.center) : zone.ground;
            zone.ground.show(zone.center, shape.ground().around(zone.center, shape.radius(), powers.platform()));
        } else if (zone.ground != null && powers.now() % WELCOME_INTERVAL == 0) {
            zone.ground.welcome();
        }
        if (powers.now() >= zone.nextRun) {
            zone.nextRun = powers.now() + shape.interval();
            Action.runAll(shape.actions(), zone.context);
        }
        if (shape.whirl() != null) {
            powers.whirls().carry(zone.context.reached(), zone.center, shape.radius(), shape.whirl());
        }
        if (shape.stopsProjectiles()) {
            stopProjectiles(zone);
        }
        if ((zone.until - powers.now()) % DRAW_INTERVAL == 0) {
            powers.stage().zone(zone.center, shape.radius(), shape.edge(), shape.mist(), zone.owner);
        }
    }

    private static void stopProjectiles(Open zone) {
        double radius = zone.shape.radius();
        for (Projectile projectile : zone.center.getWorld().getNearbyEntitiesByType(Projectile.class, zone.center,
                radius, projectile -> isAgainst(zone, projectile))) {
            zone.caught.computeIfAbsent(projectile, Projectile::hasGravity);
        }
        zone.caught.entrySet().removeIf(entry -> {
            boolean gone = !entry.getKey().isValid();
            if (gone) {
                // It may only have left with its chunk, and would never fall again when it comes back.
                entry.getKey().setGravity(entry.getValue());
            }
            return gone;
        });
        for (Projectile projectile : zone.caught.keySet()) {
            projectile.setGravity(false);
            if (projectile instanceof Fireball fireball) {
                fireball.setAcceleration(new Vector());
            }
            projectile.setVelocity(new Vector());
        }
    }

    private static boolean isAgainst(Open zone, Projectile projectile) {
        return !zone.owner.equals(projectile.getShooter()) && zone.contains(projectile);
    }

    private void close(Open zone) {
        open.remove(zone);
        if (zone.ground != null) {
            zone.ground.remove();
        }
        zone.caught.forEach((projectile, falls) -> {
            projectile.setGravity(falls);
            if (projectile instanceof Fireball || projectile instanceof ShulkerBullet) {
                // They never fall down.
                projectile.remove();
            }
        });
    }

    void closeAll() {
        List.copyOf(open).forEach(this::close);
    }

    /** Whether a projectile must not touch a player, because one of their zones stops it. */
    public boolean stops(Projectile projectile, Player target) {
        return open.stream().anyMatch(zone -> zone.shape.stopsProjectiles() && zone.owner.equals(target)
                && !target.equals(projectile.getShooter()) && zone.contains(target));
    }

    /** What the zones of a player leave of damage while they are inside, from 0 to 1. */
    double damageLeft(Player player, DamageSource source) {
        double left = 1;
        for (Open zone : open) {
            if (zone.owner.equals(player) && zone.contains(player)) {
                left *= 1 - zone.shape.reduction(source, player);
            }
        }
        return left;
    }

    /** The damage that whoever hits a player gets back. */
    double strikesBack(Player player) {
        return open.stream().filter(zone -> zone.owner.equals(player) && zone.contains(player))
                .mapToDouble(zone -> zone.shape.strikesBack()).max().orElse(0);
    }

    public boolean isInside(Player owner) {
        return open.stream().anyMatch(zone -> zone.owner.equals(owner) && zone.contains(owner));
    }
}
