package io.github.azenenen.burpath.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.azenenen.burpath.PluginTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the placeholders return. The connection to PlaceholderAPI itself needs a real server. */
class PlaceholderHookTest extends PluginTestBase {

    private PlaceholderHook hook;

    private String value(String name) {
        hook = hook == null ? new PlaceholderHook("1", this::configuration, service()) : hook;
        return hook.onRequest(player, name);
    }

    @Test
    void valuesFollowThePlayer() throws Exception {
        List.of("path", "path_id", "tier", "title", "title_short", "title_short_colored", "next_level",
                "levels_missing", "level", "quest", "quest_done", "quest_amount")
                .forEach(name -> assertEquals("", value(name), name + " without a Path"));
        assertNull(value("something"));

        give(player, "sun", 4);
        pathLevel(player, 460);
        console("burpath admin setquest Tester 1");
        settle();
        Map.of("path", "Path of the Sun", "path_id", "sun", "tier", "4", "title", "Solar Beyonder", "title_short",
                "Solar Beyonder", "next_level", "500", "levels_missing", "40",
                "path_colored", "§x§f§f§b§6§2§7Path of the Sun")
                .forEach((name, expected) -> assertEquals(expected, value(name), name));
        Map.of("level", "460", "quest", "Defeat the Wither", "quest_done", "1", "quest_amount", "1")
                .forEach((name, expected) -> assertEquals(expected, value(name), name));

        configure("paths.yml", "Path of the Sun", "Path of Light");
        assertEquals("§x§f§f§b§6§2§7Path of Light", value("path_colored"), "Not the one from before");

        give(player, "sun", 5);
        assertEquals("", value("next_level"));
        assertEquals("", value("levels_missing"));
        assertEquals("", value("quest"));
        assertEquals("500", value("level"));
    }
}
