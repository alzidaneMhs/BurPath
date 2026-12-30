package io.github.azenenen.burpath.visual;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shapes that are built from blocks. The first block of the list is for the most important part, and the others take
 * turns for the rest. Lengths are in blocks and times in ticks.
 */
final class Models {

    /** Blocks can only change their shape after the game of the players knows them. */
    private static final int APPEAR = 2;
    private static final float NOTHING = 0.01f;

    private Models() {
    }

    private static BlockData block(List<BlockData> blocks, int index) {
        return blocks.get(index % blocks.size());
    }

    /** Runs something for a group, and removes the group at the end. */
    private static Scene scene(Group group, int duration, IntConsumer step) {
        return new Scene() {
            @Override
            public boolean draw(int age) {
                if (age < duration) {
                    step.accept(age);
                }
                return age < duration;
            }

            @Override
            public void end() {
                group.remove();
            }
        };
    }

    /** Lets groups turn and go with their place, but only as often as somebody would notice. */
    private static final class Drift {

        /** While the place stays where it is. */
        private static final int STILL = 20;
        /** The most degrees at a time. From half a turn on, blocks would go the other way around. */
        private static final double MOST = 150;
        private static final double NOTICED = 0.02;

        private final Stage stage;
        private final Supplier<Location> place;
        /** In degrees per second. */
        private final double spin;
        private final int follow;
        private final int still;
        private Location last;
        private int lastAge;
        private double turned;

        /** @param follow how long one movement takes while the place moves, in ticks */
        private Drift(Stage stage, Supplier<Location> place, double spin, int follow) {
            this.stage = stage;
            this.place = place;
            this.spin = spin;
            this.follow = follow;
            this.still = spin == 0 ? STILL : Math.clamp((long) (MOST * 20 / Math.abs(spin)), 1, STILL);
            this.last = place.get();
        }

        /**
         * Called every tick.
         *
         * @param other turns the other way, or {@code null}
         */
        private void step(int age, Group group, Group other) {
            if (age == 0) {
                // Their game does not know the blocks yet.
                return;
            }
            Location now = place.get();
            boolean moved = now.distanceSquared(last) > NOTICED * NOTICED;
            int step = moved ? Math.min(still, follow * stage.pace()) : still;
            if (lastAge > 0 && age < lastAge + step || !moved && spin == 0) {
                return;
            }
            last = now;
            lastAge = age;
            // Where it has to be at the end of the movement, however long the ones before were.
            double goal = spin * (age + step) / 20;
            group.move(now, (float) (goal - turned), step);
            if (other != null) {
                other.move(now, (float) (turned - goal), step);
            }
            turned = goal;
        }
    }

