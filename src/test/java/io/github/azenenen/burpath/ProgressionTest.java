package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.api.BurPathApi;
import io.github.azenenen.burpath.api.TierAdvanceEvent;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.MockBukkit;

class ProgressionTest extends PluginTestBase {

    private void advance() {
        player.performCommand("burpath progress");
        click(player, "Confirm");
    }

    private static long ours(Attribute attribute, org.bukkit.entity.Player of) {
        return of.getAttribute(attribute).getModifiers().stream()
                .filter(modifier -> modifier.getKey().getNamespace().equals("burpath")).count();
    }

    @Test
    void everyTierNeedsItsLevelAndGivesItsRewards() {
        give(player, "sun", 0);
        int[] levels = {100, 200, 300, 400, 500};
        double[] health = {21, 23, 25, 30, 32};
        assertEquals(20, maxHealth(player));
        for (int tier = 1; tier <= 5; tier++) {
            prepare(player);
            pathLevel(player, levels[tier - 1] - 1);
            assertThrows(AssertionError.class, this::advance);
            assertEquals(tier - 1, data(player).tier());
            pathLevel(player, levels[tier - 1]);
            advance();
            assertEquals(tier, data(player).tier());
            assertEquals(health[tier - 1], maxHealth(player));
        }
        assertEquals(1.05, attribute(player, Attribute.BLOCK_BREAK_SPEED), 1e-9);
        assertTrue(run(player, "burpath progress").contains("highest Tier"));
    }

    @Test
    void rewardsAreNotHealing() {
        give(player, "sun", 0);
        player.setHealth(7);
        prepare(player);
        advance();
        prepare(player);
        advance();
        assertEquals(23, maxHealth(player));
        assertEquals(7, player.getHealth());
    }

    @Test
    void impatientClicksAdvanceOnlyOnce() throws Exception {
        configure("tiers.yml", "quests: true", "quests: false");
        give(player, "stone", 0);
        pathLevel(player, 1000);
        player.performCommand("burpath progress");
        // Everything in the same tick, before anything is saved.
        for (int i = 0; i < 5; i++) {
            simulate(player).simulateInventoryClick(30);
        }
        ticks(1);
        settle();
        assertEquals(1, data(player).tier());
    }

    /** The storage decides, not what the player had when they clicked. */
    @Test
    void anAdministratorCanBeFasterThanAClick() throws Exception {
        useMinecraftLevels();
        configure("tiers.yml", "consume-levels: false", "consume-levels: true");
        give(player, "stone", 0);
        player.setLevel(1000);
        player.performCommand("burpath progress");
        chat(player);
        simulate(player).simulateInventoryClick(30);
        console("burpath admin settier Tester 3");
        ticks(1);
        settle();
        assertEquals(3, data(player).tier());
        assertEquals(1000, player.getLevel());
        assertTrue(chat(player).contains("has changed in the meantime"));
    }

    @Test
    void levelsAreOnlyUsedUpIfConfigured() throws Exception {
        useMinecraftLevels();
        configure("tiers.yml", "consume-levels: false", "consume-levels: true");
        give(player, "stone", 0);
        player.setLevel(130);
        chat(player);
        advance();
        assertEquals(1, data(player).tier());
        assertEquals(30, player.getLevel());
        assertTrue(chat(player).contains("100 levels were used"));
    }

    @Test
    void levelsComeBackIfSavingFails() throws Exception {
        useMinecraftLevels();
        configure("tiers.yml", "consume-levels: false", "consume-levels: true");
        give(player, "stone", 0);
        player.setLevel(130);
        player.performCommand("burpath progress");
        plugin.storageFails = true;
        click(player, "Confirm");
        plugin.storageFails = false;
        assertEquals(0, data(player).tier());
        assertEquals(130, player.getLevel());
        assertEquals(20, maxHealth(player));
        assertEquals(1, errors.size());
        errors.clear();
    }

