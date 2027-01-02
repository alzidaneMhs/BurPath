package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityType;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;

/** Abilities that the player starts, what the Echo and the Tide got, and the particles of the final Tier. */
class ActiveAbilityTest extends PluginTestBase {

    /** Presses the key that swaps the hands. Returns whether the hands are swapped. */
    private boolean press(boolean sneaking) {
        player.setSneaking(sneaking);
        return new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
    }

    @Test
    void everyPathHasOneFromTheFirstTierOn() {
        for (String path : configuration().paths().keySet()) {
            for (int tier = 0; tier <= 5; tier++) {
                List<Ability> active = configuration().unlocked(path, tier).stream()
                        .filter(ability -> ability.type() == AbilityType.ACTIVE).toList();
                assertEquals(tier == 0 ? 0 : 1, active.size(), path + " " + tier);
            }
        }
    }

    @Test
    void allOfThemWork() {
        for (String path : configuration().paths().keySet()) {
            give(player, path, 1);
            Zombie zombie = spawn(Zombie.class, 3);
            player.setHealth(10);
            actionBar(player);
            String name = configuration().unlocked(path, 1).stream()
                    .filter(ability -> ability.type() == AbilityType.ACTIVE).findFirst().orElseThrow().name();
            assertFalse(press(true), path);
            String started = actionBar(player);
            assertEquals(path.equals("end") ? name + " · press again within 5s to return" : name, started);
            // It answers every time, not only once in a while.
            for (int i = 0; i < 2; i++) {
                assertFalse(press(true), path);
                String answer = actionBar(player);
                assertTrue(answer.startsWith(name + " is ready in "), answer);
            }
            zombie.remove();
            for (PotionEffect effect : List.copyOf(player.getActivePotionEffects())) {
                player.removePotionEffect(effect.getType());
            }
        }
    }

    @Test
    void theKeyWorksAsAlwaysOtherwise() {
        assertTrue(press(true), "No Path");
        give(player, "stone", 0);
        assertTrue(press(true), "Nothing to start yet");
        give(player, "stone", 1);
        assertTrue(press(false), "Not sneaking");
        actionBar(player);
        player.setGameMode(GameMode.SPECTATOR);
        assertTrue(press(true));
        assertEquals("", actionBar(player));
        player.setGameMode(GameMode.SURVIVAL);
        assertFalse(press(true));
        assertEquals("Bulwark", actionBar(player));
        console("burpath admin disable stone-bulwark");
        assertTrue(press(true), "Turned off");
    }

    @Test
    void anAbilityWithoutTargetsIsNotUsedUp() {
        give(player, "frost", 1);
        spawn(Cow.class, 8);
        actionBar(player);
        assertFalse(press(true));
        assertEquals("Frost Nova: no creature or player within 7 blocks", actionBar(player));
        Zombie zombie = spawn(Zombie.class, 2);
        press(true);
        assertEquals(3, zombie.getPotionEffect(PotionEffectType.SLOWNESS).getAmplifier());
        assertFalse(zombie.hasAI());
    }

    @Test
    void theStepGoesWhereThePlayerLooks() {
        give(player, "end", 1);
        Location start = player.getLocation();
        // To the west
        start.setYaw(90);
        start.setPitch(0);
        player.teleport(start);
        press(true);
        Location end = player.getLocation();
        assertEquals(-12, end.getX() - start.getX(), 1);
        assertEquals(0, end.getZ() - start.getZ(), 1);
        assertEquals(90, end.getYaw());
        ticks(15 * 20);
        plugin.platform.clear = false;
        actionBar(player);
        press(true);
        assertEquals(end, player.getLocation(), "Not through walls");
        assertEquals("Far Step has no effect right now", actionBar(player));
    }

    @Test
    void theLeapAlwaysLiftsThePlayer() {
        give(player, "storm", 1);
        Location down = player.getLocation();
        down.setPitch(80);
        player.teleport(down);
        press(true);
        assertTrue(player.getVelocity().getY() > 0.3);
        assertNotNull(player.getPotionEffect(PotionEffectType.SLOW_FALLING));
    }

    @Test
    void theLeapLeavesATornadoBehind() {
        give(player, "storm", 1);
        Zombie left = spawn(Zombie.class, 3);
        Zombie landing = spawn(Zombie.class, 12);
        press(true);
        assertEquals(20 - 2 - 2.5, left.getHealth(), "At once");
        player.teleport(player.getLocation().add(10, 0, 0));
        ticks(17);
        assertTrue(left.getVelocity().getY() > 0.7);
        assertEquals(20 - 2 - 2 * 2.5, left.getHealth());
        assertEquals(20, landing.getHealth());
        assertEquals(0, landing.getVelocity().length());
    }

