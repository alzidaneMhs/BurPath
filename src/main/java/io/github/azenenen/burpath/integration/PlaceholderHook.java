package io.github.azenenen.burpath.integration;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Experience;
import io.github.azenenen.burpath.quest.Quest;
import io.github.azenenen.burpath.util.Text;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
    private volatile Written written;

    /**
     * Texts that are the same for everybody at a Tier. Scoreboards ask for them many times per second, and writing them
     * takes much longer than anything else here.
     *
     * @param source they are out of date with any other one
     */
    private record Written(Configuration source, Map<Key, String> texts) {
    }

    private record Key(String path, int tier, String name) {
    }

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
        Quest quest = path == null ? null : current.nextQuest(saved).orElse(null);
        String wanted = name.toLowerCase(Locale.ROOT);
        return switch (wanted) {
            case "path" -> path == null ? "" : path.name();
            case "path_colored", "title", "title_colored", "title_short", "title_short_colored" ->
                    path == null ? "" : written(current, path, tier, wanted);
            case "path_id" -> path == null ? "" : path.id();
            case "tier" -> path == null ? "" : String.valueOf(tier);
            case "next_level" -> path == null || last ? "" : String.valueOf(current.tiers().tier(tier + 1).level());
            case "levels_missing" -> path == null || last || !(offline instanceof Player player) ? ""
                    : String.valueOf(Math.max(0, current.tiers().tier(tier + 1).level()
                            - (current.tiers().pathLevels() ? pathLevel(saved) : player.getLevel())));
            case "level" -> path == null ? "" : String.valueOf(pathLevel(saved));
            case "quest" -> quest == null ? "" : quest.text();
            case "quest_done" -> quest == null ? "" : String.valueOf(Math.min(saved.quest(), quest.amount()));
            case "quest_amount" -> quest == null ? "" : String.valueOf(quest.amount());
            default -> null;
        };
    }

    /** Some plugins ask from other threads. At worst, a text is then written twice. */
    private String written(Configuration current, PathDefinition path, int tier, String name) {
        Written known = written;
        if (known == null || known.source() != current) {
            known = new Written(current, new ConcurrentHashMap<>());
            written = known;
        }
        return known.texts().computeIfAbsent(new Key(path.id(), tier, name), key -> switch (name) {
            case "path_colored" -> colored(path.displayName());
            case "title" -> Text.plain(path.title(tier).full());
            case "title_colored" -> colored(path.title(tier).full());
            case "title_short" -> Text.plain(path.title(tier).brief());
            default -> colored(path.title(tier).brief());
        });
    }

    private static int pathLevel(PlayerData saved) {
        return Experience.level(saved.points());
    }

    private static String colored(Component text) {
        return COLORS.serialize(text);
    }
}
