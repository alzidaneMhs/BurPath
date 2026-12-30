package io.github.azenenen.burpath.integration;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.ConfigurationLoader;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.Problem;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

/** Finds other plugins and connects to them. If that fails, only the connection is missing. */
public final class Integrations {

    public enum Status {
        CONNECTED, DETECTED, MISSING, DISABLED, INCOMPATIBLE;

        /** The text in messages.yml. */
        public String message() {
            return "integration." + name().toLowerCase(Locale.ROOT);
        }
    }

    private interface Connection {
        /** Returns {@code false} if the installed version does not fit. */
        boolean connect();
    }

    private final JavaPlugin plugin;
    private final Map<String, Status> statuses = new LinkedHashMap<>();
    private final List<Problem> problems = new ArrayList<>();
    private Node settings;
    private BooleanSupplier enchantmentRunning = () -> false;
    private RegionGuard regions = RegionGuard.NONE;

    public Integrations(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Reads integrations.yml and does what must happen before any plugin is enabled. */
    public void load(ConfigurationLoader loader) {
        settings = loader.startupFile("integrations.yml", problems);
        connect("WorldGuard", () -> {
            regions = WorldGuardHook.register();
            return true;
        });
    }

    /** Connects to the plugins that are enabled by now. */
    public void enable(Supplier<Configuration> configuration, PlayerDataService data,
                       ProgressionService progression) {
        connect("BurCore", () -> BurCoreHook.connect(plugin, progression));
        connect("BurEnchant", () -> {
            BooleanSupplier running = BurEnchantHook.connect(plugin.getServer());
            enchantmentRunning = running == null ? enchantmentRunning : running;
            return running != null;
        });
        // Its weapons work with BurPath as they are, so there is nothing to connect.
        connect("Akashic", null);
        connect("PlaceholderAPI", () -> new PlaceholderHook(plugin.getPluginMeta().getVersion(), configuration, data)
                .register());
        settings.reportUnknown();
        problems.forEach(problem -> plugin.getLogger().warning(problem.toString()));
        statuses.forEach((name, status) -> {
            if (status != Status.MISSING) {
                plugin.getLogger().info(name + ": " + status.name().toLowerCase(Locale.ROOT));
            }
        });
    }

    private void connect(String name, Connection connection) {
        statuses.put(name, status(name, connection));
    }

    private Status status(String name, Connection connection) {
        if (!settings.child(name.toLowerCase(Locale.ROOT)).flag("enabled", true)) {
            return Status.DISABLED;
        }
        if (plugin.getServer().getPluginManager().getPlugin(name) == null) {
            return Status.MISSING;
        }
        if (connection == null) {
            return Status.DETECTED;
        }
        try {
            return connection.connect() ? Status.CONNECTED : Status.INCOMPATIBLE;
        } catch (LinkageError | RuntimeException error) {
            plugin.getLogger().log(Level.WARNING, "Could not connect to " + name + ". BurPath works without it.",
                    error);
            return Status.INCOMPATIBLE;
        }
    }

    public Map<String, Status> statuses() {
        return Map.copyOf(statuses);
    }

    /** Whether an enchantment of BurEnchant is causing what happens right now. */
    public boolean isEnchantmentRunning() {
        return enchantmentRunning.getAsBoolean();
    }

    public RegionGuard regions() {
        return regions;
    }
}
