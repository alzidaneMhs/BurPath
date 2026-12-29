package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.TierTable;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/** All Paths that can be chosen. */
final class SelectMenu extends Menu {

    private final List<PathDefinition> paths;

    private SelectMenu(Services services, Player player, List<PathDefinition> paths) {
        super(services, player, "burpath.use", Math.min(6, 3 + (paths.size() + 6) / 7),
                services.configuration().get().messages().text("menu.title.select"));
        this.paths = paths;
    }

    static void open(Services services, Player player) {
        new SelectMenu(services, player, services.configuration().get().paths().values().stream()
                .filter(PathDefinition::selectable).toList()).open();
    }

    @Override
    protected boolean isChoosing() {
        return true;
    }

    @Override
    protected void draw() {
        List<Component> information = new ArrayList<>(lines("menu.select.information-lore"));
        information.add(text("menu.select.guide"));
        button(4, icon(GuiIcon.INFORMATION, text("menu.select.information"), information),
                () -> Guide.open(configuration(), player));
        List<Integer> slots = centered(paths.size(), size() / 9 - 1 - (paths.size() + 6) / 7);
        for (int i = 0; i < paths.size(); i++) {
            PathDefinition path = paths.get(i);
            button(slots.get(i), item(path, lore(path)), () -> PathMenu.openToChoose(services, player, path));
        }
    }

    private List<Component> lore(PathDefinition path) {
        List<Component> lore = new ArrayList<>();
        lore.add(text("menu.path.theme", "theme", path.theme()));
        lore.add(Component.empty());
        lore.addAll(description(path.description()));
        lore.add(Component.empty());
        for (Ability ability : configuration().unlocked(path.id(), 0)) {
            lore.add(text("menu.select.first-ability", "ability", ability.name()));
        }
        lore.add(text("menu.select.later-abilities"));
        for (int tier = 1; tier <= Math.min(TierTable.HIGHEST, configuration().tiers().maxTier()); tier++) {
            List<Ability> added = configuration().addedAt(path.id(), tier);
            if (!added.isEmpty()) {
                lore.add(text("menu.select.later-ability", "tier", tier, "ability",
                        String.join(", ", added.stream().map(Ability::name).toList())));
            }
        }
        lore.add(Component.empty());
        lore.add(text("menu.select.permanent"));
        lore.add(text("menu.common.click-details"));
        return lore;
    }
}
