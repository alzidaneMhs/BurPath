package io.github.azenenen.burpath.visual;

import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.SoundSpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/** Reads visuals.yml. A shape with a mistake is left out. The rest of the visual still works. */
public final class VisualParser {

    /** Particles at once. More would be felt by slow computers. */
    private static final int MOST_POINTS = 300;
    private static final int MOST_BLOCKS = 48;
    private static final int LONGEST = 30 * 20;
    private static final double FURTHEST = 32;

    private final Lookup lookup;

    public VisualParser(Lookup lookup) {
        this.lookup = lookup;
    }

    /** @param known IDs that may be in the file. Others are typing mistakes */
    public Map<String, PathLook> paths(Node all, Set<String> known) {
        Map<String, PathLook> looks = new HashMap<>();
        for (String id : all.keys()) {
            Node node = all.child(id);
            if (!known.contains(id)) {
                all.problem(id, "is not a Path");
                continue;
            }
            TextColor accent = node.has("accent")
                    ? node.find("accent", Lookup::color, "a color such as '#FFB627'") : null;
            List<Brush> motes = new ArrayList<>();
            for (String text : node.texts("motes")) {
                Brush brush = Brushes.of(text, 0.8f, lookup);
                if (brush == null) {
                    node.problem("motes", "\"" + text + "\" cannot be drawn with");
                } else {
                    motes.add(brush);
                }
            }
            looks.put(id, new PathLook(node.text("symbol", ""), accent, cues(node, "advance"), cues(node, "final"),
                    cues(node, "fight"), List.copyOf(motes)));
            node.reportUnknown();
        }
        return looks;
    }

    /** @param known IDs that may be in the file. Others are typing mistakes */
    public Map<String, Appearance> abilities(Node all, Set<String> known) {
        Map<String, Appearance> looks = new HashMap<>();
        for (String id : all.keys()) {
            Node node = all.child(id);
            if (!known.contains(id)) {
                all.problem(id, "is not an ability");
                continue;
            }
            looks.put(id, new Appearance(cues(node, "cast"), cues(node, "hit"), cues(node, "charge")));
            node.reportUnknown();
        }
        return looks;
    }

    private List<Cue> cues(Node node, String key) {
        List<Cue> cues = new ArrayList<>();
        for (Node entry : node.children(key)) {
            Shape shape = shape(entry);
            boolean atStart = entry.flag("at-start", false);
            boolean follows = entry.flag("follows", false);
            if (atStart && follows) {
                entry.problem("follows", "does not fit to at-start");
            }
            int delay = Math.min(LONGEST, entry.ticks("delay", 0));
            if (shape != null) {
                entry.reportUnknown();
                cues.add(new Cue(shape, delay, atStart, follows));
            }
        }
        return List.copyOf(cues);
    }

