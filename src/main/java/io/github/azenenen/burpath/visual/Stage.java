package io.github.azenenen.burpath.visual;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.util.Platform;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Level;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/**
 * Shows everything that BurPath lets players see and hear. Nothing here changes the world, and whoever is too far away
 * is not told about it.
 */
public final class Stage {

    /** Minecraft itself does not show particles further away than 32 blocks. The rest is for large ones. */
    private static final double SEEN_FROM = 48;
    /** More blocks than this at the same time would be felt by slow computers. */
    private static final int MOST_PIECES = 600;
    /** From more shapes than this on, each of them gets fewer particles, so that a large fight stays playable. */
    private static final int MANY_SHAPES = 50;
    /** From twice as many blocks on, they are moved only half as often, and so on. */
    private static final int MANY_PIECES = 200;
    /** Whoever sees something also sees what is this close to it. */
    private static final double SAME_PLACE = 3;
    private static final double WAVE_STEP = 1.5;
    private static final double WAVE_HEIGHT = 0.4;
    private static final double RIM_GAP = 1.6;
    private static final int MIST = 8;
    private static final int GROUND_UP = 2;
    private static final int GROUND_DOWN = 4;

    private static final Shape BOLT = new Strokes.Arc(Brush.dust(Color.fromRGB(0xF2F7FF)), true, 0.7, 7);

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final Platform platform;
    private final List<Act> acts = new ArrayList<>();
    private final Set<Group> groups = new HashSet<>();
    /** Who sees what belongs to a player. Many shapes in the same tick ask for the same. */
    private final Map<UUID, Crowd> crowds = new HashMap<>();
    private boolean closed;

    private record Crowd(int tick, Location center, List<Player> players) {
        private boolean fits(int now, Location place) {
            return tick == now && center.getWorld().equals(place.getWorld())
                    && center.distanceSquared(place) <= SAME_PLACE * SAME_PLACE;
        }
    }

    /** A cue that waits for its moment or is being shown. */
    private final class Act {
        private final Cue cue;
        private final Spot spot;
        private final int from;
        private int drawn = -1;
        private Scene scene;

        private Act(Cue cue, Spot spot) {
            this.cue = cue;
            this.spot = spot;
            this.from = now() + cue.delay();
        }

        /** Returns whether it goes on. */
        private boolean go() {
            int age = now() - from;
            if (age <= drawn) {
                return true;
            }
            try {
                if (!spot.isThere(cue.follows())) {
                    return false;
                }
                if (age < 0) {
                    return true;
                }
                if (scene == null) {
                    scene = cue.shape().open(Stage.this, place(), spot);
                }
                drawn = age;
                return scene != null && scene.draw(age);
            } catch (RuntimeException exception) {
                // It is only decoration, and must never stop an ability.
                plugin.getLogger().log(Level.SEVERE, "Could not show " + cue, exception);
                return false;
            }
        }

        private Supplier<Location> place() {
            if (cue.follows()) {
                return spot.place();
            }
            Location still = cue.atStart() ? spot.start() : spot.place().get();
            return still::clone;
        }

        private void end() {
            if (scene != null) {
                scene.end();
            }
        }
    }

