package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityParser;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.path.PathDefinition.Title;
import io.github.azenenen.burpath.progression.Tier;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Text;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Reads all files and collects every mistake. What is left can always be used. */
public final class ConfigurationLoader {

    private static final List<String> FILES = List.of("config.yml", "tiers.yml", "paths.yml", "abilities.yml",
            "titles.yml", "gui.yml", "messages.yml", "storage.yml", "integrations.yml");
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");
    /** As many as fit into the selection menu. */
    private static final int MOST_PATHS = 28;
    /** Settings of gui.yml that have no use any more. Files that still have them are fine. */
    private static final List<String> OLD_ICONS = List.of("tier-reached", "tier-current", "tier-locked");

    /** @param problems empty if everything is fine */
    public record Result(Configuration configuration, List<Problem> problems) {
    }

    private enum LevelRule {
        AT_LEAST, EXACT
    }

    private final JavaPlugin plugin;
    private final Lookup lookup;

    public ConfigurationLoader(JavaPlugin plugin, Lookup lookup) {
        this.plugin = plugin;
        this.lookup = lookup;
    }

    /** Creates the files that do not exist yet. */
    public void createFiles() {
        for (String name : FILES) {
            if (!new File(plugin.getDataFolder(), name).exists()) {
                plugin.saveResource(name, false);
            }
        }
    }

    private YamlConfiguration included(String name) {
        try (InputStream stream = plugin.getResource(name)) {
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** Reads a file. If that is impossible, the one in the plugin is used, and the file stays as it is. */
    private YamlConfiguration file(String name, List<Problem> problems) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(new File(plugin.getDataFolder(), name));
            return yaml;
        } catch (IOException | InvalidConfigurationException exception) {
            problems.add(new Problem(name, "", "cannot be read: " + exception.getMessage()));
            return included(name);
        }
    }

    /** Settings that are missing in the file are taken from the one in the plugin. */
    private Node withDefaults(String name, List<Problem> problems) {
        YamlConfiguration yaml = file(name, problems);
        yaml.setDefaults(included(name));
        return new Node(yaml, name, "", problems);
    }

    /** For files that are only read when the server starts. */
    public Node startupFile(String name, List<Problem> problems) {
        return withDefaults(name, problems);
    }

    public Result load() {
        List<Problem> problems = new ArrayList<>();
        Node general = withDefaults("config.yml", problems);
        Settings settings = Settings.read(general, lookup);
        Set<String> disabled = Set.copyOf(general.child("abilities").texts("disabled"));
        TierTable tiers = tiers(withDefaults("tiers.yml", problems));
        Map<String, PathDefinition> paths = paths(problems);
        Map<String, Ability> abilities = abilities(paths.keySet(), problems);
        for (String id : disabled) {
            // An ability that was left out because of a mistake has been reported already.
            if (!abilities.containsKey(id) && problems.stream().noneMatch(problem -> problem.path().startsWith(id))) {
                problems.add(new Problem("config.yml", "abilities.disabled", "\"" + id + "\" is not an ability"));
            }
        }
        Messages messages = Messages.read(file("messages.yml", problems), included("messages.yml"), problems);
        Node gui = withDefaults("gui.yml", problems);
        Material filler = item(gui, "filler", Material.AIR);
        Node iconNode = gui.child("icons");
        Map<GuiIcon, Material> icons = new EnumMap<>(GuiIcon.class);
        for (GuiIcon icon : GuiIcon.values()) {
            icons.put(icon, item(iconNode, icon.key(), Material.PAPER));
        }
        OLD_ICONS.forEach(iconNode::has);
        iconNode.reportUnknown();
        gui.reportUnknown();
        return new Result(new Configuration(settings, disabled, tiers, paths, abilities, messages, filler,
                icons),
                List.copyOf(problems));
    }

    private Material item(Node node, String key, Material fallback) {
        Material material = node.find(key, lookup::item, "an item");
        return material == null ? fallback : material;
    }

    private static TierTable tiers(Node root) {
        List<Tier> tiers = new ArrayList<>();
        Node all = root.child("tiers");
        for (int number = 1; number <= TierTable.HIGHEST; number++) {
            Node node = all.child(String.valueOf(number));
            Tier tier = new Tier(number, node.whole("level", 0, 0, 1_000_000), node.number("max-health", 0, 0, 1000),
                    node.number("mining-speed", 0, 0, 10), node.whole("speed", 0, 0, 10),
                    node.number("melee-damage", 0, 0, 1000));
            if (!tiers.isEmpty() && tier.level() < tiers.getLast().level()) {
                node.problem("level", "must not be lower than the one of the Tier before");
            }
            tiers.add(tier);
            node.reportUnknown();
        }
        all.reportUnknown();
        TierTable table = new TierTable(root.whole("max-tier", TierTable.HIGHEST, 1, TierTable.HIGHEST),
                root.option("level-rule", LevelRule.class, LevelRule.AT_LEAST) == LevelRule.EXACT,
                root.flag("consume-levels", false), root.flag("require-confirmation", true), List.copyOf(tiers));
        root.reportUnknown();
        return table;
    }

