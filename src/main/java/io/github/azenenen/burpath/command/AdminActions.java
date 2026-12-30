package io.github.azenenen.burpath.command;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.ConfigurationService;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.config.Problem;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** What administrators can do, for commands and menus. Tells the administrator and the player what happened. */
public final class AdminActions {

    private static final int SHOWN_PROBLEMS = 8;

    private final JavaPlugin plugin;
    private final ConfigurationService configuration;
    private final ProgressionService progression;
    private final AbilityService abilities;
    private final Runnable closeMenus;
    private final Consumer<Player> invitation;

    /**
     * @param closeMenus closes the open menus of all players
     * @param invitation asks a player without a Path to choose one
     */
    public AdminActions(JavaPlugin plugin, ConfigurationService configuration, ProgressionService progression,
                        AbilityService abilities, Runnable closeMenus, Consumer<Player> invitation) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.progression = progression;
        this.abilities = abilities;
        this.closeMenus = closeMenus;
        this.invitation = invitation;
    }

    private Messages messages() {
        return configuration.get().messages();
    }

    private static String actor(CommandSender sender) {
        return sender instanceof Player ? sender.getName() : "console";
    }

    private void tell(UUID target, CommandSender sender, String message, Object... values) {
        Player player = plugin.getServer().getPlayer(target);
        if (player != null && !player.equals(sender)) {
            messages().send(player, message, values);
        }
    }

    public CompletableFuture<Outcome> setPath(CommandSender sender, UUID target, String name, PathDefinition path) {
        return progression.setPath(target, path.id(), actor(sender)).thenApply(outcome -> {
            if (outcome == Outcome.DONE) {
                messages().send(sender, "admin.path-set", "player", name, "path", path.displayName());
                tell(target, sender, "admin.changed-path", "path", path.displayName());
            } else {
                messages().send(sender, "admin.failed");
            }
            return outcome;
        });
    }

    public CompletableFuture<Outcome> setTier(CommandSender sender, UUID target, String name, int tier) {
        return progression.setTier(target, tier, actor(sender)).thenApply(outcome -> {
            report(outcome, sender, target, name, "admin.tier-set", "admin.changed-tier", "tier", tier);
            return outcome;
        });
    }

    /** Sets the level of the Path, for tests and to make up for something. */
    public void setLevel(CommandSender sender, UUID target, String name, int level) {
        progression.setLevel(target, level, actor(sender)).thenAccept(outcome ->
                report(outcome, sender, target, name, "admin.level-set", "admin.changed-level", "level", level));
    }

    /** Sets how much of the next quest is done. */
    public void setQuest(CommandSender sender, UUID target, String name, int done) {
        progression.setQuest(target, done, actor(sender)).thenAccept(outcome ->
                report(outcome, sender, target, name, "admin.quest-set", "admin.changed-quest", "done", done));
    }

    private void report(Outcome outcome, CommandSender sender, UUID target, String name, String message,
                        String messageToTarget, String placeholder, int value) {
        switch (outcome) {
            case DONE -> {
                messages().send(sender, message, "player", name, placeholder, value);
                tell(target, sender, messageToTarget, placeholder, value);
            }
            case NO_PATH -> messages().send(sender, "command.target-no-path", "player", name);
            default -> messages().send(sender, "admin.failed");
        }
    }

    public CompletableFuture<Outcome> reset(CommandSender sender, UUID target, String name) {
        return progression.reset(target, actor(sender)).thenApply(outcome -> {
            switch (outcome) {
                case DONE -> {
                    messages().send(sender, "admin.reset", "player", name);
                    tell(target, sender, "admin.changed-reset");
                    Player player = plugin.getServer().getPlayer(target);
                    if (player != null) {
                        invitation.accept(player);
                    }
                }
                case NO_PATH -> messages().send(sender, "admin.nothing-to-reset", "player", name);
                default -> messages().send(sender, "admin.failed");
            }
            return outcome;
        });
    }

    /** Turns an ability on or off for everybody. */
    public void setAbility(CommandSender sender, Ability ability, boolean on) {
        if (!ability.enabled()) {
            messages().send(sender, "admin.ability-off-in-file", "ability", ability.id());
            return;
        }
        try {
            configuration.setAbility(ability.id(), on);
            messages().send(sender, on ? "admin.ability-on" : "admin.ability-off", "ability", ability.id());
        } catch (IOException exception) {
            messages().send(sender, on ? "admin.ability-on" : "admin.ability-off", "ability", ability.id());
            messages().send(sender, "admin.failed");
            plugin.getLogger().log(Level.SEVERE, "The change of " + ability.id()
                    + " works now, but could not be written to config.yml", exception);
        }
        abilities.refreshAll();
        plugin.getLogger().info(actor(sender) + " turned " + ability.id() + (on ? " on" : " off"));
    }

    /** Loads the configuration again and applies it to everybody. With any mistake nothing changes. */
    public void reload(CommandSender sender) {
        List<Problem> problems = configuration.reload();
        if (problems.isEmpty()) {
            closeMenus.run();
            abilities.refreshAll();
            Configuration current = configuration.get();
            messages().send(sender, "admin.reloaded", "paths", current.paths().size(), "abilities",
                    current.abilities().size());
            return;
        }
        messages().send(sender, "admin.reload-failed", "count", problems.size());
        problems.stream().limit(SHOWN_PROBLEMS)
                .forEach(problem -> messages().send(sender, "admin.problem", "problem", problem));
        if (problems.size() > SHOWN_PROBLEMS) {
            messages().send(sender, "admin.problems-more", "count", problems.size() - SHOWN_PROBLEMS);
        }
    }
}
