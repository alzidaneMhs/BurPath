package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Tier;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Text;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;

/** Writes rewards as lines of text. */
final class Descriptions {

    private Descriptions() {
    }

    /** What a player gets by reaching a Tier. */
    static List<Component> gained(Configuration configuration, PathDefinition path, int number) {
        Messages messages = configuration.messages();
        Tier tier = configuration.tiers().tier(number);
        List<Component> lines = new ArrayList<>(rewards(messages, new TierTable.Rewards(tier.maxHealth(),
                tier.miningSpeed(), tier.speed(), tier.meleeDamage())));
        lines.add(messages.text("menu.reward.title", "title", path.title(number).full()));
        for (Ability ability : configuration.addedAt(path.id(), number)) {
            lines.add(messages.text("menu.reward.ability", "ability", ability.name()));
        }
        return lines;
    }

    static List<Component> rewards(Messages messages, TierTable.Rewards rewards) {
        List<Component> lines = new ArrayList<>();
        if (rewards.maxHealth() > 0) {
            lines.add(messages.text("menu.reward.health", "value", Text.number(rewards.maxHealth()), "hearts",
                    Text.number(rewards.maxHealth() / 2)));
        }
        if (rewards.miningSpeed() > 0) {
            lines.add(messages.text("menu.reward.mining", "value", Text.percent(rewards.miningSpeed())));
        }
        if (rewards.speed() > 0) {
            lines.add(messages.text("menu.reward.speed", "value", Text.roman(rewards.speed())));
        }
        if (rewards.meleeDamage() > 0) {
            lines.add(messages.text("menu.reward.damage", "value", Text.number(rewards.meleeDamage())));
        }
        return lines;
    }
}
