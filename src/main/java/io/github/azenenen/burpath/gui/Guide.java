package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Durations;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.entity.Player;

/** Explains the Paths in a book. It only opens on the screen, nobody gets it as an item. */
final class Guide {

    private Guide() {
    }

    static void open(Configuration configuration, Player player) {
        Messages messages = configuration.messages();
        TierTable tiers = configuration.tiers();
        List<Component> requirements = new ArrayList<>();
        for (int tier = 1; tier <= tiers.maxTier(); tier++) {
            requirements.add(messages.text("guide.tier", "tier", tier, "level", tiers.tier(tier).level()));
        }
        List<Component> pages = messages.lines("guide.pages",
                "tiers", Component.join(JoinConfiguration.newlines(), requirements),
                "time", Durations.write(messages, configuration.settings().combatTicks()),
                "levels", messages.text(tiers.pathLevels() ? "guide.levels-path"
                        : tiers.consumeLevels() ? "guide.levels-taken" : "guide.levels-kept"));
        player.closeInventory();
        player.openBook(Book.book(Component.empty(), Component.empty(), pages));
    }
}
