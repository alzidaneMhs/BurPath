package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.TierTable;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;

/**
 * Everything from the configuration files. It never changes; a reload creates a new one.
 *
 * @param disabled  IDs of abilities that administrators turned off
 * @param paths     in the order of the file
 * @param abilities in the order of the file
 */
public record Configuration(Settings settings, Set<String> disabled, TierTable tiers,
                            Map<String, PathDefinition> paths, Map<String, Ability> abilities, Messages messages,
                            Material filler, Map<GuiIcon, Material> icons) {

    Configuration withDisabled(Set<String> ids) {
        return new Configuration(settings, ids, tiers, paths, abilities, messages, filler, icons);
    }

    /** Whether an ability is neither turned off in its file nor by an administrator. */
    public boolean isOn(Ability ability) {
        return ability.enabled() && !disabled.contains(ability.id());
    }

    /** All abilities of a Path, from the lowest Tier to the highest. */
    public List<Ability> abilitiesOf(String path) {
        return abilities.values().stream().filter(ability -> ability.path().equals(path))
                .sorted(Comparator.comparingInt(Ability::tier)).toList();
    }

    /** The abilities a player at a Tier has: without those that are turned off or replaced by a better one. */
    public List<Ability> unlocked(String path, int tier) {
        List<Ability> reached = abilitiesOf(path).stream()
                .filter(ability -> ability.tier() <= tier && isOn(ability)).toList();
        Set<String> replaced = new HashSet<>();
        reached.forEach(ability -> replaced.addAll(ability.replaces()));
        return reached.stream().filter(ability -> !replaced.contains(ability.id())).toList();
    }

    /** The abilities that a Tier adds. */
    public List<Ability> addedAt(String path, int tier) {
        return abilitiesOf(path).stream().filter(ability -> ability.tier() == tier && isOn(ability)).toList();
    }
}
