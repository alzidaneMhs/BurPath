package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.quest.Quest;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** What the next Tier needs and gives, and the button to get it. */
final class AdvanceMenu extends Menu {

    private final PathDefinition path;
    private final int next;

    private AdvanceMenu(Services services, Player player, PathDefinition path, int next) {
        super(services, player, "burpath.use", 4,
                services.configuration().get().messages().text("menu.title.advance", "tier", next));
        this.path = path;
        this.next = next;
    }

    /** Explains it instead if there is no next Tier. */
    static void open(Services services, Player player) {
        Outcome check = services.progression().check(player);
        if (check == Outcome.DONE || check == Outcome.LEVEL_TOO_LOW || check == Outcome.LEVEL_NOT_EXACT
                || check == Outcome.QUEST_OPEN) {
            new AdvanceMenu(services, player, services.progression().path(player).orElseThrow(),
                    services.progression().tier(player) + 1).open();
        } else {
            services.configuration().get().messages().send(player, check.message());
        }
    }

    static void advance(Services services, Player player) {
        Configuration configuration = services.configuration().get();
        TierTable tiers = configuration.tiers();
        int level = tiers.tier(Math.min(services.progression().tier(player) + 1, tiers.maxTier())).level();
        String quest = services.progression().openQuest(player).map(Quest::text).orElse("");
        player.closeInventory();
        services.progression().advance(player).thenAccept(outcome -> {
            if (outcome != Outcome.DONE) {
                configuration.messages().send(player, outcome.message(), "level", level, "kind",
                        configuration.levelName(), "quest", quest);
            }
        });
    }

    @Override
    protected void draw() {
        TierTable tiers = configuration().tiers();
        int required = tiers.tier(next).level();
        boolean ready = services.progression().check(player) == Outcome.DONE;
        show(4, glowing(item(path.tierIcon(next), path.banner(), List.of(text("menu.advance.from", "tier", next - 1),
                text("menu.path.tier", "tier", next, "title", path.title(next).full()))), ready));

        List<Component> requirement = new ArrayList<>();
        requirement.add(text(tiers.exactLevel() ? "menu.advance.required-exact" : "menu.advance.required", "required",
                required, "kind", configuration().levelName()));
        int level = services.progression().level(player);
        requirement.add(text("menu.advance.yours", "level", level));
        requirement.add(text(tiers.levelFits(level, required) ? "menu.advance.level-met"
                : "menu.advance.level-not-met"));
        if (!tiers.pathLevels()) {
            requirement.add(tiers.consumeLevels() ? text("menu.advance.taken", "levels", required)
                    : text("menu.advance.kept"));
        }
        show(11, icon(GuiIcon.LEVEL, text("menu.advance.requirement"), requirement));
        configuration().quest(path.id(), next).ifPresent(quest -> show(13, quest(quest, next)));
        show(15, icon(GuiIcon.REWARDS, text("menu.advance.rewards"),
                Descriptions.gained(configuration(), path, next)));

        if (ready) {
            button(30, icon(GuiIcon.CONFIRM, text("menu.common.confirm"), List.of(text("menu.advance.met"))),
                    () -> advance(services, player));
        } else {
            show(30, icon(GuiIcon.ADVANCE_LOCKED, text("menu.advance.not-met")));
        }
        button(32, icon(GuiIcon.CANCEL, text("menu.common.cancel")), player::closeInventory);
    }
}
