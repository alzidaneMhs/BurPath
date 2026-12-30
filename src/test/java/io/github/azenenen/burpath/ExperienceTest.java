package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.data.Change;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.progression.Experience;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The experience that a player collects for the Path. */
class ExperienceTest extends PluginTestBase {

    private static void collect(Player by, int points) {
        new PlayerExpChangeEvent(by, points).callEvent();
    }

    private PlayerData saved(Player of) {
        var loaded = service().load(of.getUniqueId());
        settle();
        return loaded.join();
    }

    /** Values from the Minecraft Wiki. */
    @ParameterizedTest
    @CsvSource({"0, 0", "1, 7", "16, 352", "17, 394", "30, 1395", "31, 1507", "32, 1628", "50, 5345", "100, 30970",
        "200, 149720", "500, 1045970"})
    void levelsNeedAsManyPointsAsInMinecraft(int level, long points) {
        assertEquals(points, Experience.points(level));
    }

    @Test
    void everyNumberOfPointsHasItsLevel() {
        for (int level = 1; level <= 2000; level++) {
            assertEquals(level, Experience.level(Experience.points(level)));
            assertEquals(level - 1, Experience.level(Experience.points(level) - 1));
        }
        assertEquals(1_000_000, Experience.level(Experience.points(1_000_000)));
    }

    @Test
    void nothingTakesCollectedPointsAway() {
        give(player, "sun", 0);
        collect(player, 1000);
        collect(player, 400);
        assertEquals(1400, data(player).points());
        // An enchanting table and then a creeper.
        player.setLevel(0);
        player.setHealth(0);
        player.respawn();
        settle();
        assertEquals(1400, data(player).points());
        leave(player);
        assertEquals(1400, saved(player).points());
        rejoin(player);
        assertEquals(1400, data(player).points());
    }

    @Test
    void theChoiceStartsWithWhatThePlayerHas() {
        player.setLevel(30);
        player.setExp(0.5f);
        player.performCommand("burpath choose");
        click(player, "Path of the Sun");
        click(player, "Choose this Path");
        click(player, "Confirm");
        assertEquals(1395 + 56, data(player).points());
        assertEquals(30, player.getLevel());
    }

    /** They chose their Path with a version that did not count experience. */
    private void forgetTheExperience(Player of) {
        service().update(of.getUniqueId(), null, saved -> saved.withXp(PlayerData.NOT_COUNTED));
        service().quit(of);
        settle();
        assertEquals(PlayerData.NOT_COUNTED, saved(of).xp());
    }

    @Test
    void earlierPlayersStartWithTheirLevel() {
        give(player, "sun", 2);
        forgetTheExperience(player);
        leave(player);
        player.setLevel(220);
        rejoin(player);
        settle();
        assertEquals(Experience.points(220), data(player).points());
        assertEquals(Experience.points(220), saved(player).xp());
        assertEquals(2, data(player).tier());
        collect(player, 5);
        leave(player);
        rejoin(player);
        settle();
        assertEquals(Experience.points(220) + 5, data(player).points(), "Only once");
    }

    @Test
    void earlierPlayersKeepWhatTheirTierIsWorth() {
        give(player, "sun", 3);
        forgetTheExperience(player);
        leave(player);
        // Also if somebody changes the Tier in the meantime.
        console("burpath admin settier Tester 4");
        settle();
        assertEquals(PlayerData.NOT_COUNTED, saved(player).xp());
        player.setLevel(3);
        rejoin(player);
        settle();
        assertEquals(Experience.points(400), data(player).points());
        assertEquals(4, data(player).tier());
    }

    @Test
    void pointsAreSavedEveryMinute() {
        give(player, "sun", 0);
        collect(player, 77);
        assertEquals(0, saved(player).points());
        ticks(60 * 20);
        settle();
        assertEquals(77, saved(player).points());
        assertEquals(77, data(player).points());
    }

    @Test
    void pointsAreSavedWhenTheServerStops() {
        give(player, "sun", 0);
        collect(player, 77);
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
        settle();
        assertEquals(77, data(player).points());
    }

    @Test
    void pointsWaitWhileSavingFails() {
        give(player, "sun", 0);
        collect(player, 77);
        plugin.storageFails = true;
        service().saveGains();
        settle();
        assertEquals(77, data(player).points());
        collect(player, 3);
        plugin.storageFails = false;
        assertEquals(1, errors.size());
        assertTrue(errors.getFirst().contains(player.getUniqueId() + ": 77 XP"), errors.getFirst());
        errors.clear();
        service().saveGains();
        settle();
        assertEquals(80, saved(player).points());
        assertEquals(80, data(player).points());
    }

