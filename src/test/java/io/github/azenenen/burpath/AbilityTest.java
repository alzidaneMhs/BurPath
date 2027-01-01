package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.api.AbilityActivateEvent;
import io.papermc.paper.event.player.PlayerItemCooldownEvent;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.LivingEntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class AbilityTest extends PluginTestBase {

    private final List<String> activated = new ArrayList<>();

    private void watch(boolean cancel) {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onActivate(AbilityActivateEvent event) {
                activated.add(event.getAbility());
                event.setCancelled(cancel);
            }
        }, MockBukkit.createMockPlugin("Watcher"));
    }

    /** Restores the health, lets a creature hit the player and waits for what that triggers. */
    private Zombie attack(double health, double damage) {
        Zombie zombie = spawn(Zombie.class, 2);
        attack(zombie, health, damage);
        return zombie;
    }

    private void attack(Zombie zombie, double health, double damage) {
        player.setHealth(health);
        hurt(player, DamageType.MOB_ATTACK, zombie, damage);
        ticks(1);
    }

    private boolean isNoticed(Zombie zombie, TargetReason reason) {
        return new EntityTargetLivingEntityEvent(zombie, player, reason).callEvent();
    }

    @Test
    void nobodyIsAskedAboutAPowerThatWaitsForAFight() {
        watch(false);
        give(player, "sun", 5);
        Zombie zombie = spawn(Zombie.class, 3);
        zombie.getAttribute(Attribute.MAX_HEALTH).setBaseValue(200);
        zombie.setHealth(200);
        ticks(20 * 20);
        assertEquals(List.of(), activated);
        hurt(zombie, DamageType.PLAYER_ATTACK, player, 1);
        ticks(21);
        assertTrue(activated.contains("sun-eternal-dawn"), activated.toString());
        assertTrue(zombie.getHealth() < 199);
    }

    // Damage

    @Test
    void theSunStopsFireStepByStep() {
        double[] left = {6, 4, -1, -1, -1, -1};
        for (int tier = 0; tier <= 5; tier++) {
            give(player, "sun", tier);
            assertEquals(left[tier], hurt(player, DamageType.LAVA, null, 8), "Tier " + tier);
            player.setHealth(20);
        }
        assertEquals(4, hurt(player, DamageType.DROWN, null, 4), "It is only fire");
        assertEquals(4, hurt(player, DamageType.OUT_OF_WORLD, null, 4));
    }

    @Test
    void immunityCanBeForbidden() throws Exception {
        give(player, "sun", 2);
        configure("config.yml", "allow-immunity: true", "allow-immunity: false");
        assertEquals(2, hurt(player, DamageType.LAVA, null, 10), 1e-9);
        configure("config.yml", "max-damage-reduction: 0.8", "max-damage-reduction: 0.2");
        assertEquals(8, hurt(player, DamageType.LAVA, null, 10), 1e-9);
    }

    @Test
    void otherPlayersAreHeldBackLess() throws Exception {
        PlayerMock other = join("Other");
        give(player, "sun", 4);
        assertEquals(7, hurt(player, DamageType.FIREBALL, spawn(Blaze.class, 3), 10), 1e-9);
        player.setHealth(20);
        assertEquals(8.5, hurt(player, DamageType.FIREBALL, other, 10), 1e-9);
        player.setHealth(20);
        configure("abilities.yml", "damage-types: [fireball, unattributed_fireball]",
                "damage-types: [fireball, unattributed_fireball]\n      # test");
        configure("abilities.yml", "  name: Corona\n", "  name: Corona\n  pvp: false\n");
        assertEquals(10, hurt(player, DamageType.FIREBALL, other, 10), 1e-9);
    }

    @Test
    void someReductionsDependOnTheAttacker() {
        give(player, "nether", 3);
        assertEquals(10 * 0.95 * 0.85, hurt(player, DamageType.MOB_ATTACK, spawn(Blaze.class, 2), 10), 1e-9);
        player.setHealth(20);
        assertEquals(9.5, hurt(player, DamageType.MOB_ATTACK, spawn(Zombie.class, 2), 10), 1e-9);
    }

    @Test
    void turnedOffAbilitiesDoNothing() {
        give(player, "sun", 0);
        console("burpath admin disable sun-ember-skin");
        assertEquals(8, hurt(player, DamageType.LAVA, null, 8));
        console("burpath admin enable sun-ember-skin");
        assertEquals(6, hurt(player, DamageType.LAVA, null, 8));
    }

    @Test
    void abilitiesCanNeedAPermissionOrStayOutOfAWorld() throws Exception {
        give(player, "sun", 0);
        configure("abilities.yml", "  name: Ember Skin\n", "  name: Ember Skin\n  permission: my.sun\n");
        assertEquals(8, hurt(player, DamageType.LAVA, null, 8));
        player.addAttachment(plugin, "my.sun", true);
        console("burpath admin reload");
        assertEquals(6, hurt(player, DamageType.LAVA, null, 8));
        configure("abilities.yml", "  permission: my.sun\n", "  disabled-worlds: [world]\n");
        assertEquals(1, hurt(player, DamageType.LAVA, null, 1));
    }

    @Test
    void withoutThePermissionNothingWorks() {
        give(player, "sun", 5);
        player.addAttachment(plugin, "burpath.use", false);
        console("burpath admin reload");
        assertEquals(20, maxHealth(player));
        assertEquals(8, hurt(player, DamageType.LAVA, null, 8));
    }

    // Triggered abilities

    @Test
    void frostAnswersAnAttackAndThenRests() {
        watch(false);
        give(player, "frost", 3);
        actionBar(player);
        Cow cow = spawn(Cow.class, 2);
        PlayerMock other = join("Other");
        Zombie zombie = attack(20, 1);
        assertEquals("Rime Guard", actionBar(player));
        assertNotNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));
        assertNotNull(cow.getPotionEffect(PotionEffectType.SLOWNESS));
        assertNull(other.getPotionEffect(PotionEffectType.SLOWNESS), "They only stand there");

        zombie.removePotionEffect(PotionEffectType.SLOWNESS);
        attack(zombie, 20, 1);
        assertNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));
        assertTrue(actionBar(player).startsWith("Rime Guard is ready in"));

        // Rejoining does not help.
        leave(player);
        rejoin(player);
        attack(zombie, 20, 1);
        assertNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));

        ticks(400);
        attack(zombie, 20, 1);
        assertNotNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));
        assertEquals(List.of("frost-rime-guard", "frost-rime-guard"), activated);
    }

    @Test
    void anAbilityThatReachesNobodyIsNotUsedUp() throws Exception {
        configure("config.yml", "area-abilities: true", "area-abilities: false");
        give(player, "frost", 3);
        actionBar(player);
        PlayerMock other = join("Other");
        hurt(player, DamageType.PLAYER_ATTACK, other, 1);
        ticks(1);
        assertEquals("Path of the Frost is awake", actionBar(player));
        assertNotNull(attack(20, 1).getPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test
    void hitsByPlayersCanBeKeptFromTriggering() throws Exception {
        watch(false);
        give(player, "frost", 3);
        PlayerMock other = join("Other");
        configure("config.yml", "triggered-abilities: true", "triggered-abilities: false");
        spawn(Zombie.class, 2);
        hurt(player, DamageType.PLAYER_ATTACK, other, 1);
        ticks(1);
        assertEquals(List.of(), activated);
    }

    @Test
    void theRiftOpensOnlyWhenBadlyHurt() {
        console("burpath admin disable end-backstep");
        console("burpath admin disable end-phantom-step");
        give(player, "end", 3);
        Location start = player.getLocation();
        attack(25, 10);
        assertEquals(start, player.getLocation(), "15 of 25 is not badly hurt");

        attack(12, 6);
        double distance = player.getLocation().distance(start);
        assertTrue(distance > 2 && distance < 14, "Moved " + distance);
        assertEquals(12 - 6 * 0.85, player.getHealth(), 1e-9);

        Location second = player.getLocation();
        attack(12, 6);
        assertEquals(second, player.getLocation(), "It needs time");
    }

    @Test
    void theRiftNeedsASafePlaceInSight() {
        console("burpath admin disable end-backstep");
        console("burpath admin disable end-phantom-step");
        watch(false);
        give(player, "end", 3);
        Location start = player.getLocation();
        plugin.platform.safe = false;
        attack(12, 6);
        plugin.platform.safe = true;
        plugin.platform.clear = false;
        attack(12, 6);
        assertEquals(start, player.getLocation());
        assertEquals(2, activated.size(), "Without a place it is not used up");
        plugin.platform.clear = true;
        attack(12, 6);
        assertFalse(start.equals(player.getLocation()));
    }

    @Test
    void abilitiesDoNotSaveTheDead() {
        watch(false);
        give(player, "end", 5);
        attack(5, 50);
        assertTrue(player.isDead());
        assertEquals(List.of(), activated);
    }

    @Test
    void otherPluginsCanPreventAnAbility() {
        console("burpath admin disable end-backstep");
        console("burpath admin disable end-phantom-step");
        watch(true);
        give(player, "end", 3);
        Location start = player.getLocation();
        attack(12, 6);
        assertEquals(List.of("end-rift-step"), activated);
        assertEquals(start, player.getLocation());
    }

    @Test
    void theWildMendsWounds() {
        give(player, "wild", 4);
        player.setHealth(12);
        hurt(player, DamageType.STARVE, null, 4);
        ticks(1);
        assertNotNull(player.getPotionEffect(PotionEffectType.REGENERATION));
    }

    @Test
    void theStormBurstsForward() {
        give(player, "storm", 4);
        assertEquals(1, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        simulate(player).simulateSprint(true);
        assertEquals(3, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        // The simulated server forgets weaker effects, so this also shows that the permanent one is repaired.
        player.removePotionEffect(PotionEffectType.SPEED);
        ticks(12);
        PotionEffect speed = player.getPotionEffect(PotionEffectType.SPEED);
        assertEquals(1, speed.getAmplifier());
        assertTrue(speed.isInfinite());
    }

    @Test
    void theNetherThrowsAttackersBack() {
        give(player, "nether", 4);
        Zombie zombie = attack(12, 6);
        assertNotNull(player.getPotionEffect(PotionEffectType.RESISTANCE));
        assertTrue(zombie.getFireTicks() > 0);
        assertTrue(zombie.getVelocity().getX() > 0.5, "Away from the player");
    }

    // Conditional and periodic abilities

    @Test
    void someAbilitiesNeedTheRightPlace() {
        give(player, "tide", 1);
        ticks(20);
        assertNull(player.getPotionEffect(PotionEffectType.NIGHT_VISION));
        plugin.platform.underWater = true;
        ticks(20);
        assertNotNull(player.getPotionEffect(PotionEffectType.NIGHT_VISION));
        plugin.platform.underWater = false;
        ticks(20);
        assertNull(player.getPotionEffect(PotionEffectType.NIGHT_VISION));
    }

    @Test
    void snowMakesTheFrostFaster() {
        give(player, "frost", 1);
        double normal = attribute(player, Attribute.MOVEMENT_SPEED);
        player.getLocation().subtract(0, 1, 0).getBlock().setType(Material.SNOW_BLOCK);
        ticks(20);
        assertEquals(normal * 1.1, attribute(player, Attribute.MOVEMENT_SPEED), 1e-6);
        player.getLocation().subtract(0, 1, 0).getBlock().setType(Material.STONE);
        ticks(20);
        assertEquals(normal, attribute(player, Attribute.MOVEMENT_SPEED), 1e-6);
    }

    @Test
    void theEchoFeelsCreaturesAndPlayers() throws Exception {
        give(player, "echo", 3);
        spawn(Cow.class, 9);
        PlayerMock other = join("Other");
        spawn(Zombie.class, 4);
        spawn(Zombie.class, 30);
        actionBar(player);
        ticks(10 * 20 + 20);
        assertTrue(actionBar(player).startsWith("3 nearby, 1 hostile · closest: Other"));
        other.setSneaking(true);
        ticks(10 * 20 + 20);
        // The simulated creatures have no names.
        assertEquals("2 nearby, 1 hostile · closest: entity, 4 m to your left", actionBar(player));
        other.setSneaking(false);
        configure("config.yml", "detect-players: true", "detect-players: false");
        ticks(10 * 20 + 20);
        assertEquals("2 nearby, 1 hostile · closest: entity, 4 m to your left", actionBar(player));
    }

    @Test
    void theEchoNoticesItsHunter() {
        give(player, "echo", 5);
        Zombie zombie = spawn(Zombie.class, 4);
        actionBar(player);
        assertTrue(isNoticed(zombie, TargetReason.CLOSEST_PLAYER));
        assertEquals("entity is hunting you · 4 m to your left", actionBar(player));
    }

    @Test
    void theSunPulses() {
        give(player, "sun", 5);
        Zombie zombie = spawn(Zombie.class, 5);
        Cow cow = spawn(Cow.class, 5);
        fight(zombie, 8 * 20 + 20);
        assertNotNull(zombie.getPotionEffect(PotionEffectType.GLOWING));
        assertTrue(zombie.getFireTicks() > 0);
        assertNotNull(cow.getPotionEffect(PotionEffectType.GLOWING));
        assertTrue(cow.getFireTicks() > 0);
    }

    // Stealth

    @Test
    void theVoidIsNoticedLater() {
        give(player, "void", 3);
        Zombie near = spawn(Zombie.class, 5);
        Zombie far = spawn(Zombie.class, 30);
        for (Zombie zombie : List.of(near, far)) {
            ((LivingEntityMock) zombie).registerAttribute(Attribute.FOLLOW_RANGE);
            zombie.getAttribute(Attribute.FOLLOW_RANGE).setBaseValue(35);
        }
        assertTrue(isNoticed(near, TargetReason.CLOSEST_PLAYER));
        assertFalse(isNoticed(far, TargetReason.CLOSEST_PLAYER));
        assertTrue(isNoticed(far, TargetReason.TARGET_ATTACKED_ENTITY), "Whoever is hit knows who did it");
    }

    @Test
    void theVeilHidesForAMoment() {
        give(player, "void", 4);
        Zombie zombie = spawn(Zombie.class, 2);
        zombie.setTarget(player);
        attack(zombie, 12, 6);
        assertNull(zombie.getTarget());
        assertNotNull(player.getPotionEffect(PotionEffectType.INVISIBILITY), "For players");
        assertFalse(isNoticed(zombie, TargetReason.CLOSEST_PLAYER));
        ticks(80);
        assertTrue(isNoticed(zombie, TargetReason.CLOSEST_PLAYER));
    }

    // Small effects

    @Test
    void darknessWearsOffSooner() {
        give(player, "void", 0);
        player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 200, 0),
                EntityPotionEffectEvent.Cause.WARDEN);
        assertEquals(100, player.getPotionEffect(PotionEffectType.DARKNESS).getDuration());
        player.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 200, 0),
                EntityPotionEffectEvent.Cause.ATTACK);
        assertEquals(200, player.getPotionEffect(PotionEffectType.POISON).getDuration());
    }

    @Test
    void theWildEatsLessAndHealsMore() {
        give(player, "wild", 5);
        EntityExhaustionEvent hunger = new EntityExhaustionEvent(player,
                EntityExhaustionEvent.ExhaustionReason.SPRINT, 1);
        hunger.callEvent();
        assertEquals(0.7, hunger.getExhaustion(), 1e-6);
        EntityRegainHealthEvent food = new EntityRegainHealthEvent(player, 1,
                EntityRegainHealthEvent.RegainReason.SATIATED);
        food.callEvent();
        assertEquals(1.3, food.getAmount(), 1e-6);
        EntityRegainHealthEvent potion = new EntityRegainHealthEvent(player, 1,
                EntityRegainHealthEvent.RegainReason.MAGIC);
        potion.callEvent();
        assertEquals(1, potion.getAmount());
    }

    @Test
    void pearlsAreReadySooner() {
        give(player, "end", 2);
        assertEquals(12, pearl(20));
        assertEquals(300, pearl(300), "That is the rule of another plugin");
    }

    private int pearl(int cooldown) {
        PlayerItemCooldownEvent event = new PlayerItemCooldownEvent(player, Material.ENDER_PEARL,
                NamespacedKey.minecraft("ender_pearl"), cooldown);
        event.callEvent();
        return event.getCooldown();
    }

    /** Every ability of every Path is on for a while, next to creatures and under attack. */
    @Test
    void everyPathRunsWithoutErrors() {
        spawn(Zombie.class, 3);
        spawn(Cow.class, 4);
        for (String path : configuration().paths().keySet()) {
            for (int tier = 0; tier <= 5; tier++) {
                give(player, path, tier);
                attack(10, 6);
                simulate(player).simulateSprint(true);
                simulate(player).simulateSneak(true);
                new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
                ticks(21 * 20);
                simulate(player).simulateSneak(false);
                simulate(player).simulateSprint(false);
                assertEquals(List.of(), errors, path + " " + tier);
            }
        }
    }
}