    /**
     * A circle of lines on the ground that grows, turns and disappears again.
     *
     * @param rings   circles inside each other
     * @param corners of the star in it, or 0 for none
     * @param skip    how many corners each line of the star goes further
     * @param rays    lines from the middle outwards
     * @param twigs   whether the rays have branches, like those of a snowflake
     * @param spin    in degrees per second. The star turns the other way
     * @param width   of the lines
     */
    record Sigil(List<BlockData> blocks, double radius, int rings, int corners, int skip, int rays, boolean twigs,
                 double spin, double width, double height, int duration, boolean bright) implements Shape {

        private static final int GROW = 7;
        private static final int SHRINK = 6;
        private static final int FOLLOW = 4;
        private static final double RING_GAP = 0.36;
        private static final int RING_PARTS = 18;

        /** From and to, in a circle with the radius 1. */
        private record Line(Vector3f from, Vector3f to) {
            private Transformation shape(float size, float width) {
                return Group.bar(new Vector3f(from).mul(size), new Vector3f(to).mul(size), width);
            }
        }

        private static Vector3f point(double angle, double distance) {
            return new Vector3f((float) (Math.cos(angle) * distance), 0, (float) (Math.sin(angle) * distance));
        }

        private List<Line> circles() {
            List<Line> lines = new ArrayList<>();
            for (int ring = 0; ring < rings; ring++) {
                double distance = Math.max(0.15, 1 - ring * RING_GAP);
                int parts = Math.max(8, (int) (RING_PARTS * distance));
                for (int i = 0; i < parts; i++) {
                    lines.add(new Line(point(2 * Math.PI * i / parts, distance),
                            point(2 * Math.PI * (i + 1) / parts, distance)));
                }
            }
            return lines;
        }

        private List<Line> star() {
            List<Line> lines = new ArrayList<>();
            for (int i = 0; i < corners; i++) {
                lines.add(new Line(point(2 * Math.PI * i / corners, 0.95),
                        point(2 * Math.PI * (i + skip) / corners, 0.95)));
            }
            for (int i = 0; i < rays; i++) {
                double angle = 2 * Math.PI * i / rays;
                lines.add(new Line(point(angle, corners > 0 ? 0.6 : 0), point(angle, 0.92)));
                for (double at = 0.45; twigs && at < 0.8; at += 0.27) {
                    Vector3f root = point(angle, at);
                    lines.add(new Line(root, new Vector3f(root).add(point(angle + Math.PI / 3, 0.2))));
                    lines.add(new Line(root, new Vector3f(root).add(point(angle - Math.PI / 3, 0.2))));
                }
            }
            return lines;
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            List<Line> circles = circles();
            List<Line> star = star();
            Supplier<Location> ground = () -> place.get().add(0, height, 0);
            Location here = ground.get();
            Group outer = stage.group(here, spot.owner(), circles.size());
            Group inner = outer == null ? null : stage.group(here, spot.owner(), star.size());
            if (inner == null) {
                return outer == null ? null : scene(outer, 0, age -> { });
            }
            build(outer, circles, block(blocks, 0));
            build(inner, star, block(blocks, 1));
            Drift drift = new Drift(stage, ground, spin, FOLLOW);
            return new Scene() {
                @Override
                public boolean draw(int age) {
                    if (age == APPEAR) {
                        resize(outer, circles, 1, GROW);
                        resize(inner, star, 1, GROW);
                    } else if (age == duration - SHRINK) {
                        resize(outer, circles, NOTHING, SHRINK);
                        resize(inner, star, NOTHING, SHRINK);
                    }
                    drift.step(age, outer, inner);
                    return age < duration;
                }

                @Override
                public void end() {
                    outer.remove();
                    inner.remove();
                }
            };
        }

        private void build(Group group, List<Line> lines, BlockData block) {
            lines.forEach(line -> group.add(block, line.shape(NOTHING, NOTHING), bright));
        }

        private void resize(Group group, List<Line> lines, float share, int ticks) {
            for (int i = 0; i < group.size(); i++) {
                group.morph(i, lines.get(i).shape((float) radius * share, (float) width * share), ticks);
            }
        }
    }

