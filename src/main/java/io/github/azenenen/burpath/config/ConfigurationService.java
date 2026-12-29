package io.github.azenenen.burpath.config;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Holds the configuration that is used right now. */
public final class ConfigurationService implements Supplier<Configuration> {

    private static final String DISABLED = "abilities.disabled";

    private final ConfigurationLoader loader;
    private final Logger logger;
    private final File settingsFile;
    /** Also read by the chat, which runs on other threads. */
    private volatile Configuration current;

    public ConfigurationService(JavaPlugin plugin, ConfigurationLoader loader) {
        this.loader = loader;
        this.logger = plugin.getLogger();
        this.settingsFile = new File(plugin.getDataFolder(), "config.yml");
    }

    @Override
    public Configuration get() {
        return current;
    }

    /** Loads everything when the server starts. Mistakes are only logged, so that the rest still works. */
    public void start() {
        loader.createFiles();
        ConfigurationLoader.Result result = loader.load();
        log(result.problems());
        current = result.configuration();
    }

    /**
     * Loads everything again. With any mistake the running configuration stays.
     *
     * @return the mistakes
     */
    public List<Problem> reload() {
        loader.createFiles();
        ConfigurationLoader.Result result = loader.load();
        if (result.problems().isEmpty()) {
            current = result.configuration();
        } else {
            log(result.problems());
        }
        return result.problems();
    }

    private void log(List<Problem> problems) {
        problems.forEach(problem -> logger.warning(problem.toString()));
    }

    /**
     * Turns an ability on or off for everybody, right away and also if other files have mistakes, and writes that
     * to config.yml.
     *
     * @throws IOException if it could not be written, so that it only lasts until the next reload
     */
    public void setAbility(String id, boolean on) throws IOException {
        Set<String> disabled = new TreeSet<>(current.disabled());
        if (on) {
            disabled.remove(id);
        } else {
            disabled.add(id);
        }
        current = current.withDisabled(Set.copyOf(disabled));
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(settingsFile);
        } catch (InvalidConfigurationException exception) {
            throw new IOException(exception);
        }
        yaml.set(DISABLED, List.copyOf(disabled));
        yaml.save(settingsFile);
    }
}
