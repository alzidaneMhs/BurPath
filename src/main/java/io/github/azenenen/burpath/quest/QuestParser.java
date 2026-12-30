package io.github.azenenen.burpath.quest;

import io.github.azenenen.burpath.ability.AbilityParser;
import io.github.azenenen.burpath.ability.Condition;
import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.Problem;
import io.github.azenenen.burpath.progression.TierTable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/** Reads quests.yml. */
public final class QuestParser {

    private static final int MOST = 1_000_000;

    private final Lookup lookup;
    private final AbilityParser abilities;

    public QuestParser(Lookup lookup) {
        this.lookup = lookup;
        this.abilities = new AbilityParser(lookup);
    }

    /** The quests of one Path by the Tier they are for. Those with mistakes are left out. */
    public Map<Integer, Quest> parse(Node node, List<Problem> problems) {
        Map<Integer, Quest> quests = new HashMap<>();
        for (int tier = 1; tier <= TierTable.HIGHEST; tier++) {
            String key = String.valueOf(tier);
            if (node.has(key)) {
                int before = problems.size();
                Quest quest = quest(node.child(key));
                if (problems.size() == before) {
                    quests.put(tier, quest);
                }
            }
        }
        node.reportUnknown();
        return quests;
    }

    /** Reads one quest. If there were problems, the result must not be used. */
    private Quest quest(Node node) {
        QuestType type = node.option("type", QuestType.class, null);
        if (type == null && node.text("type", null) == null) {
            node.problem("type", "is missing");
        }
        String text = node.requiredText("text");
        int amount = node.whole("amount", 0, 1, MOST);
        if (!node.has("amount")) {
            node.problem("amount", "is missing");
        }
        Set<EntityType> entities = Set.of();
        Set<Material> materials = Set.of();
        if (type == QuestType.MINE) {
            materials = node.eachGroup("targets", lookup::blocks, "a block");
        } else if (type == QuestType.FISH) {
            materials = node.each("targets", lookup::item, "an item");
        } else if (type != null && type != QuestType.TRAVEL) {
            entities = node.each("targets", lookup::entity, "an entity");
        }
        List<Condition> conditions = abilities.conditions(node.child("conditions"));
        if (type == QuestType.TRAVEL && conditions.isEmpty()) {
            node.problem("conditions", "are missing");
        }
        if ((type == QuestType.MINE || type == QuestType.THROW) && !node.has("targets")) {
            node.problem("targets", "are missing");
        }
        node.reportUnknown();
        return new Quest(type, text.replace("%amount%", String.format(Locale.ROOT, "%,d", amount)), amount, entities,
                materials, List.copyOf(conditions));
    }
}
