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

    /** How many names of abilities fit into a line. */
    private static final int MOST_NAMES = 2;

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

    /** The first ones, and how many more there are. */
    private static String names(List<Ability> abilities) {
        String first = String.join(", ", abilities.stream().limit(MOST_NAMES).map(Ability::name).toList());
        return abilities.size() <= MOST_NAMES ? first : first + ", +" + (abilities.size() - MOST_NAMES);
    }

    private List<Component> lore(PathDefinition path) {
        List<Component> lore = about(path);
        lore.add(Component.empty());
        for (Ability ability : configuration().unlocked(path.id(), 0)) {
            lore.add(text("menu.select.first-ability", "ability", ability.name()));
        }
        for (int tier = 1; tier <= Math.min(TierTable.HIGHEST, configuration().tiers().maxTier()); tier++) {
            List<Ability> added = configuration().addedAt(path.id(), tier);
            if (!added.isEmpty()) {
                lore.add(text("menu.select.later-ability", "tier", tier, "ability",
                        names(added)));
            }
        }
        lore.add(Component.empty());
        lore.add(text("menu.select.permanent"));
        lore.add(text("menu.common.click-details"));
        return lore;
    }
}
