package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.data.HistoryEntry;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class CommandTest extends PluginTestBase {

    /** What the console sees. */
    private String ask(String command) {
        ConsoleCommandSenderMock console = server.getConsoleSender();
        while (console.nextComponentMessage() != null) {
            // Forget what was sent before.
        }
        console(command);
        settle();
        StringBuilder text = new StringBuilder();
        for (var line = console.nextComponentMessage(); line != null; line = console.nextComponentMessage()) {
            text.append(plain(line)).append('\n');
        }
        return text.toString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "admin setpath Tester sun", "admin settier Tester 5", "admin reset Tester",
        "admin reset Tester confirm", "admin reload", "admin disable sun-ember-skin", "admin enable sun-ember-skin"})
    void playersCannotAdministrate(String command) {
        give(player, "tide", 1);
        assertTrue(run(player, "burpath " + command).contains("do not have permission"), command);
        assertEquals("tide", data(player).path());
        assertEquals(1, data(player).tier());
        assertTrue(configuration().disabled().isEmpty());
    }

    @Test
    void everyAdministratorPermissionWorksAlone() {
        give(player, "tide", 1);
        player.addAttachment(plugin, "burpath.admin.settier", true);
        run(player, "burpath admin settier Tester 2");
        assertEquals(2, data(player).tier());
        assertTrue(run(player, "bp admin setpath Tester sun").contains("do not have permission"));
        assertEquals("tide", data(player).path());
        assertEquals(List.of("settier"), server.getCommandTabComplete(player, "burpath admin "));
    }

    @Test
    void operatorsCanDoEverything() {
        player.setOp(true);
        assertTrue(run(player, "burpath admin setpath Tester sun").contains("Path of Tester: Path of the Sun"));
        assertTrue(run(player, "burpath admin settier Tester 3").contains("Tier of Tester: 3"));
        assertEquals(3, data(player).tier());
        assertEquals(25, maxHealth(player));
    }

    @Test
    void mistakesAreExplained() {
        assertTrue(ask("burpath admin setpath Tester moon").contains("There is no Path moon. Paths: sun, tide"));
        assertTrue(ask("burpath admin setpath Nobody sun").contains("No player named Nobody"));
        assertTrue(ask("burpath admin settier Tester 3").contains("has not chosen a Path yet"));
        assertTrue(ask("burpath admin settier Tester 6").contains("from 0 to 5"));
        assertTrue(ask("burpath admin settier Tester x").contains("from 0 to 5"));
        assertTrue(ask("burpath admin settier Tester").contains("Usage: /burpath admin settier <player> <tier>"));
        assertTrue(ask("burpath admin disable laser").contains("There is no ability laser"));
        assertTrue(ask("burpath admin explode").contains("Unknown command"));
        assertTrue(ask("burpath fly").contains("Unknown command"));
        assertTrue(ask("burpath choose").contains("Only players"));
        assertTrue(ask("burpath admin reset Tester confirm").contains("To confirm"), "Nothing to confirm yet");
        assertFalse(data(player).hasPath());
    }

    @Test
    void resettingNeedsAConfirmation() {
        give(player, "sun", 4);
        PlayerMock other = join("Other");
        give(other, "void", 2);
        chat(player);
        String question = ask("burpath admin reset Tester");
        assertTrue(question.contains("/burpath admin reset Tester confirm"), question);
        assertTrue(ask("burpath admin reset Other confirm").contains("To confirm"), "It was about somebody else");
        assertEquals("void", data(other).path());

        ask("burpath admin reset Tester");
        ticks(31 * 20);
        ask("burpath admin reset Tester confirm");
        assertTrue(data(player).hasPath(), "Too late");

        // The late confirmation counts as a new question.
        ask("burpath admin reset Tester confirm");
        assertFalse(data(player).hasPath());
        assertEquals(20, maxHealth(player));
        assertTrue(chat(player).contains("You can choose again"));
        assertEquals("Choose your Path", title(player));
        assertTrue(ask("burpath admin reset Tester").contains("To confirm"));
        assertTrue(ask("burpath admin reset Tester confirm").contains("has no Path"));
    }

    @Test
    void offlinePlayersCanBeChanged() {
        PlayerMock other = join("Other");
        leave(other);
        ask("burpath admin setpath Other stone");
        ask("burpath admin settier Other 4");
        assertTrue(ask("burpath profile Other").contains("Tier: 4"));
        rejoin(other);
        assertEquals("stone", data(other).path());
        assertEquals(30, maxHealth(other));
    }

    @Test
    void changingThePathKeepsTheTier() {
        give(player, "sun", 4);
        ask("burpath admin setpath Tester frost");
        assertEquals("frost", data(player).path());
        assertEquals(4, data(player).tier());
    }

    @Test
    void everythingIsRecorded() throws Exception {
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        click(player, "Confirm");
        ask("burpath admin reset Tester");
        ask("burpath admin reset Tester confirm");

        CompletableFuture<List<HistoryEntry>> history = plugin.data().history(player.getUniqueId(), 10);
        settle();
        assertEquals(List.of("reset by console", "advance by Tester", "set_quest by console", "set_level by console",
                        "set_tier by console", "set_path by console"),
                history.join().stream().map(entry -> entry.kind() + " by " + entry.actor()).toList());
        try (Stream<java.nio.file.Path> logs = Files.list(file("logs"))) {
            String log = Files.readString(logs.findFirst().orElseThrow());
            assertTrue(log.contains("advance player=" + player.getUniqueId() + " path=sun tier=1 xp=30970 by=Tester"), log);
        }
    }

    @Test
    void profilesShowEverybody() {
        PlayerMock other = join("Other");
        assertTrue(run(player, "burpath profile Other").contains("Other has not chosen a Path yet"));
        give(other, "echo", 5);
        run(player, "burpath profile Other");
        assertEquals("Profile of Other", title(player));
        player.closeInventory();
        player.addAttachment(plugin, "burpath.profile.others", false);
        assertTrue(run(player, "burpath profile Other").contains("do not have permission"));

        String text = ask("burpath profile Other");
        assertTrue(text.contains("Path: Path of the Echo") && text.contains("Title: Echo Beyonder"), text);
    }

    @Test
    void completionsFitTheSender() {
        assertEquals(List.of("abilities", "choose", "guide", "help", "profile", "progress", "top"),
                server.getCommandTabComplete(player, "burpath "));
        assertEquals(List.of("profile", "progress"), server.getCommandTabComplete(player, "burpath pro"));
        assertEquals(List.of(), server.getCommandTabComplete(player, "burpath admin "));
        player.setOp(true);
        assertEquals(List.of("disable", "enable", "reload", "reset", "setlevel", "setpath", "setquest", "settier"),
                server.getCommandTabComplete(player, "burpath admin "));
        assertEquals(List.of("stone", "storm"),
                server.getCommandTabComplete(player, "burpath admin setpath Tester st"));
        assertEquals(List.of("0", "1", "2", "3", "4", "5"),
                server.getCommandTabComplete(player, "burpath admin settier Tester "));
        assertEquals(List.of(), server.getCommandTabComplete(player, "burpath admin enable "));
    }

    @Test
    void helpOnlyListsWhatIsAllowed() {
        assertFalse(run(player, "burpath help").contains("admin"));
        player.setOp(true);
        String help = run(player, "burpath help");
        assertTrue(help.contains("/burpath admin setpath <player> <path>"), help);
    }

    @Test
    void reloadingTellsWhatIsWrong() throws Exception {
        assertTrue(ask("burpath admin reload").contains("Configuration reloaded: 10 Paths"));
        change("tiers.yml", "level: 200", "level: 5");
        String answer = ask("burpath admin reload");
        assertTrue(answer.contains("Nothing was changed because of 1 mistake") && answer.contains("tiers.2.level"),
                answer);
        assertEquals(200, configuration().tiers().tier(2).level());
    }
}
