package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityParser;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.path.PathDefinition.Title;
import io.github.azenenen.burpath.progression.Tier;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.quest.Quest;
import io.github.azenenen.burpath.quest.QuestParser;
import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.Appearance;
import io.github.azenenen.burpath.visual.PathLook;
import io.github.azenenen.burpath.visual.VisualParser;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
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
            "visuals.yml", "titles.yml", "quests.yml", "gui.yml", "messages.yml", "storage.yml", "integrations.yml");
    /**
     * SHA-256 of the files that earlier versions came with. Whoever still has one of them has never changed it, so it
     * can be replaced with the new one.
     */
    private static final Map<String, Set<String>> FORMER = Map.of(
            "abilities.yml", Set.of("10e6a5bab18147d0c7f37f4fdf916851b680e1bcff48dfe952e13b9a71d9bef8",
                    "72656eeb4bfe0ca6230e38d09636c8e292f57c0e5d35760b057d4be59c1c3419",
                    "e6681c56061416e795886b4cb8b5f36246367491b557ae6c8722fff39b9e6e2b",
                    "1eb9ccfca905074abbf56ae312708bef12286748b5f57fbbb7a41c6c61d0c14b",
                    "c27598b1f132fcd8e7e39d532b9c86863926196c6688440df801514dea500d77",
                    "9b355f91d3567cf87e8c969d6bc64c559ac997a60674c490ffbd21378218aa31",
                    "5807f8507522f1c31eb48491ebc457fca3815a984a2bce0d9db34de4392c3a3b",
                    "c0dbb6dfcedc8610335b452e5bd5e67b441935f81a79e6507e3178c66977b2d8",
                    "807c787cd9ca75d0c8b035d797d181fa0676983acc0678830d8bb57edefad9d2",
                    "5d3fdc335428d19a943ca507ac9b228dfd0058fbf35d63cdf098c79224512ee7",
                    "73fdcd7bf31857e17e04fc9ec86db611b545f512e5c7fcc76841d32e89c66221"),
            "tiers.yml", Set.of("2c53f1073cabf945e56d49c455c9fdb0356db5dfcf6e0c116322a66ef07109cf",
                    "f0cb1d5eda1a4d0efe6768a7a199b2cf7c21b02122d584ee89d0c309ea9d9290"),
            "config.yml", Set.of("c537d9be6a278c1c3da285b7f16765027beeeeea641526b7f05649eb1f4558b6",
                    "801152d8f0d766a2feebe4597e337c4164d263afc6b932d4a5b5ae86cafba1bd",
                    "94d967d80e44d27f0acfc7a26fe17dbd9ee0ea3dba4455c28c32c328e90193bd",
                    "1cf84af1b0a018df80982e89953b2274790d2dcc0640b95d6ef33ef24158f365",
                    "15a0f0a743eab1d6d8097dbe9d431a2cd83d6af8a5a4e8bbec5462b91f1adead"),
            "visuals.yml", Set.of("776d23334db2513c1092e73dbe1ad5fdabd8da48a11a35db119fc1e557ee73f4",
                    "605dc0b29607d1f4178b5f8a7457c7ab312d7563ab0cccba0080f0ea2d87a432",
                    "3f391f48635d9b2d8e0c59f0306682f1ff2eccea00b47aca6df3a7bdae61d5b6",
                    "093a47412819cccefcfdbffa3d89586adf6d1fff20edaa239079935e11d57e17",
                    "2ef9c05a039f0d595d11c1300fa2dbdc04b0c8ee6c1eb4e377857eb9d4934dc4"),
            "paths.yml", Set.of("b36acd254f290204a4ceec66c775e8a95c1233a12d0384ee673c39cd63e77e70",
                    "b1e655363a063d30faeded074aa02cfa2fc23f283172232e3c37bc8fd1205770",
                    "36966a15be886bb49234eac5ddd6eab4a22e351298f4e3d48ada0a855de4c2a8",
                    "36f3b4792baf9203b86a3529453b3aece9266c17697f3bed88c9e36ad9f6992d",
                    "f7d6914359efc46ac8f67980509eddfe84b1ddd74e12616c1eb80b7860da40a0",
                    "c384c9849b323e38f078b739bf4c40c2f5ba2f45cc50264e5473a657488e69b9"),
            "gui.yml", Set.of("48b8b8a986a5847f3111029ad6e90d36af59f28361f6ba92caf9e0f2e4e617b1",
                    "066092da34153dff1deda56af1750297d1efa69dafed0d0a5762ea8eeffbf367"),
            "messages.yml", Set.of("a51c18025cd91f34d901f762d6b3bf2cf9f367b9c994f1cd57e0fd62e9bae352",
                    "a2962f2174d5a43feef689dd64dbe539592f2c99272b9fd76a2eb6192b3cc227",
                    "990e8dbf4554e3d8f3350366b8dd6404ff96af9b7d2b361235088d111d70306a",
                    "bfd383a5fd183e0e9b55340e1b5a20f169ef4364e462c9c46d5f091aafc79cea",
                    "3b26b5014b4eb13e069350aae779d06f29c7df36bb024795f3aff928924da875",
                    "32f95c099f92252f0101c89205eaf4958e5cc232f7328cc4dc1bc8cecdd02875",
                    "0d26fc80a175a0dded17be337536a473e6b3e25d16f283b68d60afb4d18a4707",
                    "38742aa8ab09362d0a6c5b3e176e7e8fc967ff06fc88ff37533ec59bf09c79c9",
                    "05b077e6f87639a998decac276674a36337482011ab5de70901c6e6e95499025"),
            "integrations.yml", Set.of("250ebe517bb7201cff747932aad7c6386ea9f5a3430a6c246753320611dc3aef"));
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

    private enum LevelSource {
        PATH, MINECRAFT
    }

    private final JavaPlugin plugin;
    private final Lookup lookup;

    public ConfigurationLoader(JavaPlugin plugin, Lookup lookup) {
        this.plugin = plugin;
        this.lookup = lookup;
    }

    /** Creates the files that do not exist yet, and replaces those of an earlier version that nobody has changed. */
    public void createFiles() {
        for (String name : FILES) {
            Path file = plugin.getDataFolder().toPath().resolve(name);
            if (!Files.exists(file)) {
                plugin.saveResource(name, false);
            } else if (FORMER.containsKey(name) && FORMER.get(name).contains(hash(file))) {
                plugin.saveResource(name, true);
                plugin.getLogger().info(name + " is now the one of this version. It had never been changed.");
            }
        }
        YamlConfiguration included = included("abilities.yml");
        Set<String> paths = yaml("paths.yml").getKeys(false);
        List<String> missing = new ArrayList<>(included.getKeys(false));
        missing.removeAll(yaml("abilities.yml").getKeys(false));
        missing.removeIf(id -> !paths.contains(included.getString(id + ".path")));
        if (!missing.isEmpty()) {
            plugin.getLogger().info("abilities.yml was changed on this server, so it stays as it is. It does not have "
                    + String.join(", ", missing) + ". docs/CONFIGURATION.md explains how to get them.");
        }
    }

    private YamlConfiguration yaml(String name) {
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name));
    }

    /** The SHA-256 of a text file, whatever its line endings are. */
    private static String hash(Path file) {
        try {
            byte[] text = Files.readString(file).replace("\r", "").getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text));
        } catch (IOException exception) {
            // Reading it as a configuration will fail as well and be reported.
            return "";
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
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
        Node visuals = new Node(file("visuals.yml", problems), "visuals.yml", "", problems);
        VisualParser looks = new VisualParser(lookup);
        Map<String, PathDefinition> paths = paths(visuals.child("paths"), looks, problems);
        Map<String, Ability> abilities = abilities(paths.keySet(), problems);
        // Files that were changed on the server may lack some of them. That is not a mistake.
        Set<String> known = new HashSet<>(included("abilities.yml").getKeys(false));
        known.addAll(abilities.keySet());
        Map<String, Appearance> appearances = looks.abilities(visuals.child("abilities"), known);
        visuals.reportUnknown();
        for (String id : disabled) {
            // An ability that was left out because of a mistake has been reported already.
            if (!abilities.containsKey(id) && problems.stream().noneMatch(problem -> problem.path().startsWith(id))) {
                problems.add(new Problem("config.yml", "abilities.disabled", "\"" + id + "\" is not an ability"));
            }
        }
        Map<String, Map<Integer, Quest>> quests = quests(paths.keySet(), problems);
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
        return new Result(new Configuration(settings, disabled, tiers, paths, abilities,
                appearances, quests, messages, filler,
                icons), List.copyOf(problems));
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
        boolean exact = root.option("level-rule", LevelRule.class, LevelRule.AT_LEAST) == LevelRule.EXACT;
        boolean consume = root.flag("consume-levels", false);
        boolean path = root.option("level-source", LevelSource.class, LevelSource.PATH) == LevelSource.PATH;
        if (path && (exact || consume)) {
            // Files of earlier versions do not have the setting yet, and mean the levels of Minecraft.
            path = false;
            if (root.keys().contains("level-source")) {
                root.problem(exact ? "level-rule" : "consume-levels",
                        "only works with \"level-source: minecraft\", because levels of the Path are never lost");
            }
        }
        TierTable table = new TierTable(root.whole("max-tier", TierTable.HIGHEST, 1, TierTable.HIGHEST), path, exact,
                consume, root.flag("quests", true), root.flag("require-confirmation", true), List.copyOf(tiers));
        root.reportUnknown();
        return table;
    }

    private Map<String, Map<Integer, Quest>> quests(Set<String> paths, List<Problem> problems) {
        Node root = new Node(file("quests.yml", problems), "quests.yml", "", problems);
        QuestParser parser = new QuestParser(lookup);
        Map<String, Map<Integer, Quest>> quests = new HashMap<>();
        // Quests of other Paths do no harm. A server that has removed a Path still gets the whole file.
        for (String id : paths) {
            quests.put(id, parser.parse(root.child(id), problems));
        }
        return quests;
    }

    private Map<String, PathDefinition> paths(Node visuals, VisualParser parser, List<Problem> problems) {
        Node root = new Node(file("paths.yml", problems), "paths.yml", "", problems);
        Node titles = new Node(file("titles.yml", problems), "titles.yml", "", problems);
        YamlConfiguration included = included("paths.yml");
        Map<String, PathDefinition> paths = new LinkedHashMap<>();
        Set<String> known = new HashSet<>(included.getKeys(false));
        known.addAll(root.keys());
        Map<String, PathLook> looks = parser.paths(visuals, known);
        for (String id : root.keys()) {
            Node node = root.child(id);
            if (!ID.matcher(id).matches()) {
                root.problem(id, "may only have small letters, digits, _ and -");
                continue;
            }
            String name = node.requiredText("name");
            TextColor color = Lookup.color(node.text("color", "#FFFFFF"));
            if (color == null) {
                node.problem("color", "must look like '#FFB627'");
                color = NamedTextColor.WHITE;
            }
            NamespacedKey model = node.has("item-model")
                    ? node.find("item-model", NamespacedKey::fromString, "a model such as mypack:sun") : null;
            Material icon = item(node, "icon", Material.PAPER);
            paths.put(id, new PathDefinition(id, name, color, icon, model,
                    tierIcons(node, included.getStringList(id + ".tier-icons"), icon), node.text("theme", ""),
                    // Files of earlier versions do not have these two.
                    node.text("strongest", included.getString(id + ".strongest", "")),
                    node.text("style", included.getString(id + ".style", "")), node.text("description", ""),
                    node.has("particle") ? node.find("particle", lookup::particle,
                            "a particle without further settings") : null,
                    node.number("melee-multiplier", 1, 0, 10), node.flag("selectable", true),
                    looks.getOrDefault(id, PathLook.NONE), titles(titles.child(id), name, color)));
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
