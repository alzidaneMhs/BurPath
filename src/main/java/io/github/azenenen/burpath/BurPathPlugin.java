package io.github.azenenen.burpath;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.ability.EffectKeeper;
import io.github.azenenen.burpath.api.BurPathApi;
import io.github.azenenen.burpath.api.PathProfile;
import io.github.azenenen.burpath.command.AdminActions;
import io.github.azenenen.burpath.command.BurPathCommand;
import io.github.azenenen.burpath.config.ConfigurationLoader;
import io.github.azenenen.burpath.config.ConfigurationService;
import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.Problem;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.data.SqliteStorage;
import io.github.azenenen.burpath.data.Storage;
import io.github.azenenen.burpath.gui.MenuListener;
import io.github.azenenen.burpath.gui.Menus;
import io.github.azenenen.burpath.gui.Services;
import io.github.azenenen.burpath.integration.Integrations;
import io.github.azenenen.burpath.listener.AbilityListener;
import io.github.azenenen.burpath.listener.ConnectionListener;
import io.github.azenenen.burpath.listener.MeleeListener;
import io.github.azenenen.burpath.listener.PowerListener;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Announcer;
import io.github.azenenen.burpath.progression.FinalGlow;
import io.github.azenenen.burpath.progression.ProgressionService;
import io.github.azenenen.burpath.quest.QuestListener;
import io.github.azenenen.burpath.title.ChatTitles;
import io.github.azenenen.burpath.util.PaperPlatform;
import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.Stage;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Creates all parts of the plugin and connects them. */
public class BurPathPlugin extends JavaPlugin {

    /** How often the experience and quests of players who are online are saved. */
    private static final int SAVE_INTERVAL = 60 * 20;

    private Integrations integrations;
    private ConfigurationLoader loader;
    private ConfigurationService configuration;
    private PlayerDataService data;
    private AbilityService abilities;
    private ProgressionService progression;
    private MenuListener menuListener;
    /** Set after everything that needs it exists. */
    private Menus menus;

    /** For tests. */
    PlayerDataService data() {
        return data;
    }

    /** For tests. */
    Stage stage() {
        return abilities.powers().stage();
    }

    /** For tests. */
    AbilityService abilities() {
        return abilities;
    }

    /** For tests. */
    ConfigurationService configuration() {
        return configuration;
    }

    /** Tests replace what their server cannot do. */
    protected Platform createPlatform() {
        return new PaperPlatform(this);
    }

    @Override
    public void onLoad() {
        loader = new ConfigurationLoader(this, new Lookup(createPlatform()));
        loader.createFiles();
        integrations = new Integrations(this);
        integrations.load(loader);
    }

    @Override
    public void onEnable() {
        configuration = new ConfigurationService(this, loader);
        configuration.start();
        try {
            openStorage();
        } catch (SQLException | IOException exception) {
            getLogger().log(Level.SEVERE, "The player data cannot be opened. BurPath stays off so that nothing gets "
                    + "lost. The file was not changed.", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Platform platform = createPlatform();
        abilities = new AbilityService(this, configuration, data, new EffectKeeper(), platform);
        abilities.regions(integrations.regions());
        Announcer announcer = new Announcer(this, configuration, abilities.powers().stage());
        progression = new ProgressionService(configuration, data, announcer, getLogger());
        menuListener = new MenuListener(this, platform);
        ConnectionListener connections = new ConnectionListener(this, configuration, data, abilities, progression,
                announcer, player -> menus.select(player));
        AdminActions admin = new AdminActions(this, configuration, progression, abilities, menuListener::closeAll,
                connections::invite);
        menus = new Menus(new Services(getServer(), configuration, data, progression, abilities, integrations,
                admin));
        data.onChange(connections::onData);

        register(connections);
        register(menuListener);
        register(new AbilityListener(this, abilities));
        register(new PowerListener(abilities));
        register(new MeleeListener(getServer(), configuration, progression, platform,
                integrations::isEnchantmentRunning));
        register(new ChatTitles(configuration, data));
        QuestListener quests = new QuestListener(getServer(), progression, abilities);
        register(quests);
        PluginCommand command = getCommand("burpath");
        BurPathCommand executor = new BurPathCommand(getServer(), configuration, data, menus, admin);
        command.setExecutor(executor);
        command.setTabCompleter(executor);
        getServer().getServicesManager().register(BurPathApi.class, new Api(), this, ServicePriority.Normal);
        getServer().getScheduler().runTaskTimer(this, abilities::heartbeat, 1, 1);
        getServer().getScheduler().runTaskTimer(this, abilities.powers()::tick, 1, 1);
        getServer().getScheduler().runTaskTimer(this, quests::measure, 20, 20);
        getServer().getScheduler().runTaskTimer(this, new FinalGlow(getServer(), configuration, progression, abilities),
                FinalGlow.INTERVAL, FinalGlow.INTERVAL);
        getServer().getScheduler().runTaskTimer(this, data::saveGains, SAVE_INTERVAL, SAVE_INTERVAL);
        integrations.enable(configuration, data, progression);

        // Only after a plugin manager has enabled the plugin while the server was running.
        getServer().getOnlinePlayers().forEach(data::join);
        getLogger().info(configuration.get().paths().size() + " Paths and " + configuration.get().abilities().size()
                + " abilities are ready.");
    }

    private void register(Listener listener) {
        getServer().getPluginManager().registerEvents(listener, this);
    }

    private void openStorage() throws SQLException, IOException {
        List<Problem> problems = new ArrayList<>();
        Node settings = loader.startupFile("storage.yml", problems);
        String type = settings.text("type", "sqlite");
        if (!type.equalsIgnoreCase("sqlite")) {
            throw new IOException("storage.yml > type: \"" + type + "\" is not supported, only sqlite");
        }
        Path folder = getDataFolder().toPath().toAbsolutePath().normalize();
        Path file = folder.resolve(settings.text("file", "data/burpath.db")).normalize();
        if (!file.startsWith(folder)) {
            throw new IOException("storage.yml > file: must be inside " + folder);
        }
        int retry = Math.max(20, settings.ticks("retry-delay", 600));
        settings.reportUnknown();
        problems.forEach(problem -> getLogger().warning(problem.toString()));
        data = new PlayerDataService(this, createStorage(file), folder.resolve("logs"),
                () -> configuration.get().settings().progressionLog(), retry);
    }

    /** Tests replace it to let saving fail. */
    protected Storage createStorage(Path file) throws SQLException, IOException {
        return SqliteStorage.open(file);
    }

    @Override
    public void onDisable() {
        if (menuListener != null) {
            menuListener.closeAll();
        }
        if (abilities != null) {
            abilities.powers().clear();
            getServer().getOnlinePlayers().forEach(abilities::leave);
        }
        if (data != null) {
            data.saveGains();
            data.close();
        }
    }

    /** For other plugins. */
    private final class Api implements BurPathApi {

        @Override
        public Collection<String> paths() {
            return List.copyOf(configuration.get().paths().keySet());
        }

        @Override
        public Optional<PathProfile> profile(Player player) {
            return progression.path(player).map(path -> profile(player, path, progression.tier(player)));
        }

        private PathProfile profile(Player player, PathDefinition path, int tier) {
            return new PathProfile(player.getUniqueId(), path.id(), path.name(), tier,
                    Text.plain(path.title(tier).full()));
        }

        @Override
        public boolean hasAbility(Player player, String abilityId) {
            return progression.path(player).map(path -> configuration.get().unlocked(path.id(),
                    progression.tier(player)).stream().map(Ability::id).anyMatch(abilityId::equals)).orElse(false);
        }
    }
}
