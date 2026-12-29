package io.github.azenenen.burpath.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.azenenen.burpath.PluginTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the placeholders return. The connection to PlaceholderAPI itself needs a real server. */
class PlaceholderHookTest extends PluginTestBase {

    private String value(String name) {
        return new PlaceholderHook("1", this::configuration, service()).onRequest(player, name);
    }

    @Test
    void valuesFollowThePlayer() {
        List.of("path", "path_id", "tier", "title", "title_short", "title_short_colored", "next_level",
                "levels_missing").forEach(name -> assertEquals("", value(name), name + " without a Path"));
        assertNull(value("something"));

        give(player, "sun", 4);
        player.setLevel(310);
        Map.of("path", "Path of the Sun", "path_id", "sun", "tier", "4", "title", "Solar Beyonder", "title_short",
                "Solar Beyonder", "next_level", "400", "levels_missing", "90",
                "path_colored", "§x§f§f§b§6§2§7Path of the Sun")
                .forEach((name, expected) -> assertEquals(expected, value(name), name));

        give(player, "sun", 5);
        assertEquals("", value("next_level"));
        assertEquals("", value("levels_missing"));
    }
}
