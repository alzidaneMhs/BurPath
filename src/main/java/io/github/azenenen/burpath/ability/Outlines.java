package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Prop;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** Blocks that single players see through walls. What is still there when they look again stays as it is. */
final class Outlines {

    private static final int INTERVAL = 5;
    /** Further than anybody can walk before it is over. */
    private static final double LOST = 48;

    private record Key(Player viewer, Block block) {
    }

    private static final class Outline {
        private final Prop prop;
        private final Material type;
        private int until;

        private Outline(Prop prop, Material type) {
            this.prop = prop;
            this.type = type;
        }
    }

    private final Powers powers;
    private final Map<Key, Outline> outlines = new HashMap<>();

    Outlines(Powers powers) {
        this.powers = powers;
    }

    void show(Player viewer, Block block, Color color, int ticks) {
        outlines.computeIfAbsent(new Key(viewer, block), key ->
                new Outline(powers.platform().outline(viewer, block, color), block.getType())).until =
                powers.now() + ticks;
    }

    /** Also takes away what somebody has mined in the meantime. */
    void tick() {
        if (outlines.isEmpty() || powers.now() % INTERVAL != 0) {
            return;
        }
        outlines.entrySet().removeIf(entry -> {
            Outline outline = entry.getValue();
            boolean over = powers.now() >= outline.until || !isNear(entry.getKey())
                    || entry.getKey().block().getType() != outline.type;
            if (over) {
                outline.prop.remove();
            }
            return over;
        });
    }

    private static boolean isNear(Key key) {
        Player viewer = key.viewer();
        return viewer.isOnline() && viewer.getWorld().equals(key.block().getWorld())
                && viewer.getLocation().distanceSquared(key.block().getLocation()) <= LOST * LOST;
    }

    void clear() {
        outlines.values().forEach(outline -> outline.prop.remove());
        outlines.clear();
    }
}
