package io.github.azenenen.burpath.visual;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.kyori.adventure.sound.Sound;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.util.Vector;

/** Shapes that are drawn with particles. Lengths are in blocks and times in ticks. */
final class Strokes {

    /** Between two particles of a ring. It is drawn in every tick, so nobody sees the gaps. */
    private static final double GAP = 1.1;
    /** Points at this angle from each other are spread evenly, like the seeds of a sunflower. */
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));
    /** Where the middle of a player is. */
    private static final double CHEST = 1.1;

    private Strokes() {
    }

    /**
     * A ring that changes its size.
     *
     * @param rise how much higher it is in the end
     */
    record Ring(Brush brush, double from, double to, double height, double rise, int duration) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location center = place.get();
                Canvas canvas = stage.canvas(center, spot.owner());
                double share = duration == 1 ? 1 : (double) age / (duration - 1);
                // Fast at first, like a wave that loses its strength.
                double radius = from + (to - from) * (1 - (1 - share) * (1 - share));
                int points = canvas.amount(Math.max(8, 2 * Math.PI * radius / GAP));
                for (int i = 0; i < points; i++) {
                    double angle = 2 * Math.PI * (i + age * 0.37) / points;
                    canvas.dot(brush, center.getX() + Math.cos(angle) * radius,
                            center.getY() + height + rise * share, center.getZ() + Math.sin(angle) * radius);
                }
                return age + 1 < duration;
            };
        }
    }

    /**
     * Particles that fly off in all directions at once.
     *
     * @param lift how much they also go up. Not for a ball
     */
    record Burst(Brush brush, int points, double speed, double lift, double height, boolean ball) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location center = place.get();
                Canvas canvas = stage.canvas(center, spot.owner());
                int amount = canvas.amount(points);
                for (int i = 0; i < amount; i++) {
                    double up = ball ? 1 - 2 * (i + 0.5) / amount : lift;
                    double flat = ball ? Math.sqrt(1 - up * up) : 1;
                    double angle = ball ? i * GOLDEN : 2 * Math.PI * i / amount;
                    canvas.fling(brush, center.getX(), center.getY() + height, center.getZ(),
                            Math.cos(angle) * flat * speed, up * speed, Math.sin(angle) * flat * speed);
                }
                return false;
            };
        }
    }

    /**
     * Lines that wind around the place and up.
     *
     * @param end   the radius at the top
     * @param turns how often each of them goes around
     */
    record Helix(Brush brush, double radius, double end, double height, int strands, double turns, int duration)
            implements Shape {

        private static final int STEPS = 2;

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location center = place.get();
                Canvas canvas = stage.canvas(center, spot.owner());
                int steps = canvas.amount(STEPS);
                for (int step = 0; step < steps; step++) {
                    double share = (age + (double) step / steps) / duration;
                    double width = radius + (end - radius) * share;
                    for (int strand = 0; strand < strands; strand++) {
                        double angle = 2 * Math.PI * (turns * share + (double) strand / strands);
                        canvas.dot(brush, center.getX() + Math.cos(angle) * width, center.getY() + height * share,
                                center.getZ() + Math.sin(angle) * width);
                    }
                }
                return age + 1 < duration;
            };
        }
    }

    /**
     * A whirlwind that turns and sways. It stands at the place and is as wide as it gets at the top.
     *
     * @param end     the radius at the top
     * @param points  in every tick
     * @param strands how many lines the wind seems to have
     * @param spin    how often it turns in a second
     */
    record Funnel(Brush brush, double radius, double end, double height, int points, int strands, double spin,
                  int duration) implements Shape {

        /** How long it takes to rise, in ticks. */
        private static final double RISE = 12;
        /** How often each line winds around it on the way up. */
        private static final double TURNS = 1.5;
        /** With every tick, the particles are at other heights, so that few of them are enough for all of it. */
        private static final double SHIFT = 0.618;
        private static final double SWAY = 0.9;

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location foot = place.get();
                Canvas canvas = stage.canvas(foot, spot.owner());
                double grown = Math.min(1, (age + 1) / RISE);
                int amount = canvas.amount(points * grown);
                for (int i = 0; i < amount; i++) {
                    double share = (i + age * SHIFT % 1) / amount * grown;
                    double width = radius + (end - radius) * share * share;
                    double angle = 2 * Math.PI * ((double) ((i + age) % strands) / strands + TURNS * share
                            - spin * age / 20);
                    double lean = SWAY * share;
                    canvas.dot(brush, foot.getX() + Math.cos(angle) * width + Math.sin(age * 0.12 + share * 3) * lean,
                            foot.getY() + height * share,
                            foot.getZ() + Math.sin(angle) * width + Math.cos(age * 0.1 + share * 3) * lean);
                }
                return age + 1 < duration;
            };
        }
    }

    /** The upper half of a ball around the place. */
    record Dome(Brush brush, double radius, int points, int duration) implements Shape {

        private static final int INTERVAL = 4;

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                if (age % INTERVAL == 0) {
                    Location center = place.get();
                    Canvas canvas = stage.canvas(center, spot.owner());
                    int amount = canvas.amount(points);
                    for (int i = 0; i < amount; i++) {
                        double up = (i + 0.5) / amount;
                        double flat = Math.sqrt(1 - up * up) * radius;
                        double angle = i * GOLDEN + age * 0.05;
                        canvas.dot(brush, center.getX() + Math.cos(angle) * flat, center.getY() + up * radius,
                                center.getZ() + Math.sin(angle) * flat);
                    }
                }
                return age + 1 < duration;
            };
        }
    }

    /**
     * Something that falls from above, or rises if that is what its particles do.
     *
     * @param points every second
     */
    record Fall(Brush brush, double radius, double height, int points, int duration) implements Shape {

        private static final int INTERVAL = 2;

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                if (age % INTERVAL == 0) {
                    Location center = place.get();
                    Canvas canvas = stage.canvas(center, spot.owner());
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    for (int i = 0; i < canvas.amount(points * INTERVAL / 20.0); i++) {
                        double angle = random.nextDouble(2 * Math.PI);
                        double distance = radius * Math.sqrt(random.nextDouble());
                        canvas.dot(brush, center.getX() + Math.cos(angle) * distance,
                                center.getY() + height * random.nextDouble(0.7, 1),
                                center.getZ() + Math.sin(angle) * distance);
                    }
                }
                return age + 1 < duration;
            };
        }
    }

    /**
     * Streaks of light that fly to the place, or away from it.
     *
     * @param duration how long each of them flies
     */
    record Gather(Color color, double radius, int points, int duration, boolean outward) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location middle = place.get().add(0, CHEST, 0);
                Canvas canvas = stage.canvas(middle, spot.owner());
                ThreadLocalRandom random = ThreadLocalRandom.current();
                int amount = canvas.amount(points);
                for (int i = 0; i < amount; i++) {
                    double up = random.nextDouble(-0.1, 1);
                    double flat = Math.sqrt(1 - up * up) * radius;
                    double angle = i * GOLDEN;
                    Location far = middle.clone().add(Math.cos(angle) * flat, up * radius * 0.7,
                            Math.sin(angle) * flat);
                    Location from = outward ? middle : far;
                    canvas.dot(new Brush(Particle.TRAIL, new Particle.Trail(outward ? far : middle, color,
                            random.nextInt(duration * 2 / 3, duration + 1))), from.getX(), from.getY(), from.getZ());
                }
                return false;
            };
        }
    }

    /** A line from where the player was to the place. */
    record Streak(Brush brush, double gap) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location goal = place.get();
                Vector way = goal.toVector().subtract(spot.start().toVector());
                Canvas canvas = stage.canvas(goal, spot.owner());
                int points = canvas.amount(Math.min(80, way.length() / gap));
                for (int i = 0; i <= points; i++) {
                    double share = (double) i / points;
                    double angle = i * 0.8;
                    canvas.dot(brush, spot.start().getX() + way.getX() * share + Math.cos(angle) * 0.25,
                            spot.start().getY() + way.getY() * share + CHEST + Math.sin(angle) * 0.25,
                            spot.start().getZ() + way.getZ() * share);
                }
                return false;
            };
        }
    }

    /**
     * What somebody leaves behind while they move.
     *
     * @param points in every tick
     */
    record Trail(Brush brush, int points, double spread, int duration) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location here = place.get();
                Canvas canvas = stage.canvas(here, spot.owner());
                canvas.puff(brush, here.getX(), here.getY() + 0.6, here.getZ(), canvas.amount(points), spread, 0.02);
                return age + 1 < duration;
            };
        }
    }

    /**
     * Lightning that is drawn anew again and again, from where the hit came from or from the sky.
     *
     * @param jag how far it strays from the straight way
     */
    record Arc(Brush brush, boolean sky, double jag, int duration) implements Shape {

        private static final int INTERVAL = 3;
        private static final double SKY = 14;
        private static final double DOT_GAP = 0.25;

        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                if (age % INTERVAL == 0) {
                    Vector goal = place.get().add(0, CHEST, 0).toVector();
                    Vector from = sky ? goal.clone().add(new Vector(0, SKY, 0))
                            : spot.source().toVector().add(new Vector(0, CHEST, 0));
                    draw(stage.canvas(place.get(), spot.owner()), from, goal);
                }
                return age + 1 < duration;
            };
        }

        private void draw(Canvas canvas, Vector from, Vector goal) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            Vector way = goal.clone().subtract(from);
            int bends = Math.clamp((int) Math.round(way.length() / 1.2), 1, 14);
            Vector last = from;
            for (int bend = 1; bend <= bends; bend++) {
                Vector next = from.clone().add(way.clone().multiply((double) bend / bends));
                if (bend < bends) {
                    next.add(new Vector(random.nextDouble(-jag, jag), random.nextDouble(-jag, jag),
                            random.nextDouble(-jag, jag)));
                }
                Vector piece = next.clone().subtract(last);
                int points = canvas.amount(piece.length() / DOT_GAP);
                for (int i = 0; i < points; i++) {
                    double share = (double) i / points;
                    canvas.dot(brush, last.getX() + piece.getX() * share, last.getY() + piece.getY() * share,
                            last.getZ() + piece.getZ() * share);
                }
                last = next;
            }
        }
    }

    /** A small cloud, or a single flash. */
    record Puff(Brush brush, int points, double spread, double speed, double height) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                Location center = place.get();
                Canvas canvas = stage.canvas(center, spot.owner());
                canvas.puff(brush, center.getX(), center.getY() + height, center.getZ(),
                        points == 1 ? 1 : canvas.amount(points), spread, speed);
                return false;
            };
        }
    }

    /** Something to hear. */
    record Noise(Sound sound) implements Shape {
        @Override
        public Scene open(Stage stage, Supplier<Location> place, Spot spot) {
            return age -> {
                stage.sound(place.get(), sound);
                return false;
            };
        }

        @Override
        public boolean isSound() {
            return true;
        }
    }
}