    private Shape shape(Node node) {
        String name = node.requiredText("shape");
        return switch (name) {
            case "ring" -> painted(node, brush -> new Strokes.Ring(brush, length(node, "from", 0.5),
                    length(node, "radius", 4), height(node, 0.2), node.number("rise", 0, -FURTHEST, FURTHEST),
                    duration(node, 8)));
            case "burst" -> painted(node, brush -> new Strokes.Burst(brush, points(node, 40),
                    node.number("speed", 0.4, 0, 5), node.number("lift", 0, -2, 2), height(node, 0.3),
                    node.flag("ball", false)));
            case "helix" -> painted(node, brush -> {
                double radius = length(node, "radius", 1);
                return new Strokes.Helix(brush, radius, length(node, "end-radius", radius),
                        node.number("height", 2.4, 0, FURTHEST), node.whole("strands", 2, 1, 8),
                        node.number("turns", 1.5, -10, 10), duration(node, 20));
            });
            case "funnel" -> painted(node, brush -> new Strokes.Funnel(brush, length(node, "radius", 1),
                    length(node, "end-radius", 5), height(node, 12), points(node, 10), node.whole("strands", 3, 1, 8),
                    node.number("spin", 1.5, -10, 10), duration(node, 60)));
            case "dome" -> painted(node, brush -> new Strokes.Dome(brush, length(node, "radius", 4),
                    points(node, 40), duration(node, 20)));
            case "fall" -> painted(node, brush -> new Strokes.Fall(brush, length(node, "radius", 4),
                    height(node, 4), points(node, 40), duration(node, 40)));
            case "streak" -> painted(node, brush -> new Strokes.Streak(brush, node.number("gap", 0.4, 0.1, 4)));
            case "trail" -> painted(node, brush -> new Strokes.Trail(brush, node.whole("points", 3, 1, 20),
                    node.number("spread", 0.25, 0, 4), duration(node, 20)));
            case "arc" -> painted(node, brush -> new Strokes.Arc(brush, node.flag("from-sky", false),
                    node.number("jag", 0.4, 0, 3), duration(node, 6)));
            case "puff" -> painted(node, brush -> new Strokes.Puff(brush, points(node, 1),
                    node.number("spread", 0, 0, 8), node.number("speed", 0, 0, 5), height(node, 1)));
            case "gather" -> {
                Color color = node.find("paint", Brushes::color, "a color such as '#FFB627'");
                yield color == null ? null : new Strokes.Gather(color, length(node, "radius", 4), points(node, 30),
                        duration(node, 16), node.flag("outward", false));
            }
            case "sound" -> {
                SoundSpec sound = SoundSpec.read(node, "sound", lookup);
                if (sound == null && !node.has("sound")) {
                    node.problem("sound", "is missing");
                }
                yield sound == null ? null : new Strokes.Noise(sound.sound());
            }
            case "sigil" -> built(node, blocks -> new Models.Sigil(blocks, length(node, "radius", 3),
                    node.whole("rings", 1, 1, 3), node.whole("corners", 0, 0, 12), node.whole("skip", 2, 1, 6),
                    node.whole("rays", 0, 0, 12), node.flag("twigs", false), node.number("spin", 0, -360, 360),
                    node.number("width", 0.08, 0.01, 1), height(node, 0.06), duration(node, 40),
                    node.flag("bright", true)));
            case "spikes" -> built(node, blocks -> new Models.Spikes(blocks, length(node, "radius", 3),
                    node.whole("count", 8, 1, MOST_BLOCKS / 2), height(node, 1.4), node.number("width", 0.35, 0.02, 4),
                    node.number("lean", 20, -80, 80), duration(node, 30), node.flag("bright", false)));
            case "surge" -> built(node, blocks -> new Models.Surge(blocks, length(node, "radius", 5),
                    height(node, 1.2), node.whole("count", 16, 3, MOST_BLOCKS), duration(node, 14),
                    node.flag("bright", false)));
            case "orbit" -> built(node, blocks -> new Models.Orbit(blocks, length(node, "radius", 1.5),
                    node.whole("count", 4, 1, MOST_BLOCKS), height(node, 1), node.number("block-size", 0.4, 0.02, 4),
                    node.number("tall", 1, 0.1, 10), node.number("spin", 120, -360, 360), duration(node, 60),
                    node.flag("bright", false)));
            case "wings" -> built(node, blocks -> new Models.Wings(blocks, node.number("size", 1.8, 0.1, 8),
                    node.whole("count", 5, 1, MOST_BLOCKS / 2), height(node, 1.3),
                    Math.max(2, node.ticks("beat", 8)), duration(node, 60), node.flag("bright", true)));
            case "pillar" -> built(node, blocks -> new Models.Pillar(blocks, node.number("radius", 0.4, 0.01, 8),
                    height(node, 10), duration(node, 24), node.flag("bright", true)));
            case "debris" -> built(node, blocks -> new Models.Debris(blocks, length(node, "radius", 3),
                    node.whole("count", 10, 1, MOST_BLOCKS), height(node, 1.5),
                    node.number("block-size", 0.35, 0.02, 4), duration(node, 18), node.flag("bright", false)));
            default -> {
                if (!name.isBlank()) {
                    node.problem("shape", "\"" + name + "\" is not a shape. Those are: ring, burst, helix, funnel, "
                            + "dome, fall, streak, trail, arc, puff, gather, sound, sigil, spikes, surge, orbit, wings, "
                            + "pillar, debris");
                }
                yield null;
            }
        };
    }

    private Shape painted(Node node, Function<Brush, Shape> create) {
        Brush brush = Brushes.read(node, "paint", lookup);
        if (brush == null) {
            if (!node.has("paint")) {
                node.problem("paint", "is missing");
            }
            // Mistakes in the other settings are found all the same.
            create.apply(null);
            return null;
        }
        return create.apply(brush);
    }

    private static Shape built(Node node, Function<List<BlockData>, Shape> create) {
        List<BlockData> blocks = new ArrayList<>();
        for (String name : node.texts("blocks")) {
            Material block = Material.matchMaterial(name);
            if (block == null || !block.isBlock()) {
                node.problem("blocks", "\"" + name + "\" is not a block");
            } else {
                blocks.add(block.createBlockData());
            }
        }
        Shape shape = create.apply(List.copyOf(blocks));
        if (!node.has("blocks")) {
            node.problem("blocks", "is missing");
        }
        return blocks.isEmpty() ? null : shape;
    }

    private static int points(Node node, int fallback) {
        return node.whole("points", fallback, 1, MOST_POINTS);
    }

    private static int duration(Node node, int fallback) {
        return Math.clamp(node.ticks("duration", fallback), 1, LONGEST);
    }

    private static double length(Node node, String key, double fallback) {
        return node.number(key, fallback, 0, FURTHEST);
    }

    private static double height(Node node, double fallback) {
        return node.number("height", fallback, 0, FURTHEST);
    }
}
