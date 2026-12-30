package io.github.azenenen.burpath.listener;

import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.progression.Announcer;
import io.github.azenenen.burpath.progression.Outcome;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Loads players, asks new ones for their Path and tells the others when they can advance. */
public final class ConnectionListener implements Listener {

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;
    private final AbilityService abilities;
    private final ProgressionService progression;
    private final Announcer announcer;
    private final Consumer<Player> selection;
    /** Players whose data has been loaded since they joined. */
    private final Set<UUID> welcomed = new HashSet<>();

    /** @param selection opens the Path selection */
    public ConnectionListener(JavaPlugin plugin, Supplier<Configuration> configuration, PlayerDataService data,
                              AbilityService abilities, ProgressionService progression, Announcer announcer,
                              Consumer<Player> selection) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.data = data;
        this.abilities = abilities;
        this.progression = progression;
        this.announcer = announcer;
        this.selection = selection;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onConnect(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            data.preload(event.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onJoin(PlayerJoinEvent event) {
        data.join(event.getPlayer());
    }

    /** Late, so that other plugins still see the player as they were. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        welcomed.remove(player.getUniqueId());
        abilities.leave(player);
        data.quit(player);
    }

    /** Called when the data of an online player was loaded or has changed. */
    public void onData(Player player) {
        abilities.refresh(player);
        progression.startCounting(player);
        if (!welcomed.add(player.getUniqueId())) {
            return;
        }
        boolean hasPath = data.get(player.getUniqueId()).map(PlayerData::hasPath).orElse(false);
        if (hasPath && progression.path(player).isEmpty()) {
            plugin.getLogger().warning(player.getName() + " has the Path \""
                    + data.get(player.getUniqueId()).orElseThrow().path()
                    + "\", which is not in paths.yml. It stays saved, but gives nothing.");
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (!hasPath) {
                invite(player);
            } else if (progression.check(player) == Outcome.DONE) {
                announcer.available(player, progression.tier(player) + 1);
            }
        }, Math.max(1, configuration.get().settings().openDelay()));
    }

    /** Introduces the Paths to a player who has none, and opens the selection. */
    public void invite(Player player) {
        boolean stillWithout = data.get(player.getUniqueId()).map(saved -> !saved.hasPath()).orElse(false);
        if (!stillWithout || !player.hasPermission("burpath.use")) {
            return;
        }
        Messages messages = configuration.get().messages();
        messages.send(player, "introduction");
        messages.send(player, "how-to-choose");
        // Do not close what the player is looking at, for example the menu of another plugin.
        InventoryType open = player.getOpenInventory().getType();
        if (configuration.get().settings().openOnJoin() && !player.isDead()
                && (open == InventoryType.CRAFTING || open == InventoryType.CREATIVE)) {
            selection.accept(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLevel(PlayerLevelChangeEvent event) {
        Player player = event.getPlayer();
        if (configuration.get().tiers().pathLevels() || progression.check(player) != Outcome.DONE) {
            return;
        }
        int next = progression.tier(player) + 1;
        var tiers = configuration.get().tiers();
        // Only when the level is reached, not with every further one.
        if (!tiers.levelFits(event.getOldLevel(), tiers.tier(next).level())) {
            announcer.available(player, next);
        }
    }
}
