package io.github.azenenen.burpath.visual;

import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;

/**
 * What something is drawn with.
 *
 * @param data what the particle needs to know, such as its color, or {@code null}
 */
public record Brush(Particle particle, Object data) {

    private static final float DUST_SIZE = 1.6f;

    /** A particle that needs no settings. */
    public static Brush of(Particle particle) {
        return new Brush(particle, null);
    }

    public static Brush dust(Color color) {
        return new Brush(Particle.DUST, new Particle.DustOptions(color, DUST_SIZE));
    }

    /** Dust that turns into another color before it disappears. */
    public static Brush blend(Color from, Color to, float size) {
        return new Brush(Particle.DUST_COLOR_TRANSITION, new Particle.DustTransition(from, to, size));
    }

    /** What flies around when a block breaks. */
    public static Brush crumbs(BlockData block) {
        return new Brush(Particle.BLOCK, block);
    }
}
