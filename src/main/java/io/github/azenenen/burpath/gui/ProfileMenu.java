package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.progression.TierTable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The Path, Tier, rewards and abilities of a player. Others do not see the experience level. */
final class ProfileMenu extends Menu {

    private static final int BAR = 20;

    private final OfflinePlayer owner;
    private final String name;
    private final PlayerData data;
    private final PathDefinition path;

    private ProfileMenu(Services services, Player player, String permission, OfflinePlayer owner, String name,
                        PlayerData data, PathDefinition path) {
        super(services, player, permission, 5,
                services.configuration().get().messages().text("menu.title.profile", "player", name));
        this.owner = owner;
        this.name = name;
        this.data = data;
        this.path = path;
    }

    /** @param data must have a Path that exists */
    static void open(Services services, Player player, OfflinePlayer owner, String name, PlayerData data) {
        String permission = player.getUniqueId().equals(data.id()) ? "burpath.profile" : "burpath.profile.others";
        new ProfileMenu(services, player, permission, owner, name, data,
                services.configuration().get().paths().get(data.path())).open();
    }

    private boolean isOwn() {
        return player.getUniqueId().equals(data.id());
    }

    @Override
    protected void draw() {
        TierTable tiers = configuration().tiers();
        int tier = tiers.effective(data.tier());
        show(4, head(owner, text("menu.profile.head", "player", name), List.of(
                text("menu.profile.title", "title", path.title(tier).full()),
                text("menu.profile.path", "path", path.displayName()),
                text("menu.profile.tier", "tier", tier),
                text("menu.profile.since", "date", LocalDate.ofInstant(data.selectedAt(), ZoneId.systemDefault())))));

        List<Component> about = new ArrayList<>();
        about.add(text("menu.path.theme", "theme", path.theme()));
        about.add(text("menu.common.click-details"));
        button(isOwn() ? 19 : 20, glowing(item(path, about), true), () -> PathMenu.open(services, player, path, tier,
                isOwn() ? data.id() : null, () -> open(services, player, owner, name, data)));

        List<Component> rewards = Descriptions.rewards(configuration().messages(), tiers.rewards(tier));
        show(isOwn() ? 23 : 22, icon(GuiIcon.REWARDS, text("menu.profile.rewards"),
                rewards.isEmpty() ? List.of(text("menu.reward.none")) : rewards));
        show(isOwn() ? 25 : 24, icon(GuiIcon.ABILITIES, text("menu.profile.abilities"), abilities(tier)));
        if (isOwn()) {
            show(21, icon(GuiIcon.LEVEL, text("menu.profile.level", "level", player.getLevel()), progress(tier)));
            advanceButton(tier);
        }
    }

    private List<Component> abilities(int tier) {
        List<Ability> unlocked = configuration().unlocked(path.id(), tier);
        return unlocked.isEmpty() ? List.of(text("menu.profile.abilities-none"))
                : unlocked.stream().map(ability -> text("menu.profile.ability", "ability", ability.name())).toList();
    }

    private List<Component> progress(int tier) {
        TierTable tiers = configuration().tiers();
        if (tier >= tiers.maxTier()) {
            return List.of(text("menu.profile.finished"));
        }
        int required = tiers.tier(tier + 1).level();
        double share = required == 0 ? 1 : Math.min(1, (double) player.getLevel() / required);
        int full = (int) (share * BAR);
        Component bar = Component.text("|".repeat(full), NamedTextColor.GREEN)
                .append(Component.text("|".repeat(BAR - full), NamedTextColor.DARK_GRAY));
        return List.of(text(tiers.exactLevel() ? "menu.profile.next-exact" : "menu.profile.next", "tier", tier + 1,
                "required", required), text("menu.profile.progress", "bar", bar, "percent", (int) (share * 100)));
    }

    private void advanceButton(int tier) {
        TierTable tiers = configuration().tiers();
        if (tier >= tiers.maxTier()) {
            show(40, glowing(icon(GuiIcon.ADVANCE_FINISHED, text("menu.profile.advance-finished"),
                    List.of(text("menu.profile.finished"))), true));
            return;
        }
        int required = tiers.tier(tier + 1).level();
        boolean ready = services.progression().check(player) == Outcome.DONE;
        ItemStack item;
        if (ready) {
            item = glowing(icon(GuiIcon.ADVANCE_READY, text("menu.profile.advance-ready", "tier", tier + 1),
                    lines("menu.profile.advance-ready-lore")), true);
        } else {
            item = icon(GuiIcon.ADVANCE_LOCKED, text("menu.profile.advance-locked", "tier", tier + 1),
                    tiers.exactLevel() ? lines("menu.profile.advance-locked-lore-exact", "level", required)
                            : lines("menu.profile.advance-locked-lore", "missing", required - player.getLevel()));
        }
        button(40, "burpath.use", item, () -> {
            if (configuration().tiers().confirmation() || services.progression().check(player) != Outcome.DONE) {
                AdvanceMenu.open(services, player);
            } else {
                AdvanceMenu.advance(services, player);
            }
        });
    }
}
