package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityType;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.util.Durations;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** One Path with everything it gives, for choosing it or as part of a profile. */
final class PathMenu extends Menu {

    private final PathDefinition path;
    /** The Tier of the player it is about, or -1 while choosing. */
    private final int tier;
    /** Whose cooldowns are shown, or {@code null}. */
    private final UUID owner;
    /** {@code null} for no button. */
    private final Runnable back;

    private PathMenu(Services services, Player player, String permission, PathDefinition path, int tier, UUID owner,
                     Runnable back) {
        super(services, player, permission, 5,
                services.configuration().get().messages().text("menu.title.path", "path", path.displayName()));
        this.path = path;
        this.tier = tier;
        this.owner = owner;
        this.back = back;
    }

    static void openToChoose(Services services, Player player, PathDefinition path) {
        new PathMenu(services, player, "burpath.use", path, -1, null, () -> SelectMenu.open(services, player)).open();
    }

    static void open(Services services, Player player, PathDefinition path, int tier, UUID owner, Runnable back) {
        new PathMenu(services, player, "burpath.profile", path, tier, owner, back).open();
    }

    @Override
    protected boolean isChoosing() {
        return tier < 0;
    }

    @Override
    protected void draw() {
        show(4, item(path, about(path)));

        int tiers = configuration().tiers().maxTier() + 1;
        List<Integer> slots = centered(tiers, 2);
        for (int number = 0; number < tiers; number++) {
            show(slots.get(number), tierItem(number, tiers - 1));
            if (tier >= 0) {
                mark(slots.get(number) + 9, number, tier);
            }
        }
        if (back != null) {
            back(36, back);
        }
        if (tier < 0) {
            button(40, icon(GuiIcon.CONFIRM, text("menu.path.choose"), lines("menu.path.choose-lore")),
                    this::confirm);
        }
    }

    private ItemStack tierItem(int number, int highest) {
        List<Component> lore = new ArrayList<>();
        if (number > tier && number > 0) {
            lore.add(text("menu.path.level", "level", configuration().tiers().tier(number).level(), "kind",
                    configuration().levelName()));
            configuration().quest(path.id(), number)
                    .ifPresent(quest -> lore.add(text("menu.path.quest", "quest", quest.text())));
        }
        if (tier >= 0) {
            lore.add(tierState(number, tier));
        }
        List<Ability> unlocked = configuration().unlocked(path.id(), Math.max(0, tier));
        for (Ability ability : configuration().abilitiesOf(path.id())) {
            if (ability.tier() == number) {
                lore.add(Component.empty());
                lore.addAll(abilityLines(ability, number <= tier && !unlocked.contains(ability)));
            }
        }
        ItemStack item = item(path.tierIcon(number),
                text("menu.path.tier", "tier", number, "title", path.title(number).full()), lore);
        item.setAmount(Math.max(1, number));
        // Without a Tier of their own, players see what they can become.
        return glowing(item, number == (tier < 0 ? highest : tier));
    }

    private List<Component> abilityLines(Ability ability, boolean replaced) {
        List<Component> lines = new ArrayList<>();
        if (!configuration().isOn(ability)) {
            lines.add(text("menu.path.ability-off", "ability", ability.name()));
            return lines;
        }
        lines.add(text(replaced ? "menu.path.ability-replaced" : "menu.path.ability", "ability", ability.name()));
        lines.addAll(description(ability.description()));
        if (ability.type() == AbilityType.ACTIVE) {
            lines.add(text("menu.path.active"));
        }
        if (ability.type().needsRest()) {
            lines.add(text("menu.path.cooldown", "time", time(ability.cooldown())));
            int left = owner == null || replaced ? 0 : services.abilities().cooldownLeft(owner, ability);
            if (left > 0) {
                lines.add(text("menu.path.ready-in", "time", time(left)));
            }
        } else if (ability.type() == AbilityType.PERIODIC) {
            lines.add(text("menu.path.interval", "time", time(ability.interval())));
        }
        return lines;
    }

    private String time(int ticks) {
        return Durations.write(configuration().messages(), ticks);
    }

    private void confirm() {
        ConfirmMenu.openToChoose(services, player, "burpath.use",
                item(path.icon(), text("menu.confirm-choice.question", "path", path.displayName()),
                        lines("menu.confirm-choice.lore")),
                this::choose, () -> openToChoose(services, player, path));
    }

    private void choose() {
        player.closeInventory();
        services.progression().choose(player, path.id()).thenAccept(outcome -> {
            if (outcome != Outcome.DONE) {
                configuration().messages().send(player, outcome.message());
            }
        });
    }
}
