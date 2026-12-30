package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A server with the files of an earlier version gets this one. */
class UpdateTest extends PluginTestBase {

    private static final Path EARLIER = Path.of("src/test/resources/earlier");
    private static final List<String> CHANGED = List.of("abilities.yml", "tiers.yml", "config.yml", "gui.yml",
            "messages.yml", "paths.yml", "integrations.yml");

    private static String earlier(String name) throws IOException {
        return Files.readString(EARLIER.resolve(name)).replace("\r\n", "\n");
    }

    private String included(String name) throws IOException {
        try (var stream = plugin.getResource(name)) {
            return new String(stream.readAllBytes());
        }
    }

    private void restart() {
        server.getPluginManager().disablePlugin(plugin);
        plugin.onLoad();
        server.getPluginManager().enablePlugin(plugin);
        settle();
        assertEquals(List.of(), warnings);
    }

    @Test
    void filesThatNobodyChangedAreReplaced() throws Exception {
        for (String lineEnd : List.of("\n", "\r\n")) {
            for (String name : CHANGED) {
                Files.writeString(file(name), earlier(name).replace("\n", lineEnd));
            }
            Files.deleteIfExists(file("quests.yml"));
            restart();
            for (String name : CHANGED) {
                assertEquals(included(name), Files.readString(file(name)), name);
            }
            assertEquals(100, configuration().tiers().tier(1).level());
            assertTrue(configuration().abilities().containsKey("sun-solar-flare"));
            assertTrue(configuration().quest("sun", 1).isPresent());
        }
    }

    @Test
    void changedFilesStayAndStillWork() throws Exception {
        Files.writeString(file("abilities.yml"), earlier("abilities.yml").replace("amount: 0.25", "amount: 0.3"));
        Files.writeString(file("tiers.yml"), earlier("tiers.yml").replace("level: 100", "level: 90"));
        Files.writeString(file("config.yml"), earlier("config.yml").replace("delay: 2s", "delay: 3s"));
        Files.writeString(file("gui.yml"), earlier("gui.yml").replace("filler: BLACK", "filler: GRAY"));
        Files.writeString(file("messages.yml"), earlier("messages.yml").replace("BurPath</#", "Paths</#"));
        Files.writeString(file("paths.yml"), earlier("paths.yml").replace("Earth, endurance", "Rock, endurance"));
        List<String> before = CHANGED.stream().map(this::read).toList();
        restart();
        assertEquals(before, CHANGED.stream().map(this::read).toList());
        assertEquals(90, configuration().tiers().tier(1).level());
        assertEquals(400, configuration().tiers().tier(5).level());
        assertTrue(configuration().tiers().pathLevels());
        assertFalse(configuration().abilities().containsKey("sun-solar-flare"));
        assertEquals(List.of(), plugin.configuration().reload());

        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        click(player, "Confirm");
        assertEquals(1, data(player).tier());
        assertTrue(chat(player).contains("Paths » You reached Tier 1"));
    }

    private String read(String name) {
        try {
            return Files.readString(file(name));
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    /** These settings make no sense with levels of the Path, and an administrator chose them on purpose. */
    @Test
    void whoeverUsedLevelsUpKeepsTheLevelsOfMinecraft() throws Exception {
        Files.writeString(file("tiers.yml"), earlier("tiers.yml").replace("consume-levels: false",
                "consume-levels: true"));
        restart();
        assertFalse(configuration().tiers().pathLevels());
        assertTrue(configuration().tiers().consumeLevels());
    }
}