    @Test
    void theNoteOfTheEchoKillsEveryCreatureUnlessOnlyHostileOnesAreWanted() throws Exception {
        configure("config.yml", "creatures: all", "creatures: hostile");
        give(player, "echo", 1);
        Zombie zombie = spawn(Zombie.class, 2);
        Cow cow = spawn(Cow.class, 2);
        Enderman calm = spawn(Enderman.class, 2);
        Enderman angry = spawn(Enderman.class, 2);
        angry.setTarget(player);
        double cowHealth = cow.getHealth();
        double calmHealth = calm.getHealth();
        press(true);
        assertTrue(zombie.isDead());
        assertEquals(cowHealth, cow.getHealth());
        assertEquals(calmHealth, calm.getHealth(), "It would only make trouble");
        assertTrue(angry.isDead());

        configure("config.yml", "creatures: hostile", "creatures: all");
        ticks(45 * 20);
        press(true);
        assertTrue(cow.isDead());
        assertTrue(calm.isDead());
    }

    @Test
    void theTidePutsOutFireWithoutEnemies() {
        give(player, "tide", 1);
        player.setFireTicks(100);
        press(true);
        assertEquals(0, player.getFireTicks());
        actionBar(player);
        press(true);
        assertTrue(actionBar(player).startsWith("Breaker is ready in"));
    }

    // Balance

    @Test
    void theEchoIsHurtLessInFights() {
        Zombie zombie = spawn(Zombie.class, 2);
        give(player, "echo", 1);
        assertEquals(10, hurt(player, DamageType.MOB_ATTACK, zombie, 10));
        give(player, "echo", 2);
        assertEquals(9, hurt(player, DamageType.MOB_ATTACK, zombie, 10));
        player.setHealth(20);
        give(player, "echo", 4);
        assertEquals(8.5, hurt(player, DamageType.MOB_ATTACK, zombie, 10), 1e-9);
        assertEquals(10, hurt(player, DamageType.FALL, null, 10));
    }

    @Test
    void theTideUsesTheRain() {
        give(player, "tide", 3);
        ticks(20);
        double dry = attribute(player, Attribute.MOVEMENT_SPEED);
        plugin.platform.rain = true;
        ticks(20);
        assertTrue(attribute(player, Attribute.MOVEMENT_SPEED) > dry);
        plugin.platform.rain = false;
        ticks(20);
        assertEquals(dry, attribute(player, Attribute.MOVEMENT_SPEED));
        give(player, "tide", 4);
        assertEquals(8.5 * 0.9, hurt(player, DamageType.MOB_ATTACK, spawn(Zombie.class, 2), 10), 1e-9);
        player.setHealth(20);
        assertEquals(8.5 * 0.9 * 0.75, hurt(player, DamageType.MOB_ATTACK, spawn(Drowned.class, 2), 10), 1e-9);
    }

    // The final Tier

    private List<Particle> particles() {
        plugin.platform.dots.clear();
        ticks(10);
        return plugin.platform.dots.stream().filter(dot -> dot.crowd().contains(player)).map(FakePlatform.Dot::particle)
                .toList();
    }

    @Test
    void theFinalTierGlowsALittle() throws Exception {
        give(player, "stone", 4);
        assertEquals(List.of(), particles());
        give(player, "stone", 5);
        List<Particle> lights = List.of(Particle.DUST_COLOR_TRANSITION, Particle.DUST_COLOR_TRANSITION,
                Particle.WAX_OFF);
        assertEquals(Stream.of(lights, lights).flatMap(List::stream).toList(), particles());
        player.setSneaking(true);
        assertEquals(List.of(), particles());
        player.setSneaking(false);
        player.setGameMode(GameMode.SPECTATOR);
        assertEquals(List.of(), particles());
        player.setGameMode(GameMode.SURVIVAL);
        configure("config.yml", "final-tier-glow: true", "final-tier-glow: false");
        assertEquals(List.of(), particles());
        configure("config.yml", "final-tier-glow: false", "final-tier-glow: true");
        configure("config.yml", "particles: true", "particles: false");
        assertEquals(List.of(), particles());
    }

    @Test
    void theGlowDoesNotGiveAwayWhoIsHidden() {
        var other = join("Other");
        give(other, "stone", 5);
        assertFalse(particles().isEmpty());
        player.hidePlayer(plugin, other);
        assertEquals(List.of(), particles());
    }
}