    public Stage(JavaPlugin plugin, Supplier<Configuration> configuration, Platform platform) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.platform = platform;
    }

    private int now() {
        return plugin.getServer().getCurrentTick();
    }

    private Settings settings() {
        return configuration.get().settings();
    }

    /** Whether anything can be seen. Administrators can turn it off. */
    public boolean isOn() {
        return !closed && settings().particles();
    }

    /** What an ability looks like. */
    public Appearance look(String ability) {
        return configuration.get().looks().getOrDefault(ability, Appearance.NONE);
    }

    public void play(List<Cue> cues, Spot spot) {
        for (Cue cue : cues) {
            if (!closed && (cue.shape().isSound() ? settings().sounds() : isOn())) {
                Act act = new Act(cue, spot);
                // Not only with the next tick, so that whoever presses the key sees it at once.
                if (act.go()) {
                    acts.add(act);
                } else {
                    act.end();
                }
            }
        }
    }

    /** Every tick. */
    public void tick() {
        crowds.clear();
        if (!acts.isEmpty()) {
            acts.removeIf(act -> {
                boolean over = !act.go();
                if (over) {
                    act.end();
                }
                return over;
            });
        }
    }

    /** Leaves nothing behind when the plugin stops. */
    public void close() {
        closed = true;
        acts.forEach(Act::end);
        acts.clear();
        List.copyOf(groups).forEach(Group::remove);
    }

    /** For tests: whether nothing is shown any more. */
    public boolean isEmpty() {
        return acts.isEmpty() && groups.isEmpty();
    }

    /** For drawing around a place, for everybody who can see the owner. */
    public Canvas canvas(Location center, Player owner) {
        Crowd crowd = crowds.get(owner.getUniqueId());
        if (crowd == null || !crowd.fits(now(), center)) {
            crowd = new Crowd(now(), center.clone(), watchers(center, owner));
            crowds.put(owner.getUniqueId(), crowd);
        }
        return new Canvas(platform, center.getWorld(), crowd.players(),
                settings().particleAmount() * Math.min(1, (double) MANY_SHAPES / Math.max(1, acts.size())));
    }

    private static List<Player> watchers(Location center, Player owner) {
        List<Player> watchers = new ArrayList<>();
        for (Player player : center.getWorld().getPlayers()) {
            // Plugins that let administrators vanish hide them from the others in this way.
            if (player.getLocation().distanceSquared(center) <= SEEN_FROM * SEEN_FROM && player.canSee(owner)) {
                watchers.add(player);
            }
        }
        return List.copyOf(watchers);
    }

    private int pieces() {
        return groups.stream().mapToInt(Group::planned).sum();
    }

    /**
     * How many times less often than usual blocks are moved right now. Everybody around has to be told about each of
     * them. It stays smooth, because the game of every player fills the gaps.
     */
    int pace() {
        return Math.max(1, pieces() / MANY_PIECES);
    }

    /**
     * For blocks that are drawn around a place.
     *
     * @param size how many there will be
     * @return {@code null} if there are too many already
     */
    public Group group(Location place, Player owner, int size) {
        if (!isOn() || pieces() + size > MOST_PIECES) {
            return null;
        }
        return keep(new Group(platform, place, canvas(place, owner).crowd(), size, groups::remove));
    }

    private Group keep(Group group) {
        groups.add(group);
        return group;
    }

    /** For blocks that show what an ability does to somebody. Everybody has to see them, whatever the settings are. */
    public Group prop(Location place) {
        return keep(new Group(platform, place, null, 0, groups::remove));
    }

    /** How much higher or lower the ground is at some distance from a place, or 0 if there is none nearby. */
    double ground(Location center, double x, double z) {
        Block block = center.clone().add(x, GROUND_UP, z).getBlock();
        for (int step = 0; step <= GROUND_UP + GROUND_DOWN; step++) {
            Block below = block.getRelative(BlockFace.DOWN);
            if (platform.isPassable(block) && !platform.isPassable(below)) {
                return block.getY() - center.getY();
            }
            block = below;
        }
        return 0;
    }

    /** A ring that grows until it reaches the radius. */
    public void wave(Location center, double radius, Brush brush, Player owner) {
        int steps = Math.clamp((int) Math.ceil(radius / WAVE_STEP), 3, 12);
        play(List.of(Cue.now(new Strokes.Ring(brush, radius / steps, radius, WAVE_HEIGHT, 0, steps))),
                Spot.at(center, owner));
    }

    /** Lines that wind up around a player. */
    public void rise(Player player, Brush brush, int ticks, int strands) {
        play(List.of(new Cue(new Strokes.Helix(brush, 1, 1, 2.2, strands, 1.5, ticks), 0, false, true)),
                Spot.around(player));
    }

    /** The edge of a zone, and a little of something inside. Called again and again. */
    public void zone(Location center, double radius, Brush edge, Brush mist, Player owner) {
        if (!isOn() || edge == null && mist == null) {
            return;
        }
        Canvas canvas = canvas(center, owner);
        if (edge != null) {
            // It turns, so that few particles are enough for a closed line.
            int points = canvas.amount(Math.max(8, 2 * Math.PI * radius / RIM_GAP));
            for (int i = 0; i < points; i++) {
                double angle = 2 * Math.PI * i / points + now() * 0.07;
                canvas.dot(edge, center.getX() + Math.cos(angle) * radius, center.getY() + 0.3,
                        center.getZ() + Math.sin(angle) * radius);
            }
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; mist != null && i < canvas.amount(MIST); i++) {
            double angle = random.nextDouble(2 * Math.PI);
            double distance = radius * Math.sqrt(random.nextDouble());
            canvas.puff(mist, center.getX() + Math.cos(angle) * distance, center.getY() + random.nextDouble(0.1, 2),
                    center.getZ() + Math.sin(angle) * distance, 1, 0.1, 0);
        }
    }

    /** Lightning from the sky that makes no sound. */
    public void bolt(Entity target, Player owner) {
        play(List.of(Cue.now(BOLT)), Spot.at(target, owner));
    }

    /** What somebody was covered with flies apart. */
    public void shatter(Entity target, BlockData block, Player owner) {
        double height = target.getHeight();
        play(List.of(Cue.now(new Models.Debris(List.of(block), 1.6, 9, height * 0.8, 0.4, 14, false)),
                Cue.now(new Strokes.Puff(Brush.crumbs(block), 30, 0.4, 0, height / 2))),
                Spot.at(target.getLocation(), owner));
    }

    /** Somebody was too warm or too strong to be held. */
    public void melt(Entity target, Player owner, boolean ice) {
        Brush brush = ice ? Brush.of(Particle.CLOUD) : Brush.of(Particle.CRIT);
        play(List.of(Cue.now(new Strokes.Puff(brush, 24, 0.4, 0.06, target.getHeight() / 2))),
                Spot.at(target, owner));
        if (ice) {
            sound(target.getLocation(), "block.fire.extinguish", 0.6f, 1.2f);
        }
    }

    /** Somebody who was only here for a while is gone. */
    public void vanish(Entity gone, Player owner) {
        play(List.of(Cue.now(new Strokes.Puff(Brush.of(Particle.HAPPY_VILLAGER), 20, 0.4, 0, gone.getHeight() / 2)),
                Cue.now(new Strokes.Puff(Brush.of(Particle.CLOUD), 12, 0.3, 0.03, gone.getHeight() / 2))),
                Spot.at(gone.getLocation(), owner));
    }

    /** The attack of the Warden, from one place to another. */
    public void sonicBoom(Location from, Location to, Player owner) {
        if (!isOn()) {
            return;
        }
        Canvas canvas = canvas(from, owner);
        Vector way = to.toVector().subtract(from.toVector());
        int length = (int) Math.ceil(way.length());
        for (int i = 1; i <= length; i++) {
            double share = (double) i / length;
            canvas.dot(Brush.of(Particle.SONIC_BOOM), from.getX() + way.getX() * share,
                    from.getY() + way.getY() * share, from.getZ() + way.getZ() * share);
        }
    }

    public void sound(Location place, String name, float volume, float pitch) {
        sound(place, Sound.sound(Key.key(name), Sound.Source.PLAYER, volume, pitch));
    }

    /** Everybody around hears it. */
    public void sound(Location place, Sound sound) {
        if (!closed && settings().sounds()) {
            place.getWorld().playSound(sound, place.getX(), place.getY(), place.getZ());
        }
    }
}