    private Map<String, PathDefinition> paths(List<Problem> problems) {
        Node root = new Node(file("paths.yml", problems), "paths.yml", "", problems);
        Node titles = new Node(file("titles.yml", problems), "titles.yml", "", problems);
        YamlConfiguration included = included("paths.yml");
        Map<String, PathDefinition> paths = new LinkedHashMap<>();
        for (String id : root.keys()) {
            Node node = root.child(id);
            if (!ID.matcher(id).matches()) {
                root.problem(id, "may only have small letters, digits, _ and -");
                continue;
            }
            String name = node.requiredText("name");
            TextColor color = TextColor.fromHexString(node.text("color", "#FFFFFF"));
            if (color == null) {
                node.problem("color", "must look like '#FFB627'");
                color = NamedTextColor.WHITE;
            }
            NamespacedKey model = node.has("item-model")
                    ? node.find("item-model", NamespacedKey::fromString, "a model such as mypack:sun") : null;
            Material icon = item(node, "icon", Material.PAPER);
            paths.put(id, new PathDefinition(id, name, color, icon, model,
                    tierIcons(node, included.getStringList(id + ".tier-icons"), icon), node.text("theme", ""), node.text("description", ""),
                    node.has("particle") ? node.find("particle", lookup::particle,
                            "a particle without further settings") : null,
                    node.number("melee-multiplier", 1, 0, 10), node.flag("selectable", true),
                    titles(titles.child(id), name, color)));
            node.reportUnknown();
        }
        titles.reportUnknown();
        if (paths.isEmpty()) {
            root.problem("", "has no Paths");
        }
        if (paths.values().stream().filter(PathDefinition::selectable).count() > MOST_PATHS) {
            root.problem("", "can have at most " + MOST_PATHS + " selectable Paths");
        }
        return paths;
    }

    /**
     * One item for every Tier.
     *
     * @param included used if the setting is missing, as it is in files of earlier versions
     * @param icon     used for the rest
     */
    private List<Material> tierIcons(Node node, List<String> included, Material icon) {
        boolean own = node.has("tier-icons");
        List<String> names = own ? node.texts("tier-icons") : included;
        if (own && names.size() != TierTable.HIGHEST + 1) {
            node.problem("tier-icons", "needs " + (TierTable.HIGHEST + 1) + " items, one for every Tier from 0 to "
                    + TierTable.HIGHEST);
        }
        List<Material> icons = new ArrayList<>();
        for (int tier = 0; tier <= TierTable.HIGHEST; tier++) {
            Material found = tier < names.size() ? lookup.item(names.get(tier)) : icon;
            if (found == null) {
                node.problem("tier-icons", "\"" + names.get(tier) + "\" is not an item");
            }
            icons.add(found == null ? icon : found);
        }
        return List.copyOf(icons);
    }

    private static List<Title> titles(Node node, String pathName, TextColor color) {
        List<Title> titles = new ArrayList<>();
        for (int tier = 0; tier <= TierTable.HIGHEST; tier++) {
            String key = String.valueOf(tier);
            Node entry = node.child(key);
            String full = entry.text("full", null);
            if (full == null) {
                node.problem(key, "needs a full title");
                full = pathName;
            }
            Title title = new Title(Text.MINI.deserialize(full).colorIfAbsent(color),
                    Text.MINI.deserialize(entry.text("short", full)).colorIfAbsent(color));
            if (tier >= 4 && !(isBeyonder(title.full()) && isBeyonder(title.brief()))) {
                node.problem(key, "must contain the word Beyonder, in the full and the short title");
            }
            titles.add(title);
            entry.reportUnknown();
        }
        node.reportUnknown();
        return List.copyOf(titles);
    }

    private static boolean isBeyonder(Component title) {
        return Text.plain(title).contains("Beyonder");
    }

    /** Abilities with mistakes are left out. */
    private Map<String, Ability> abilities(Set<String> paths, List<Problem> problems) {
        Node root = new Node(file("abilities.yml", problems), "abilities.yml", "", problems);
        AbilityParser parser = new AbilityParser(lookup);
        Map<String, Ability> abilities = new LinkedHashMap<>();
        for (String id : root.keys()) {
            int before = problems.size();
            if (!ID.matcher(id).matches()) {
                root.problem(id, "may only have small letters, digits, _ and -");
                continue;
            }
            Node node = root.child(id);
            Ability ability = parser.parse(id, node);
            if (!ability.path().isEmpty() && !paths.contains(ability.path())) {
                node.problem("path", "\"" + ability.path() + "\" is not in paths.yml");
            }
            for (String replaced : ability.replaces()) {
                if (!root.keys().contains(replaced) || replaced.equals(id)) {
                    node.problem("replaces", "\"" + replaced + "\" is not another ability");
                }
            }
            if (problems.size() == before) {
                abilities.put(id, ability);
            }
        }
        return abilities;
    }
}
