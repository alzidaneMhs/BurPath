package io.github.azenenen.burpath.visual;

import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import java.util.Locale;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;

/** Reads what something is drawn with. */
public final class Brushes {

    private static final String KIND = "a particle without further settings, a color such as '#FFB627', two colors, "
            + "\"flash\" with a color, or \"block\" with a block";
    private static final float SIZE = 1.6f;

    private Brushes() {
    }

    /** Returns {@code null} if there is none. */
    public static Brush read(Node node, String key, Lookup lookup) {
        float size = (float) node.number("size", SIZE, 0.1, 4);
        return !node.has(key) ? null : node.find(key, text -> of(text, size, lookup), KIND);
    }

    /** One of the entries of a list, or {@code null} if it cannot be read. */
    static Brush of(String text, float size, Lookup lookup) {
        String[] parts = text.trim().split("\\s+");
        Color first = color(parts[0]);
        if (first != null) {
            if (parts.length == 1) {
                return new Brush(Particle.DUST, new Particle.DustOptions(first, size));
            }
            Color second = color(parts[1]);
            return second == null || parts.length > 2 ? null : Brush.blend(first, second, size);
        }
        if (parts.length == 2) {
            return switch (parts[0].toLowerCase(Locale.ROOT)) {
                case "flash" -> color(parts[1]) == null ? null : new Brush(Particle.FLASH, color(parts[1]));
                case "block" -> {
                    Material block = Material.matchMaterial(parts[1]);
                    yield block == null || !block.isBlock() ? null : Brush.crumbs(block.createBlockData());
                }
                default -> null;
            };
        }
        Particle particle = lookup.particle(parts[0]);
        return particle == null || parts.length > 1 ? null : Brush.of(particle);
    }

    static Color color(String text) {
        TextColor color = Lookup.color(text);
        return color == null ? null : Color.fromRGB(color.value());
    }
}
