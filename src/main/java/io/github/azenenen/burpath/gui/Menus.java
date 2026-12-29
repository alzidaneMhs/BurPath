package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import java.util.Optional;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** Opens the menus for the rest of the plugin. */
public final class Menus {

    private final Services services;

    public Menus(Services services) {
        this.services = services;
    }

    private void explain(Player player, Outcome outcome) {
        services.configuration().get().messages().send(player, outcome.message());
    }

    /** The profile of the player, or the selection for those who have no Path. */
    public void main(Player player) {
        Optional<PlayerData> data = services.data().get(player.getUniqueId());
        if (data.isEmpty()) {
            explain(player, Outcome.NOT_LOADED);
        } else if (!data.get().hasPath()) {
            SelectMenu.open(services, player);
        } else {
            profile(player, player, player.getName(), data.get());
        }
    }

    public void select(Player player) {
        Optional<PlayerData> data = services.data().get(player.getUniqueId());
        if (data.isEmpty()) {
            explain(player, Outcome.NOT_LOADED);
        } else if (data.get().hasPath()) {
            explain(player, Outcome.HAS_PATH);
        } else {
            SelectMenu.open(services, player);
        }
    }

    /** @param data of the owner, with a Path */
    public void profile(Player player, OfflinePlayer owner, String name, PlayerData data) {
        if (services.configuration().get().paths().containsKey(data.path())) {
            ProfileMenu.open(services, player, owner, name, data);
        } else {
            explain(player, Outcome.UNKNOWN_PATH);
        }
    }

    public void abilities(Player player) {
        Outcome state = services.progression().check(player);
        Optional<PathDefinition> path = services.progression().path(player);
        if (path.isEmpty()) {
            explain(player, state);
        } else {
            PathMenu.open(services, player, path.get(), services.progression().tier(player), player.getUniqueId(),
                    () -> main(player));
        }
    }

    public void guide(Player player) {
        Guide.open(services.configuration().get(), player);
    }

    public void progress(Player player) {
        AdvanceMenu.open(services, player);
    }

    public void admin(Player player) {
        AdminMenus.open(services, player);
    }
}