    @Test
    void whoeverComesBackWhileTheStorageFailsGetsThePathLater() {
        PlayerMock before = join("Late");
        give(before, "stone", 4);
        leave(before);
        plugin.storageFails = true;
        rejoin(before);
        leave(before);
        // The same player, but a new object, as on a server.
        PlayerMock after = new TestPlayer(server, "Late", before.getUniqueId());
        server.addPlayer(after);
        settle();
        assertEquals(20, maxHealth(after));
        plugin.storageFails = false;
        ticks(600);
        settle();
        assertEquals(30, maxHealth(after));
        assertEquals(20, maxHealth(before));
        errors.clear();
    }

    @Test
    void anExactLevelCanBeRequired() throws Exception {
        useMinecraftLevels();
        configure("tiers.yml", "level-rule: at-least", "level-rule: exact");
        give(player, "stone", 0);
        player.setLevel(101);
        assertThrows(AssertionError.class, this::advance);
        player.setLevel(100);
        advance();
        assertEquals(1, data(player).tier());
    }

    @Test
    void playersAreToldOnceWhenTheyCanAdvance() throws Exception {
        useMinecraftLevels();
        give(player, "stone", 0);
        chat(player);
        player.setLevel(100);
        new PlayerLevelChangeEvent(player, 99, 100).callEvent();
        assertTrue(chat(player).contains("Tier 1 is within reach"));
        player.setLevel(101);
        new PlayerLevelChangeEvent(player, 100, 101).callEvent();
        assertEquals("", chat(player));
    }

    @Test
    void relogsDeathsAndReloadsDoNotAddUp() {
        give(player, "stone", 4);
        for (int i = 0; i < 3; i++) {
            leave(player);
            assertEquals(20, maxHealth(player), "Nothing stays behind");
            assertEquals(0, ours(Attribute.BLOCK_BREAK_SPEED, player));
            rejoin(player);
            console("burpath admin reload");
            assertEquals(30, maxHealth(player));
            assertEquals(1, ours(Attribute.MAX_HEALTH, player));
        }
        player.setHealth(0);
        player.respawn();
        ticks(20);
        assertEquals(30, maxHealth(player));
        assertEquals(1, ours(Attribute.MAX_HEALTH, player));
    }

    @Test
    void bonusHealthSurvivesARelog() {
        give(player, "stone", 4);
        player.setHealth(28);
        leave(player);
        assertEquals(20, player.getHealth());
        rejoin(player);
        assertEquals(28, player.getHealth());

        player.setHealth(9);
        leave(player);
        rejoin(player);
        assertEquals(9, player.getHealth(), "Joining does not heal");
    }

    @Test
    void healthIsCappedWhenTheBonusShrinks() {
        give(player, "stone", 5);
        player.setHealth(32);
        console("burpath admin settier Tester 1");
        settle();
        assertEquals(21, maxHealth(player));
        assertEquals(21, player.getHealth());
    }

    @Test
    void modifiersOfOtherPluginsStay() {
        AttributeModifier foreign = new AttributeModifier(new NamespacedKey("other", "health"), 4,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY);
        player.getAttribute(Attribute.MAX_HEALTH).addModifier(foreign);
        give(player, "stone", 2);
        assertEquals(27, maxHealth(player));
        console("burpath admin settier Tester 0");
        settle();
        assertEquals(24, maxHealth(player));
        leave(player);
        assertEquals(24, maxHealth(player));
        assertNotNull(player.getAttribute(Attribute.MAX_HEALTH).getModifier(foreign.getKey()));
    }

    @Test
    void speedComesWithTierTwoAndComesBack() {
        give(player, "stone", 1);
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
        give(player, "stone", 2);
        PotionEffect speed = player.getPotionEffect(PotionEffectType.SPEED);
        assertEquals(1, speed.getAmplifier());
        assertTrue(speed.isInfinite());
        // Milk
        player.removePotionEffect(PotionEffectType.SPEED);
        ticks(12);
        assertNotNull(player.getPotionEffect(PotionEffectType.SPEED));
        leave(player);
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
    }

