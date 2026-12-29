package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.progression.TierTable;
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
        if (check == Outcome.DONE || check == Outcome.LEVEL_TOO_LOW || check == Outcome.LEVEL_NOT_EXACT) {
            new AdvanceMenu(services, player, services.progression().path(player).orElseThrow(),
                    services.progression().tier(player) + 1).open();
        } else {
            services.configuration().get().messages().send(player, check.message());
        }
    }

    static void advance(Services services, Player player) {
        TierTable tiers = services.configuration().get().tiers();
        int level = tiers.tier(Math.min(services.progression().tier(player) + 1, tiers.maxTier())).level();
        player.closeInventory();
        services.progression().advance(player).thenAccept(outcome -> {
            if (outcome != Outcome.DONE) {
                services.configuration().get().messages().send(player, outcome.message(), "level", level);
            }
        });
    }

    @Override
    protected void draw() {
        TierTable tiers = configuration().tiers();
        int required = tiers.tier(next).level();
        boolean ready = services.progression().check(player) == Outcome.DONE;
        show(4, glowing(item(path.tierIcon(next), path.displayName(), List.of(text("menu.advance.from", "tier", next - 1),
                text("menu.path.tier", "tier", next, "title", path.title(next).full()))), ready));

        List<Component> requirement = new ArrayList<>();
        requirement.add(text(tiers.exactLevel() ? "menu.advance.required-exact" : "menu.advance.required", "required",
                required));
        requirement.add(text("menu.advance.yours", "level", player.getLevel()));
        requirement.add(text(ready ? "menu.advance.met" : "menu.advance.not-met"));
        requirement.add(tiers.consumeLevels() ? text("menu.advance.taken", "levels", required)
                : text("menu.advance.kept"));
        show(11, icon(GuiIcon.LEVEL, text("menu.advance.requirement"), requirement));
        show(15, icon(GuiIcon.REWARDS, text("menu.advance.rewards"),
                Descriptions.gained(configuration(), path, next)));

        if (ready) {
            button(30, icon(GuiIcon.CONFIRM, text("menu.common.confirm")), () -> advance(services, player));
        } else {
            show(30, icon(GuiIcon.ADVANCE_LOCKED, text("menu.advance.not-met")));
        }
        button(32, icon(GuiIcon.CANCEL, text("menu.common.cancel")), player::closeInventory);
    }
}
