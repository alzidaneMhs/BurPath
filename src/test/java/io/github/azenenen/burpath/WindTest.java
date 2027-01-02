package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** The Storm is more than lightning: its wind moves others, and lightning is stronger in the air. */
class WindTest extends PluginTestBase {

    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private Zombie zombie(double distance) {
        Zombie zombie = spawn(Zombie.class, distance);
        Objects.requireNonNull(zombie.getAttribute(Attribute.MAX_HEALTH)).setBaseValue(200);
        zombie.setHealth(200);
        ((EntityMock) zombie).setOnGround(true);
        return zombie;
    }

    private static void raise(LivingEntity one, double height) {
        one.teleport(one.getLocation().add(0, height, 0));
        ((EntityMock) one).setOnGround(false);
    }

    private void hit(LivingEntity target, int times) {
        for (int i = 0; i < times; i++) {
            target.setNoDamageTicks(0);
            hurt(target, DamageType.PLAYER_ATTACK, player, 1);
            ticks(1);
        }
    }

    private static void resist(LivingEntity one, double knockback) {
        one.registerAttribute(Attribute.KNOCKBACK_RESISTANCE);
        Objects.requireNonNull(one.getAttribute(Attribute.KNOCKBACK_RESISTANCE)).setBaseValue(knockback);
    }

    private static double lift(LivingEntity one) {
        return one.getVelocity().getY();
    }

    @Test
    void theSecondBlowThrowsThemUp() {
        give(player, "storm", 2);
        Zombie zombie = zombie(2);
        hit(zombie, 1);
        assertTrue(lift(zombie) < 0.5);
        hit(zombie, 1);
        assertEquals(0.7, lift(zombie), 1e-9);
        zombie.setVelocity(new Vector());
        hit(zombie, 3);
        assertEquals(0, lift(zombie), "Only every few seconds");
        ticks(5 * 20);
        hit(zombie, 2);
        assertEquals(0.7, lift(zombie), 1e-9);
    }

    @Test
    void lightningIsStrongerInTheAir() {
        give(player, "storm", 1);
        Zombie low = zombie(2);
        hit(low, 3);
        assertEquals(200 - 3 - 10, low.getHealth(), 1e-9);
        ticks(2 * 20);
        raise(low, 0.5);
        low.setHealth(200);
        hit(low, 3);
        assertEquals(200 - 3 - 10, low.getHealth(), 1e-9, "Not with every hop");
        ticks(2 * 20);
        raise(low, 1.5);
        low.setHealth(200);
        hit(low, 3);
        assertEquals(200 - 3 - 13, low.getHealth(), 1e-9);
        // In the water
        ticks(2 * 20);
        low.getLocation().getBlock().setType(Material.WATER);
        low.setHealth(200);
        hit(low, 3);
        assertEquals(200 - 3 - 10, low.getHealth(), 1e-9);
    }

    @Test
    void whoeverStandsFirmResistsTheWind() {
        give(player, "storm", 1);
        Zombie heavy = zombie(3);
        resist(heavy, 1);
        Zombie half = zombie(4);
        resist(half, 0.5);
        Zombie light = zombie(2);
        Warden boss = spawn(Warden.class, 3);
        press();
        assertEquals(0, lift(heavy));
        assertEquals(0.4, lift(half), 1e-9);
        assertEquals(0.8, lift(light), 1e-9);
        assertEquals(0, lift(boss), "Not a boss");
        assertTrue(boss.getHealth() < 500);
    }

    @Test
    void theWindGivesNobodyWings() {
        give(player, "storm", 1);
        PlayerMock glider = join("Glider");
        glider.teleport(player.getLocation().add(2, 2, 0));
        glider.setOnGround(false);
        glider.setGliding(true);
        press();
        assertEquals(17, glider.getHealth());
        assertEquals(0, lift(glider));
        player.teleport(player.getLocation().add(-10, 0, 0));
        ticks(10);
        assertEquals(17 - 4 * 1.3, glider.getHealth(), 1e-9, "But lightning finds them");
    }

    @Test
    void theWhirlwindPullsEverybodyIn() {
        give(player, "storm", 4);
        Zombie near = zombie(10 + 4);
        Zombie far = zombie(10 + 8);
        press();
        player.teleport(player.getLocation().add(10, 0, 0));
        ticks(17);
        assertTrue(near.getVelocity().getX() < -0.4, "To the middle");
        assertEquals(0.5, lift(near), 1e-9);
        assertEquals(0, far.getVelocity().length());
        double health = near.getHealth();
        assertEquals(200 - 1 - 5, health, 1e-9);
        // The player can go on, and the whirlwind stays.
        player.teleport(player.getLocation().add(30, 0, 0));
        raise(near, 4);
        near.setVelocity(new Vector());
        ticks(20);
        assertEquals(0, lift(near), "High enough");
        assertTrue(near.getVelocity().getX() < -0.4);
        assertTrue(near.getHealth() <= health - 5 * 1.3);
        ticks(2 * 20);
        near.setVelocity(new Vector());
        health = near.getHealth();
        ticks(20);
        assertEquals(0, near.getVelocity().length(), "It is over");
        assertEquals(health, near.getHealth());
    }

    @Test
    void theWhirlwindEndsWithThePlayer() {
        give(player, "storm", 4);
        Zombie zombie = zombie(4);
        press();
        ticks(17);
        leave(player);
        zombie.setVelocity(new Vector());
        double health = zombie.getHealth();
        ticks(20);
        assertEquals(0, zombie.getVelocity().length());
        assertEquals(health, zombie.getHealth());
    }

    /** They are held by ice or sound, and the wind must not free them. */
    @Test
    void whoeverIsHeldStaysWhereTheyAre() {
        give(player, "storm", 1);
        Zombie zombie = zombie(3);
        PlayerMock frost = join("Frost");
        frost.teleport(player.getLocation().add(3, 0, 0));
        give(frost, "frost", 1);
        frost.setSneaking(true);
        new PlayerSwapHandItemsEvent(frost, ItemStack.empty(), ItemStack.empty()).callEvent();
        frost.setSneaking(false);
        assertTrue(plugin.abilities().powers().holds().isHeld(zombie));
        press();
        assertEquals(0, lift(zombie));
    }

    /** Passing somebody throws them aside, but only in a fight. */
    @Test
    void theSlipstreamThrowsThemAside() {
        give(player, "storm", 4);
        Zombie zombie = zombie(2);
        simulate(player).simulateSprint(true);
        ticks(9);
        assertEquals(0, lift(zombie));
        simulate(player).simulateSprint(false);
        ticks(20 * 20);
        fight(zombie, 1);
        simulate(player).simulateSprint(true);
        ticks(9);
        assertEquals(0.5, lift(zombie), 1e-9);
    }

    @Test
    void theWindPassesOverFriends() {
        give(player, "storm", 1);
        PlayerMock friend = join("Friend");
        friend.teleport(player.getLocation().add(2, 0, 0));
        friend.setOnGround(true);
        var team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("wind");
        team.setAllowFriendlyFire(false);
        team.addEntry(player.getName());
        team.addEntry(friend.getName());
        Location place = friend.getLocation();
        press();
        assertEquals(0, lift(friend));
        assertEquals(20, friend.getHealth());
        assertEquals(place, friend.getLocation());
    }
}
