package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Experience;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The menus for administrators. They do the same as the commands and need the same permissions. */
final class AdminMenus {

    private static final String ADMIN = "burpath.admin";

    private AdminMenus() {
    }

    static void open(Services services, Player player) {
        new Overview(services, player).open();
    }

    private static List<Component> state(Menu menu, Player target) {
        Optional<PlayerData> data = menu.services.data().get(target.getUniqueId());
        if (data.isEmpty()) {
            return List.of(menu.text("menu.admin.player-not-loaded"));
        }
        if (!data.get().hasPath()) {
            return List.of(menu.text("menu.admin.player-none"));
        }
        PathDefinition path = menu.configuration().paths().get(data.get().path());
        return List.of(menu.text("menu.admin.player-path", "path",
                        path == null ? Component.text(data.get().path()) : path.displayName()),
                menu.text("menu.admin.player-tier", "tier", data.get().tier()),
                menu.text("menu.admin.player-level", "level", Experience.level(data.get().points())));
    }

    /** Everybody who is online. */
    private static final class Overview extends PagedMenu<Player> {

        private Overview(Services services, Player player) {
            super(services, player, ADMIN, services.configuration().get().messages().text("menu.title.admin"));
        }

        @Override
        protected List<Player> entries() {
            return services.server().getOnlinePlayers().stream().<Player>map(online -> online)
                    .sorted(Comparator.comparing(Player::getName)).toList();
        }

        @Override
        protected void drawEntry(int slot, Player target) {
            button(slot, head(target, text("menu.admin.player", "player", target.getName()), state(this, target)),
                    () -> new Manage(services, player, target).open());
        }

        @Override
        protected void drawButtons() {
            List<Component> plugins = new ArrayList<>();
            services.integrations().statuses().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                    .forEach(entry -> plugins.add(text("menu.admin.integration", "name", entry.getKey(), "status",
                            text(entry.getValue().message()))));
            show(48, icon(GuiIcon.ADMIN_INTEGRATIONS, text("menu.admin.integrations"), plugins));
            button(49, "burpath.admin.abilities", icon(GuiIcon.ABILITIES, text("menu.admin.abilities")),
                    () -> new Abilities(services, player).open());
            button(50, "burpath.admin.reload", icon(GuiIcon.ADMIN_RELOAD, text("menu.admin.reload")), () -> {
                player.closeInventory();
                services.admin().reload(player);
            });
        }
    }

    /** One player. */
    private static final class Manage extends Menu {

        private final Player target;

        private Manage(Services services, Player player, Player target) {
            super(services, player, ADMIN, 5, services.configuration().get().messages()
                    .text("menu.title.admin-player", "player", target.getName()));
            this.target = target;
        }

        @Override
        protected void draw() {
            Optional<PlayerData> data = services.data().get(target.getUniqueId());
            show(4, head(target, text("menu.admin.player", "player", target.getName()), state(this, target)));
            back(36, () -> AdminMenus.open(services, player));
            if (data.isEmpty()) {
                return;
            }
            button(data.get().hasPath() ? 39 : 40, "burpath.admin.setpath",
                    icon(GuiIcon.INFORMATION, text("menu.admin.set-path")),
                    () -> new ChoosePath(services, player, target).open());
            if (!data.get().hasPath()) {
                return;
            }
            // null if it was removed from paths.yml.
            PathDefinition path = configuration().paths().get(data.get().path());
            int tiers = configuration().tiers().maxTier() + 1;
            List<Integer> slots = centered(tiers, 2);
            for (int number = 0; number < tiers; number++) {
                int tier = number;
                ItemStack item = item(path == null ? Material.PAPER : path.tierIcon(number),
                        text("menu.admin.set-tier", "tier", number), List.of());
                item.setAmount(Math.max(1, number));
                glowing(item, number == data.get().tier());
                mark(slots.get(number) + 9, number, data.get().tier());
                button(slots.get(number), "burpath.admin.settier", item, () -> services.admin()
                        .setTier(player, target.getUniqueId(), target.getName(), tier).thenRun(this::update));
            }
            button(41, "burpath.admin.reset", icon(GuiIcon.ADMIN_RESET, text("menu.admin.reset"),
                    lines("menu.admin.reset-lore")), this::confirmReset);
        }

        private void confirmReset() {
            ConfirmMenu.open(services, player, "burpath.admin.reset",
                    head(target, text("menu.admin.reset-question", "player", target.getName()), state(this, target)),
                    () -> {
                        player.closeInventory();
                        services.admin().reset(player, target.getUniqueId(), target.getName());
                    }, () -> new Manage(services, player, target).open());
        }

        private void update() {
            if (player.getOpenInventory().getTopInventory().equals(getInventory())) {
                redraw();
            }
        }
    }

    private static final class ChoosePath extends Menu {

        private final Player target;

        private ChoosePath(Services services, Player player, Player target) {
            super(services, player, "burpath.admin.setpath", 6, services.configuration().get().messages()
                    .text("menu.title.admin-path", "player", target.getName()));
            this.target = target;
        }

        @Override
        protected void draw() {
            List<PathDefinition> paths = List.copyOf(configuration().paths().values());
            List<Integer> slots = centered(Math.min(28, paths.size()), 1);
            for (int i = 0; i < slots.size(); i++) {
                PathDefinition path = paths.get(i);
                button(slots.get(i), item(path, List.of(text("menu.path.theme", "theme", path.theme()))),
                        () -> services.admin().setPath(player, target.getUniqueId(), target.getName(), path)
                                .thenRun(() -> new Manage(services, player, target).open()));
            }
            back(45, () -> new Manage(services, player, target).open());
        }
    }

    /** Switches for all abilities. */
    private static final class Abilities extends PagedMenu<Ability> {

        private Abilities(Services services, Player player) {
            super(services, player, "burpath.admin.abilities",
                    services.configuration().get().messages().text("menu.title.admin-abilities"));
        }

        @Override
        protected List<Ability> entries() {
            return List.copyOf(configuration().abilities().values());
        }

        @Override
        protected void drawEntry(int slot, Ability ability) {
            boolean on = configuration().isOn(ability);
            PathDefinition path = configuration().paths().get(ability.path());
            List<Component> lore = new ArrayList<>();
            lore.add(path.displayName().append(Component.text(" · " + ability.tier())));
            lore.addAll(description(ability.description()));
            lore.add(text("menu.admin.ability-id", "id", ability.id()));
            lore.add(text(!ability.enabled() ? "menu.admin.ability-off-in-file"
                    : on ? "menu.admin.ability-on" : "menu.admin.ability-off"));
            button(slot, icon(on ? GuiIcon.ABILITY_ON : GuiIcon.ABILITY_OFF,
                    text("menu.admin.ability", "ability", ability.name()), lore), () -> {
                        services.admin().setAbility(player, ability, !on);
                        redraw();
                    });
        }

        @Override
        protected void drawButtons() {
            back(49, () -> AdminMenus.open(services, player));
        }
    }
}
