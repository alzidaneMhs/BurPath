package io.github.azenenen.burpath.path;

import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.PathLook;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;

/**
 * A Path that players can choose.
 *
 * @param itemModel       model from a resource pack, or {@code null}
 * @param tierIcons       one for every Tier, starting with Tier 0
 * @param strongest       when it is at its best compared to the others, or an empty text
 * @param style           how to play it, or an empty text
 * @param particle        or {@code null}
 * @param meleeMultiplier multiplied with the melee damage bonus of the Tiers
 * @param selectable      whether new players can choose it
 * @param look            its symbol, second color and effects
 * @param titles          one for every Tier, starting with Tier 0
 */
public record PathDefinition(String id, String name, TextColor color, Material icon, NamespacedKey itemModel,
                             List<Material> tierIcons, String theme, String strongest, String style,
                             String description, Particle particle, double meleeMultiplier, boolean selectable,
                             PathLook look, List<Title> titles) {

    /** @param full for profiles, {@code brief} for chat */
    public record Title(Component full, Component brief) {
    }

    public Component displayName() {
        return Component.text(name, color);
    }

    /** The name for places where it should stand out: with its symbol, and in both colors. */
    public Component banner() {
        TextColor accent = look.accent() == null ? color : look.accent();
        Component text = Text.gradient(name, color, accent);
        return look.symbol().isEmpty() ? text
                : Component.textOfChildren(Component.text(look.symbol() + " ", accent), text);
    }

    public Title title(int tier) {
        return titles.get(Math.clamp(tier, 0, titles.size() - 1));
    }

    public Material tierIcon(int tier) {
        return tierIcons.get(Math.clamp(tier, 0, tierIcons.size() - 1));
    }
}