    @Test
    void pointsAndOtherChangesDoNotGetInEachOthersWay() {
        give(player, "sun", 0);
        collect(player, 10);
        service().saveGains();
        collect(player, 20);
        console("burpath admin settier Tester 1");
        collect(player, 30);
        console("burpath admin setpath Tester tide");
        collect(player, 40);
        assertEquals(100, data(player).points());
        settle();
        assertEquals(Math.max(30, Experience.points(100)) + 70, data(player).points());
        assertEquals("tide", data(player).path());
        leave(player);
        assertEquals(Experience.points(100) + 70, saved(player).points());
    }

    /** Whoever leaves while something else is refused keeps what they have collected. */
    @Test
    void aRefusedChangeKeepsThePoints() {
        give(player, "sun", 0);
        collect(player, 10);
        service().update(player.getUniqueId(), new Change(Change.Kind.ADVANCE, "Tester"), saved -> null);
        player.disconnect();
        settle();
        assertEquals(10, saved(player).points());
        assertEquals(0, saved(player).tier());
    }

    @Test
    void aResetTakesThePointsAway() {
        give(player, "sun", 0);
        collect(player, 10);
        console("burpath admin reset Tester");
        console("burpath admin reset Tester confirm");
        settle();
        assertFalse(data(player).hasPath());
        collect(player, 10);
        assertEquals(PlayerData.empty(player.getUniqueId()), data(player));
        give(player, "sun", 0);
        assertEquals(0, data(player).points());
    }

    @Test
    void pointsOnlyCountOnAPathAndWhereItWorks() throws Exception {
        collect(player, 10);
        give(player, "sun", 0);
        assertEquals(0, data(player).points());
        configure("config.yml", "disabled-worlds: []", "disabled-worlds: [world]");
        collect(player, 10);
        assertEquals(0, data(player).points());
    }

    @Test
    void playersAreToldOnceWhenTheyHaveEnough() throws Exception {
        configure("tiers.yml", "quests: true", "quests: false");
        give(player, "sun", 0);
        chat(player);
        collect(player, 30_969);
        assertEquals("", chat(player));
        collect(player, 1);
        assertTrue(chat(player).contains("Tier 1 is within reach"));
        collect(player, 100);
        assertEquals("", chat(player));
    }

    /** Advancing takes nothing, and nobody is further from the next Tier than somebody who has just got there. */
    @Test
    void aTierIsNeverWorthLessThanItsLevel() {
        give(player, "sun", 0);
        prepare(player);
        collect(player, 1000);
        player.performCommand("burpath progress");
        click(player, "Confirm");
        assertEquals(1, data(player).tier());
        assertEquals(31_970, data(player).points());
        give(player, "sun", 5);
        assertEquals(Experience.points(500), data(player).points());
        give(player, "sun", 1);
        assertEquals(Experience.points(500), data(player).points(), "Points are never taken away");
    }

    // The list of who got furthest

    @Test
    void theTopShowsWhoGotFurthest() {
        assertTrue(run(player, "burpath top").contains("Nobody has chosen a Path yet"));
        var second = join("Second");
        var first = join("First");
        give(player, "sun", 1);
        give(second, "end", 4);
        give(first, "void", 4);
        // Not saved yet, but it counts.
        collect(first, 1);
        leave(second);
        String shown = run(player, "burpath top");
        assertEquals(List.of("1. First · Path of the Void · Tier 4", "2. Second · Path of the End · Tier 4",
                "3. Tester · Path of the Sun · Tier 1"), shown.lines().skip(1).toList());
    }

    @Test
    void theTopNeedsItsPermissionAndHasTenPlaces() {
        for (int i = 0; i < 12; i++) {
            give(join("Player" + i), "sun", 1);
        }
        assertEquals(11, run(player, "burpath top").lines().count());
        player.addAttachment(plugin, "burpath.top", false);
        assertTrue(run(player, "burpath top").contains("do not have permission"));
    }

    // Commands

    @Test
    void administratorsCanSetTheLevelAndTheQuest() {
        give(player, "sun", 0);
        player.setOp(true);
        assertTrue(run(player, "burpath admin setlevel Tester 49").contains("Path level of Tester: 49"));
        assertEquals(Experience.points(49), data(player).points());
        assertTrue(run(player, "burpath admin setquest Tester 7").contains("Tester has now done 7"));
        assertEquals(7, data(player).quest());
        assertTrue(run(player, "burpath admin setlevel Tester -1").contains("a number from 0 to 1000000"));
        assertTrue(run(player, "burpath admin setquest Tester many").contains("a number from 0 to 1000000"));
        join("Other");
        assertTrue(run(player, "burpath admin setlevel Other 5").contains("has not chosen a Path yet"));
        player.setOp(false);
        assertTrue(run(player, "burpath admin setlevel Tester 200").contains("do not have permission"));
        assertTrue(run(player, "burpath admin setquest Tester 200").contains("do not have permission"));
        assertEquals(Experience.points(49), data(player).points());
    }
}
