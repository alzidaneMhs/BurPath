package io.github.azenenen.burpath.path;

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
 * @param particle        or {@code null}
 * @param meleeMultiplier multiplied with the melee damage bonus of the Tiers
 * @param selectable      whether new players can choose it
 * @param titles          one for every Tier, starting with Tier 0
 */
public record PathDefinition(String id, String name, TextColor color, Material icon, NamespacedKey itemModel,
                             List<Material> tierIcons, String theme, String description, Particle particle, double meleeMultiplier,
                             boolean selectable, List<Title> titles) {

    /** @param full for profiles, {@code brief} for chat */
    public record Title(Component full, Component brief) {
    }

    public Component displayName() {
        return Component.text(name, color);
    }

    public Title title(int tier) {
        return titles.get(Math.clamp(tier, 0, titles.size() - 1));
    }

    public Material tierIcon(int tier) {
        return tierIcons.get(Math.clamp(tier, 0, tierIcons.size() - 1));
    }
}
