package io.github.azenenen.burpath.quest;

import io.github.azenenen.burpath.ability.Condition;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/**
 * What a player has to do for a Tier, as written in quests.yml.
 *
 * @param text      what players read
 * @param entities  that count, or empty for all that fit
 * @param materials blocks or items that count, or empty for all
 */
public record Quest(QuestType type, String text, int amount, Set<EntityType> entities, Set<Material> materials,
                    List<Condition> conditions) {

    public boolean counts(EntityType entity) {
        return entities.isEmpty() || entities.contains(entity);
    }

    public boolean counts(Material material) {
        return materials.isEmpty() || materials.contains(material);
    }
}
