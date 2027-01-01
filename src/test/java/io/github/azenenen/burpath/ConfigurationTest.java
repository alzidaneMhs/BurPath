package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.GuiIcon;
import io.github.azenenen.burpath.path.PathDefinition;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ConfigurationTest extends PluginTestBase {

    @Test
    void theIncludedFilesHaveNoMistakes() {
        assertEquals(List.of(), plugin.configuration().reload());
        assertEquals(Set.of("sun", "tide", "echo", "end", "nether", "wild", "stone", "storm", "frost", "void"),
                configuration().paths().keySet());
    }

    @Test
    void everyPathGetsSomethingNewAtEveryTier() {
        Configuration configuration = configuration();
        for (PathDefinition path : configuration.paths().values()) {
            for (int tier = 0; tier <= 5; tier++) {
                List<Ability> added = configuration.addedAt(path.id(), tier);
                assertFalse(added.isEmpty(), path.id() + " " + tier);
                assertTrue(configuration.unlocked(path.id(), tier).containsAll(added), path.id() + " " + tier);
            }
            for (int tier = 4; tier <= 5; tier++) {
                assertTrue(plain(path.title(tier).full()).contains("Beyonder"));
                assertTrue(plain(path.title(tier).brief()).contains("Beyonder"));
            }
        }
    }

    @Test
    void replacedAbilitiesAreWeakerOnesOfTheSamePath() {
        for (Ability ability : configuration().abilities().values()) {
            for (String id : ability.replaces()) {
                Ability replaced = configuration().abilities().get(id);
                assertEquals(ability.path(), replaced.path(), ability.id());
                assertTrue(replaced.tier() < ability.tier(), ability.id());
            }
        }
    }

    @Test
    void descriptionsAreComplete() {
        for (Ability ability : configuration().abilities().values()) {
            assertFalse(ability.description().isBlank(), ability.id());
            assertFalse(ability.description().contains("%amount"), ability.id() + ": " + ability.description());
        }
        assertEquals("Fire and lava hurt 25% less.",
                configuration().abilities().get("sun-ember-skin").description());
        assertEquals("Ice holds you 20% shorter, and freezing hurts 50% less.",
                configuration().abilities().get("sun-thaw").description());
    }

    /** Every mistake is found and named, and nothing of the new configuration is used. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "tiers.yml     | level: 200              | level: 5             | tiers.2.level",
        "tiers.yml     | level: 200              | level: many          | tiers.2.level",
        "tiers.yml     | max-health: 5           | max-health: -5       | tiers.4.max-health",
        "tiers.yml     | max-tier: 5             | max-tier: 9          | max-tier",
        "tiers.yml     | level-rule: at-least    | level-rule: maybe    | level-rule",
        "tiers.yml     | consume-levels: false   | consume-level: false | consume-level",
        "tiers.yml     | consume-levels: false   | consume-levels: true | consume-levels",
        "tiers.yml     | level-rule: at-least    | level-rule: exact    | level-rule",
        "tiers.yml     | level-source: path      | level-source: orbs   | level-source",
        "quests.yml    | targets: [blaze]        | targets: [blazes]    | sun.3.targets",
        "quests.yml    | targets: [glowstone]    | target: [glowstone]  | sun.2.targets",
        "quests.yml    | {type: kill, text: Defeat %amount% blazes | {type: hug, text: Hug blazes | sun.3.type",
        "quests.yml    | amount: 40, targets: [blaze] | amount: 0, targets: [blaze] | sun.3.amount",
        "quests.yml    | biomes: ['#minecraft:is_savanna' | biome: ['#minecraft:is_savanna' | sun.4.conditions",
        "abilities.yml | cooldown: 45s           | interval: 45s        | sun-solar-flare.cooldown",
        "paths.yml     | icon: SUNFLOWER         | icon: SUN            | sun.icon",
        "paths.yml     | [TORCH,                 | [TORCHES,            | sun.tier-icons",
        "paths.yml     | [TORCH,                 | [                    | sun.tier-icons",
        "paths.yml     | color: '#FFB627'        | color: yellowish     | sun.color",
        "paths.yml     | name: Path of the Sun   | title: Sun           | sun.name",
        "titles.yml    | Solar Beyonder, short   | Solar Lord, short    | sun.4",
        "titles.yml    | short: Riftbound Beyonder | short: Riftbound   | end.4",
        "abilities.yml | path: sun               | path: moon           | sun-ember-skin.path",
        "abilities.yml | type: damage-reduction  | type: laser          | sun-ember-skin.effects",
        "abilities.yml | campfire]               | campfires]           | damage-types",
        "abilities.yml | amount: 0.25            | amount: 25           | sun-ember-skin.effects",
        "abilities.yml | interval: 12s           | interval: soon       | sun-radiant-pulse.interval",
        "abilities.yml | trigger: targeted       | trigger: bored       | echo-sixth-sense.trigger",
        "abilities.yml | replaces: [sun-ash-ward] | replaces: [ash]     | sun-flameborn.replaces",
        "abilities.yml | radius: 7               | radius: 700          | sun-solar-flare.effects",
        "abilities.yml | wave: SNOWFLAKE         | wave: SNOWFLAKES     | frost-absolute-winter.effects",
        "abilities.yml | wave: '#FFB627'         | wave: '#FFB6'        | sun-eternal-dawn.effects",
        "abilities.yml | players: all            | players: some        | sun-solar-flare.effects",
        "abilities.yml | creatures: none         | creatures: cows      | sun-eternal-dawn.effects",
        "abilities.yml | damage-type: sonic-boom | damage-type: generic | echo-resounding-blow.effects",
        "abilities.yml | every: 3                | every: 0             | storm-static-charge.every",
        "abilities.yml | hold-look: ice          | hold-look: glass     | frost-frost-nova.effects",
        "abilities.yml | delay: 1s               | delays: 1s           | tide-breaker.effects",
        "abilities.yml | sneaking: true          | sneaks: true         | tide-breaker.effects",
        "abilities.yml | drowning: 2             | drowning: much       | tide-breaker.effects",
        "abilities.yml | radius: 10              | radius: 40           | echo-sixth-sense-ores.effects",
        "abilities.yml | nether_quartz_ore       | nether_quarts_ore    | echo-sixth-sense-ores.effects",
        "abilities.yml | {block: soul_fire       | {block: blue_fire    | nether-purgatory.effects",
        "abilities.yml | duration: 10s           | time: 10s            | wild-primordial-bloom.effects",
        "abilities.yml | in-water: true          | environments: [hell] | tide-king-of-the-sea.conditions",
        "abilities.yml | reach: 12               | reach: 100           | end-backstep.effects",
        "abilities.yml | trigger: backstab       | trigger: frontstab   | end-blind-spot.trigger",
        "abilities.yml | if-target-has: [darkness, blindness] | if-target-has: [dark] | void-nightstalker.effects",
        "abilities.yml | trigger: fatal          | trigger: death       | stone-unbroken.trigger",
        "config.yml    | delay: 2s               | delay: x             | selection.delay",
        "config.yml    | disabled: []            | disabled: [nothing]  | abilities.disabled",
        "config.yml    | creatures: all          | creatures: cows      | balance.creatures",
        "config.yml    | chat-style: short       | chat-style: loud     | titles.chat-style",
        "config.yml    | sounds: true            | sounds: perhaps      | presentation.sounds",
        "gui.yml       | confirm: LIME_CONCRETE  | confirm: LIME        | icons.confirm",
        "messages.yml  | pending: '              | pendin: '            | pendin",
    })
    void mistakesAreReportedAndNothingChanges(String file, String from, String to, String place) throws Exception {
        Configuration before = configuration();
        change(file, from, to);
        console("burpath admin reload");
        assertSame(before, configuration());
        assertTrue(warnings.stream().anyMatch(line -> line.contains(file) && line.contains(place)),
                () -> place + " is not in " + warnings);
    }

    @Test
    void unreadableFilesAreNotOverwritten() throws Exception {
        String broken = "tiers: [\n  oops";
        Files.writeString(file("tiers.yml"), broken);
        Configuration before = configuration();
        console("burpath admin reload");
        assertSame(before, configuration());
        assertEquals(broken, Files.readString(file("tiers.yml")));
        assertTrue(warnings.getFirst().contains("tiers.yml"));
    }

    @Test
    void afterARestartAMistakeOnlyCostsTheAbilityItIsIn() throws Exception {
        change("abilities.yml", "campfire]\n      amount: 0.25", "campfire]\n      amount: 25");
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
        settle();
        assertEquals(1, warnings.size(), warnings.toString());
        assertFalse(configuration().abilities().containsKey("sun-ember-skin"));
        // The one that replaces it still works.
        assertTrue(configuration().abilities().containsKey("sun-ash-ward"));
    }

    @Test
    void missingSettingsKeepTheirDefault() throws Exception {
        Files.writeString(file("config.yml"), "titles:\n  chat-prefix: false\n");
        assertEquals(List.of(), plugin.configuration().reload());
        assertFalse(configuration().settings().chatPrefix());
        assertTrue(configuration().settings().openOnJoin());
        assertEquals(0.8, configuration().settings().maxReduction());
    }

    /** Servers that already have files of an earlier version get the new icons without changing anything. */
    @Test
    void filesFromBeforeTheTierIconsStillWork() throws Exception {
        var icons = configuration().paths().get("sun").tierIcons();
        Files.writeString(file("paths.yml"), Files.readString(file("paths.yml")).replaceAll("  tier-icons: .*\n", ""));
        Files.writeString(file("gui.yml"), Files.readString(file("gui.yml")).replaceAll("  tier-mark-.*\n", "")
                + "  tier-reached: LIME_STAINED_GLASS_PANE\n  tier-current: YELLOW_STAINED_GLASS_PANE\n"
                + "  tier-locked: GRAY_STAINED_GLASS_PANE\n");
        assertEquals(List.of(), plugin.configuration().reload());
        assertEquals(icons, configuration().paths().get("sun").tierIcons());
        assertEquals(Material.TORCH, icons.getFirst());
        assertEquals(Material.LIME_DYE, configuration().icons().get(GuiIcon.TIER_MARK_REACHED));
    }

    /** The same for texts: new ones are shown although the file does not have them. */
    @Test
    void messagesFromBeforeTheGuideStillWork() throws Exception {
        String text = Files.readString(file("messages.yml")).replace("\r\n", "\n");
        for (String block : List.of("how-to-choose", "next-steps", "guide")) {
            text = text.replaceFirst("(?m)^" + block + ":\n(?:(?: .*)?\n)+?(?=[a-z#])", "");
        }
        text = text.replaceAll("(?m)^ +guide: .*\n", "");
        assertFalse(text.contains("guide:") || text.contains("next-steps:"), text);
        Files.writeString(file("messages.yml"), text);
        assertEquals(List.of(), plugin.configuration().reload());
        assertTrue(configuration().messages().lines("how-to-choose").size() > 1);
        assertEquals(6, configuration().messages().lines("guide.pages").size());
    }

    @Test
    void tierIconsAreSixDifferentItems() {
        for (PathDefinition path : configuration().paths().values()) {
            assertEquals(6, Set.copyOf(path.tierIcons()).size(), path.id());
            assertFalse(path.tierIcons().contains(path.icon()), path.id());
        }
    }

    @Test
    void missingFilesAreCreatedAgain() throws Exception {
        Files.delete(file("titles.yml"));
        assertEquals(List.of(), plugin.configuration().reload());
        assertTrue(Files.exists(file("titles.yml")));
    }

    @Test
    void turningAnAbilityOffLastsAndWorksDespiteOtherMistakes() throws Exception {
        change("gui.yml", "confirm: LIME_CONCRETE", "confirm: LIME");
        console("burpath admin disable sun-ember-skin");
        Ability ability = configuration().abilities().get("sun-ember-skin");
        assertFalse(configuration().isOn(ability));
        assertTrue(Files.readString(file("config.yml")).contains("- sun-ember-skin"));
        change("gui.yml", "confirm: LIME", "confirm: LIME_CONCRETE");
        assertEquals(List.of(), plugin.configuration().reload());
        assertFalse(configuration().isOn(configuration().abilities().get("sun-ember-skin")));
        console("burpath admin enable sun-ember-skin");
        assertEquals(List.of(), plugin.configuration().reload());
        assertTrue(configuration().isOn(configuration().abilities().get("sun-ember-skin")));
    }

    @Test
    void commentsStayWhenAnAbilityIsTurnedOff() throws IOException {
        console("burpath admin disable sun-ember-skin");
        String text = Files.readString(file("config.yml"));
        assertTrue(text.contains("# Wait this long after joining"), text);
    }

    /** Server owners can change numbers, names and requirements without code. */
    @Test
    void anotherPathOnlyNeedsConfiguration() throws Exception {
        Files.writeString(file("paths.yml"), Files.readString(file("paths.yml"))
                + "\nmoon:\n  name: Path of the Moon\n  icon: CLOCK\n  description: Quiet light.\n");
        StringBuilder titles = new StringBuilder("\nmoon:\n");
        for (int tier = 0; tier <= 5; tier++) {
            titles.append("  ").append(tier).append(": {full: Lunar Beyonder}\n");
        }
        Files.writeString(file("titles.yml"), Files.readString(file("titles.yml")) + titles);
        Files.writeString(file("abilities.yml"), Files.readString(file("abilities.yml")) + """

                moon-glow:
                  path: moon
                  tier: 0
                  type: passive
                  name: Glow
                  description: Everything hurts %amount% less.
                  effects:
                    - {type: damage-reduction, damage-types: [magic], amount: 0.5}
                """);
        assertEquals(List.of(), plugin.configuration().reload());
        assertEquals(Set.of(Material.CLOCK), Set.copyOf(configuration().paths().get("moon").tierIcons()));
        give(player, "moon", 0);
        assertEquals(5, hurt(player, org.bukkit.damage.DamageType.MAGIC, null, 10));
    }
}
