package io.github.azenenen.burpath.integration;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.util.Text;
import java.util.Locale;
import java.util.function.Supplier;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** The placeholders that start with {@code %burpath_}. Only load this class if PlaceholderAPI is installed. */
final class PlaceholderHook extends PlaceholderExpansion {

    /** What most scoreboard and tab list plugins understand. */
    private static final LegacyComponentSerializer COLORS = LegacyComponentSerializer.builder().character('§')
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private final String version;
    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;

    PlaceholderHook(String version, Supplier<Configuration> configuration, PlayerDataService data) {
        this.version = version;
        this.configuration = configuration;
        this.data = data;
    }

    @Override
    public String getIdentifier() {
        return "burpath";
    }

    @Override
    public String getAuthor() {
        return "azenenen";
    }

    @Override
    public String getVersion() {
        return version;
    }

    /** Stay registered when PlaceholderAPI is reloaded. */
    @Override
    public boolean persist() {
        return true;
    }

    /** Everything is empty without a Path, and {@code null} for unknown placeholders. */
    @Override
    public String onRequest(OfflinePlayer offline, String name) {
        Configuration current = configuration.get();
        PlayerData saved = offline == null ? null : data.get(offline.getUniqueId()).orElse(null);
        PathDefinition path = saved == null || !saved.hasPath() ? null : current.paths().get(saved.path());
        int tier = path == null ? 0 : current.tiers().effective(saved.tier());
        boolean last = tier >= current.tiers().maxTier();
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "path" -> path == null ? "" : path.name();
            case "path_colored" -> path == null ? "" : colored(path.displayName());
            case "path_id" -> path == null ? "" : path.id();
            case "tier" -> path == null ? "" : String.valueOf(tier);
            case "title" -> path == null ? "" : Text.plain(path.title(tier).full());
            case "title_colored" -> path == null ? "" : colored(path.title(tier).full());
            case "title_short" -> path == null ? "" : Text.plain(path.title(tier).brief());
            case "title_short_colored" -> path == null ? "" : colored(path.title(tier).brief());
            case "next_level" -> path == null || last ? "" : String.valueOf(current.tiers().tier(tier + 1).level());
            case "levels_missing" -> path == null || last || !(offline instanceof Player player) ? ""
                    : String.valueOf(Math.max(0, current.tiers().tier(tier + 1).level() - player.getLevel()));
            default -> null;
        };
    }

    private static String colored(Component text) {
        return COLORS.serialize(text);
    }
}