    @Test
    void strongerSpeedFromElsewhereStays() {
        PotionEffect stronger = new PotionEffect(PotionEffectType.SPEED, 6000, 4);
        player.addPotionEffect(stronger);
        give(player, "stone", 3);
        ticks(100);
        assertEquals(4, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        console("burpath admin settier Tester 0");
        settle();
        assertEquals(4, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier(), "It is not ours to remove");
    }

    /** Whoever drank a potion before entering such a world would have kept the Speed of the Path there. */
    @Test
    void speedBelowAStrongerPotionIsTakenAsWell() throws Exception {
        give(player, "stone", 5);
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 3));
        assertTrue(player.getPotionEffect(PotionEffectType.SPEED).getHiddenPotionEffect().isInfinite());
        configure("config.yml", "disabled-worlds: []", "disabled-worlds: [world]");
        PotionEffect left = player.getPotionEffect(PotionEffectType.SPEED);
        assertEquals(3, left.getAmplifier(), "The potion is not ours to remove");
        assertNull(left.getHiddenPotionEffect());
        ticks(80);
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));

        configure("config.yml", "disabled-worlds: [world]", "disabled-worlds: []");
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 60, 3));
        leave(player);
        ticks(80);
        assertNull(player.getPotionEffect(PotionEffectType.SPEED), "Nothing may stay without the plugin");
    }

    @Test
    void speedCanBeWeakerOrOff() throws Exception {
        give(player, "stone", 2);
        configure("tiers.yml", "speed: 2", "speed: 1");
        assertEquals(0, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        configure("tiers.yml", "speed: 1", "speed: 0");
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
    }

    @Test
    void loweringTheLimitKeepsSavedTiers() throws Exception {
        give(player, "stone", 5);
        configure("tiers.yml", "max-tier: 5", "max-tier: 3");
        assertEquals(25, maxHealth(player));
        assertEquals(5, data(player).tier());
        configure("tiers.yml", "max-tier: 3", "max-tier: 5");
        assertEquals(32, maxHealth(player));
    }

    @Test
    void nothingWorksInDisabledWorlds() throws Exception {
        give(player, "storm", 5);
        configure("config.yml", "disabled-worlds: []", "disabled-worlds: [world]");
        assertEquals(20, maxHealth(player));
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
        assertEquals(0, ours(Attribute.MOVEMENT_SPEED, player));
        assertEquals(5, data(player).tier());
    }

    @Test
    void otherPluginsCanPreventAdvancing() {
        give(player, "stone", 0);
        List<Integer> asked = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onAdvance(TierAdvanceEvent event) {
                asked.add(event.getTier());
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin("Other"));
        prepare(player);
        advance();
        assertEquals(List.of(1), asked);
        assertEquals(0, data(player).tier());
    }

    @Test
    void everythingIsKeptWhenThePluginRestarts() throws Exception {
        give(player, "void", 3);
        assertTrue(Files.exists(file("data/burpath.db")));
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(20, maxHealth(player));
        assertNull(player.getPotionEffect(PotionEffectType.SPEED));
        server.getPluginManager().enablePlugin(plugin);
        settle();
        assertEquals("void", data(player).path());
        assertEquals(3, data(player).tier());
        assertEquals(25, maxHealth(player));
    }

    @Test
    void theApiShowsTheProfile() {
        BurPathApi api = server.getServicesManager().load(BurPathApi.class);
        assertTrue(api.profile(player).isEmpty());
        assertEquals(10, api.paths().size());
        give(player, "sun", 4);
        assertEquals("Solar Beyonder", api.profile(player).orElseThrow().title());
        assertTrue(api.hasAbility(player, "sun-high-noon"));
        assertFalse(api.hasAbility(player, "sun-radiant-pulse"));
    }

    @Test
    void theFinalTierIsAnnounced() {
        var other = join("Witness");
        give(player, "sun", 4);
        chat(other);
        prepare(player);
        advance();
        assertTrue(chat(other).contains("Tester reached the end of the Path of the Sun"));
    }
}