    /**
     * Crystals, rocks or roots that shoot out of the ground in a circle and sink into it again.
     *
     * @param lean how far they lean outwards, in degrees. Negative values lean towards the middle
     */
    record Spikes(List<BlockData> blocks, double radius, int count, double height, double width, double lean,
                  int duration, boolean bright) implements Shape {

        private static final int GROW = 4;
        private static final int SINK = 8;
        /** A thinner and higher one inside each of them makes it look pointed. */
        private static final int LAYERS = 2;

        private record Spike(Vector3f foot, Quaternionf lean, float height, float width) {
            private Transformation shape(int layer, float share) {
                float thin = layer == 0 ? 1 : 0.55f;
                return Group.standing(new Vector3f(foot).sub(0, 0.15f, 0), lean,
                        new Vector3f(width * thin, height * share * (layer == 0 ? 0.62f : 1), width * thin));
            }
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Location center = place.get();
            Group group = stage.group(center, spot.owner(), count * LAYERS);
            if (group == null) {
                return null;
            }
            ThreadLocalRandom random = ThreadLocalRandom.current();
            List<Spike> spikes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * (i + random.nextDouble(-0.25, 0.25)) / count;
                double distance = radius * random.nextDouble(0.9, 1.1);
                double x = Math.cos(angle) * distance;
                double z = Math.sin(angle) * distance;
                double size = random.nextDouble(0.7, 1.25);
                Spike spike = new Spike(new Vector3f((float) x, (float) stage.ground(center, x, z), (float) z),
                        Group.lean(angle, Math.toRadians(lean * random.nextDouble(0.7, 1.3)))
                                .rotateY(random.nextFloat((float) Math.PI)),
                        (float) (height * size), (float) (width * random.nextDouble(0.85, 1.2)));
                spikes.add(spike);
                for (int layer = 0; layer < LAYERS; layer++) {
                    group.add(block(blocks, i + layer), spike.shape(layer, NOTHING), bright);
                }
            }
            return scene(group, duration, age -> {
                if (age == APPEAR || age == duration - SINK) {
                    for (int i = 0; i < group.size(); i++) {
                        group.morph(i, spikes.get(i / LAYERS).shape(i % LAYERS, age == APPEAR ? 1 : NOTHING),
                                age == APPEAR ? GROW : SINK);
                    }
                }
            });
        }
    }

    /** A wall of blocks that rolls outwards like a wave: low at first, then high, and low again where it ends. */
    record Surge(List<BlockData> blocks, double radius, double height, int count, int duration, boolean bright)
            implements Shape {

        private static final double START = 0.8;

        private Transformation shape(int index, double distance, double size, double lean) {
            double angle = 2 * Math.PI * index / count;
            double width = Math.max(0.3, 2 * Math.PI * distance / count * 1.05);
            // Its broad side looks to the middle.
            Quaternionf turn = Group.lean(angle, lean).rotateY((float) (Math.PI / 2 - angle));
            return Group.standing(new Vector3f((float) (Math.cos(angle) * distance), -0.1f,
                    (float) (Math.sin(angle) * distance)), turn, new Vector3f((float) width, (float) size, 0.35f));
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Group group = stage.group(place.get(), spot.owner(), count);
            if (group == null) {
                return null;
            }
            for (int i = 0; i < count; i++) {
                group.add(block(blocks, i), shape(i, START, NOTHING, 0), bright);
            }
            int half = Math.max(1, (duration - APPEAR) / 2);
            return scene(group, APPEAR + 2 * half, age -> {
                if (age == APPEAR) {
                    morph(group, START + (radius - START) * 0.6, height, half);
                } else if (age == APPEAR + half) {
                    morph(group, radius, NOTHING, half);
                }
            });
        }

        private void morph(Group group, double distance, double size, int ticks) {
            for (int i = 0; i < group.size(); i++) {
                group.morph(i, shape(i, distance, size, 0.35), ticks);
            }
        }
    }

    /**
     * Blocks that circle around the place.
     *
     * @param size of the blocks
     * @param tall how much higher than wide they are
     * @param spin in degrees per second
     */
    record Orbit(List<BlockData> blocks, double radius, int count, double height, double size, double tall,
                 double spin, int duration, boolean bright) implements Shape {

        private static final int GROW = 6;
        private static final int FOLLOW = 3;

        private Transformation shape(int index, float share) {
            double angle = 2 * Math.PI * index / count;
            float width = (float) size * share;
            return Group.centered(new Vector3f((float) (Math.cos(angle) * radius), (float) height,
                            (float) (Math.sin(angle) * radius)),
                    Group.lean(angle, 0.2).rotateY((float) (Math.PI / 2 - angle)),
                    new Vector3f(width, (float) (width * tall), tall > 1 ? width * 0.35f : width));
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Group group = stage.group(place.get(), spot.owner(), count);
            if (group == null) {
                return null;
            }
            for (int i = 0; i < count; i++) {
                group.add(block(blocks, i), shape(i, NOTHING), bright);
            }
            Drift drift = new Drift(stage, place, spin, FOLLOW);
            return scene(group, duration, age -> {
                if (age == APPEAR || age == duration - GROW) {
                    for (int i = 0; i < group.size(); i++) {
                        group.morph(i, shape(i, age == APPEAR ? 1 : NOTHING), GROW);
                    }
                }
                drift.step(age, group, null);
            });
        }
    }

    /**
     * Two wings at the back that open, beat and close again. They look where the player looks.
     *
     * @param size  how long the longest feather is
     * @param count feathers of each wing
     * @param beat  how long one movement up or down takes
     */
    record Wings(List<BlockData> blocks, double size, int count, double height, int beat, int duration,
                 boolean bright) implements Shape {

        private static final int GROW = 6;
        private static final int STEP = 2;
        private static final double REST = Math.toRadians(12);
        private static final double SWING = Math.toRadians(26);
        private static final double FAN = Math.toRadians(80);
        private static final float THIN = 0.06f;

        /** @param swing from -1 for down to 1 for up */
        private Transformation shape(int index, double swing, float share) {
            int side = index % 2 == 0 ? 1 : -1;
            double along = count == 1 ? 1 : (double) (index / 2) / (count - 1);
            // The outermost feather is the longest one and moves the most.
            double angle = REST + SWING * swing * (0.4 + 0.6 * along) - FAN * (1 - along);
            float length = (float) (size * (0.5 + 0.5 * along)) * share;
            Vector3f way = new Vector3f((float) Math.cos(angle) * side, (float) Math.sin(angle), -0.3f).normalize();
            return Group.centered(new Vector3f(way).mul(length / 2).add(0.18f * side, (float) height, -0.28f),
                    new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way),
                    new Vector3f((float) size * 0.17f * share, length, THIN * share));
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Location start = place.get();
            Group group = stage.group(start, spot.owner(), count * 2);
            if (group == null) {
                return null;
            }
            for (int i = 0; i < count * 2; i++) {
                group.add(block(blocks, i / 2), shape(i, -1, NOTHING), bright);
            }
            return new Scene() {
                private float yaw;
                private Location last = start;
                private int next = 1;

                @Override
                public boolean draw(int age) {
                    if (age == duration - GROW) {
                        morph(group, -1, NOTHING, GROW);
                    } else if (age >= APPEAR && age < duration - GROW && (age - APPEAR) % beat == 0) {
                        morph(group, (age - APPEAR) / beat % 2 == 0 ? 1 : -1, 1, beat);
                    }
                    Location now = place.get();
                    float turn = Location.normalizeYaw(now.getYaw() - yaw);
                    if (age >= next && (turn != 0 || !now.toVector().equals(last.toVector()))) {
                        int step = STEP * stage.pace();
                        next = age + step;
                        last = now;
                        yaw = now.getYaw();
                        group.move(now, turn, step);
                    }
                    return age < duration;
                }

                @Override
                public void end() {
                    group.remove();
                }
            };
        }

        private void morph(Group group, double swing, float share, int ticks) {
            for (int i = 0; i < group.size(); i++) {
                group.morph(i, shape(i, swing, share), ticks);
            }
        }
    }

    /** A pillar of light that shoots up, turns, and gets thinner until it is gone. */
    record Pillar(List<BlockData> blocks, double radius, double height, int duration, boolean bright)
            implements Shape {

        private static final int GROW = 5;
        private static final int LAYERS = 2;

        private Transformation shape(int layer, float wide, float high) {
            float width = (float) (radius * 2 * (layer == 0 ? 0.45 : 1)) * wide;
            return Group.standing(new Vector3f(), new Quaternionf(), new Vector3f(width, (float) height * high, width));
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Group group = stage.group(place.get(), spot.owner(), LAYERS);
            if (group == null) {
                return null;
            }
            for (int layer = 0; layer < LAYERS; layer++) {
                group.add(block(blocks, layer), shape(layer, 1, NOTHING), bright);
            }
            int fade = Math.max(1, duration - APPEAR - GROW);
            return scene(group, APPEAR + GROW + fade, age -> {
                if (age == 1) {
                    group.move(place.get(), 120, duration);
                }
                if (age == APPEAR || age == APPEAR + GROW) {
                    for (int layer = 0; layer < LAYERS; layer++) {
                        group.morph(layer, shape(layer, age == APPEAR ? 1 : NOTHING, 1), age == APPEAR ? GROW : fade);
                    }
                }
            });
        }
    }

    /** Pieces that fly apart, turn over and get smaller until they are gone. */
    record Debris(List<BlockData> blocks, double radius, int count, double height, double size, int duration,
                  boolean bright) implements Shape {

        private record Piece(Vector3f way, Quaternionf turn, float size) {
            private Transformation shape(double distance, double up, double share) {
                Vector3f middle = new Vector3f(way).mul((float) distance).add(0, (float) up, 0);
                Quaternionf turned = new Quaternionf().slerp(turn, (float) Math.min(1, distance));
                return Group.centered(middle, turned, new Vector3f((float) (size * share)));
            }
        }

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            Group group = stage.group(place.get(), spot.owner(), count);
            if (group == null) {
                return null;
            }
            ThreadLocalRandom random = ThreadLocalRandom.current();
            List<Piece> pieces = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * (i + random.nextDouble(-0.3, 0.3)) / count;
                float reach = (float) (radius * random.nextDouble(0.6, 1.1));
                Piece piece = new Piece(new Vector3f((float) Math.cos(angle) * reach, 0,
                        (float) Math.sin(angle) * reach),
                        new Quaternionf().rotationXYZ(random.nextFloat(2), random.nextFloat(3), random.nextFloat(2)),
                        (float) (size * random.nextDouble(0.7, 1.3)));
                pieces.add(piece);
                group.add(block(blocks, i), piece.shape(0.15, height * 0.5, 1), bright);
            }
            int half = Math.max(1, (duration - APPEAR) / 2);
            return scene(group, APPEAR + 2 * half, age -> {
                if (age == APPEAR || age == APPEAR + half) {
                    boolean rising = age == APPEAR;
                    for (int i = 0; i < group.size(); i++) {
                        group.morph(i, pieces.get(i).shape(rising ? 0.6 : 1, rising ? height : 0.1,
                                rising ? 0.85 : NOTHING), half);
                    }
                }
            });
        }
    }
}
