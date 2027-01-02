package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Fliers;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Bee;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Whoever flies is not safe from the Echo, and never stays stuck in the air because of it. */
class SkyTest extends PluginTestBase {

    private Fliers fliers() {
        return plugin.abilities().powers().fliers();
    }

    private boolean isHeld(LivingEntity who) {
        return plugin.abilities().powers().holds().isHeld(who);
    }

    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private PlayerMock rival(double x, double up) {
        PlayerMock rival = join("Rival");
        rival.teleport(player.getLocation().add(x, up, 0));
        rival.setOnGround(up == 0);
        return rival;
    }

    private PlayerMock glider(double x, double up) {
        PlayerMock glider = rival(x, up);
        glider.setGliding(true);
        return glider;
    }

    private static boolean canGlide(Player who) {
        return new EntityToggleGlideEvent(who, true).callEvent();
    }

    /** Moves somebody as their client would, and returns where the server lets them be. */
    private static Location move(PlayerMock who, double x, double y) {
        PlayerMoveEvent event = new PlayerMoveEvent(who, who.getLocation(), who.getLocation().add(x, y, 0));
        event.callEvent();
        return event.getTo().clone().subtract(who.getLocation());
    }

    @SuppressWarnings("UnstableApiUsage")
    private static EntityDamageEvent falls(PlayerMock who) {
        return land(who, null, DamageCause.FALL, DamageSource.builder(DamageType.FALL).build(), 5);
    }

    @Test
    void theSilenceBringsGlidersDown() {
        give(player, "echo", 5);
        PlayerMock glider = glider(9, 9);
        PlayerMock walker = join("Walker");
        walker.teleport(player.getLocation().add(9, 0, 0));
        walker.setOnGround(true);
        fight(glider, 7 * 20);
        assertTrue(isHeld(glider), "Further away than others, because they fly");
        assertFalse(isHeld(walker));
        assertFalse(glider.isGliding());
        assertTrue(glider.getVelocity().getY() < -0.5, "Down to the ground");
        assertEquals(0, glider.getVelocity().getX());
        assertFalse(canGlide(glider));
    }

    /** Putting them back with every step would stop the fall. */
    @Test
    void whoeverIsStunnedInTheAirStillFalls() {
        give(player, "echo", 1);
        PlayerMock glider = glider(5, 9);
        press();
        assertTrue(isHeld(glider));
        assertEquals(new Vector(0.1, -0.9, 0), move(glider, 0.1, -0.9).toVector(), "Nobody interrupts the fall");
        assertEquals(new Vector(0, -0.9, 0), move(glider, 1.5, -0.9).toVector(), "They cannot fly on");
        assertEquals(new Vector(), move(glider, 0, 1).toVector(), "Nor rise");
        assertTrue(falls(glider).isCancelled(), "It is not their fault");

        glider.teleport(player.getLocation().add(5, 0, 0));
        glider.setOnGround(true);
        ticks(2);
        assertFalse(fliers().isSinking(glider));
        assertEquals(new Vector(), move(glider, 0.1, 0).toVector(), "On the ground they stand still");
        assertFalse(falls(glider).isCancelled(), "From now on they fall as always");
    }

    @Test
    void nobodyIsGroundedForLong() {
        give(player, "echo", 1);
        PlayerMock glider = glider(17, 9);
        PlayerMock far = join("Far");
        far.teleport(player.getLocation().add(21, 9, 0));
        far.setOnGround(false);
        far.setGliding(true);
        press();
        assertEquals("You cannot move for 2s", actionBar(glider), "Rounded up");
        assertEquals(10, glider.getHealth());
        assertTrue(far.isGliding(), "Out of reach");
        ticks(31);
        assertFalse(isHeld(glider));
        actionBar(glider);
        assertFalse(canGlide(glider), "The wings take longer");
        assertTrue(actionBar(glider).startsWith("You cannot fly for "));
        ticks(50);
        assertTrue(canGlide(glider));
        assertEquals(0, glider.getFallDistance());
        glider.setVelocity(new Vector(1, 0, 0));
        ticks(5);
        assertEquals(1, glider.getVelocity().getX(), "Nobody pulls them down any more");
    }

    @Test
    void everyWayToFlyIsClosed() {
        give(player, "echo", 1);
        PlayerMock flier = rival(6, 9);
        flier.setAllowFlight(true);
        flier.setFlying(true);
        press();
        assertFalse(flier.isFlying());
        assertFalse(new PlayerToggleFlightEvent(flier, true).callEvent());
        assertFalse(new PlayerRiptideEvent(flier, ItemStack.of(Material.TRIDENT), new Vector()).callEvent());
        assertTrue(new EntityToggleGlideEvent(flier, false).callEvent(), "Landing is always fine");
        assertTrue(canGlide(player));
    }

    /** Far below is nothing, and falling for seconds would kill them. */
    @Test
    void nobodyIsPulledIntoTheVoid() {
        give(player, "echo", 1);
        PlayerMock glider = glider(5, 9);
        Location place = glider.getLocation();
        for (int y = place.getBlockY(); y >= place.getWorld().getMinHeight(); y--) {
            place.getWorld().getBlockAt(place.getBlockX(), y, place.getBlockZ()).setType(Material.AIR);
        }
        press();
        ticks(1);
        assertFalse(glider.isGliding());
        assertTrue(glider.getVelocity().getY() > -0.2, "Slowly");
    }

    @Test
    void creaturesInTheAirAreReachedAsWell() {
        give(player, "echo", 5);
        Phantom phantom = player.getWorld().spawn(player.getLocation().add(9, 9, 0), Phantom.class);
        ((EntityMock) phantom).setOnGround(false);
        Zombie zombie = spawn(Zombie.class, 9);
        ((EntityMock) zombie).setOnGround(true);
        fight(zombie, 7 * 20);
        assertFalse(phantom.hasAI());
        assertTrue(zombie.hasAI(), "Too far away on foot");
    }

    /** A note is deadly, and the next bee farm is often closer than that. */
    @Test
    void peacefulFliersFarAwayAreSpared() {
        give(player, "echo", 1);
        Bee bee = player.getWorld().spawn(player.getLocation().add(9, 9, 0), Bee.class);
        ((EntityMock) bee).setOnGround(false);
        Phantom phantom = player.getWorld().spawn(player.getLocation().add(9, 9, 0), Phantom.class);
        ((EntityMock) phantom).setOnGround(false);
        press();
        assertFalse(bee.isDead());
        assertTrue(phantom.isDead());
    }

    @Test
    void arrowsBringGlidersDown() {
        give(player, "echo", 3);
        PlayerMock glider = glider(30, 20);
        hurt(glider, DamageType.ARROW, player, 2);
        ticks(1);
        assertFalse(glider.isGliding());
        assertFalse(isHeld(glider), "Only the wings");
        assertEquals("You cannot fly for 2s", actionBar(glider));
        assertTrue(glider.getAttribute(Attribute.MOVEMENT_SPEED).getValue() > 0);
        ticks(2 * 20 + 1);
        assertTrue(canGlide(glider));
    }

    @Test
    void nothingIsLeftAfterwards() {
        give(player, "echo", 1);
        PlayerMock glider = glider(5, 9);
        press();
        assertTrue(fliers().isDown(glider));
        leave(glider);
        assertFalse(fliers().isDown(glider), "Left");
        rejoin(glider);
        assertTrue(canGlide(glider));

        glider.teleport(player.getLocation().add(5, 9, 0));
        glider.setOnGround(false);
        glider.setGliding(true);
        glider.setHealth(20);
        ticks(40 * 20);
        press();
        assertTrue(fliers().isDown(glider));
        glider.teleport(server.addSimpleWorld("elsewhere").getSpawnLocation());
        assertFalse(fliers().isDown(glider), "Another world");

        glider.teleport(player.getLocation().add(5, 9, 0));
        glider.setHealth(20);
        ticks(40 * 20);
        press();
        assertTrue(fliers().isDown(glider));
        glider.setGameMode(GameMode.SPECTATOR);
        ticks(2);
        assertFalse(fliers().isDown(glider), "No longer part of the fight");
        glider.setGameMode(GameMode.SURVIVAL);

        glider.teleport(player.getLocation().add(5, 9, 0));
        glider.setHealth(20);
        ticks(40 * 20);
        press();
        assertTrue(fliers().isDown(glider));
        glider.setHealth(0);
        ticks(2);
        assertFalse(fliers().isDown(glider), "Dead");

        PlayerMock other = join("Other");
        other.teleport(player.getLocation().add(5, 0, 0));
        ticks(40 * 20);
        press();
        assertTrue(fliers().isDown(other));
        server.getPluginManager().disablePlugin(plugin);
        assertFalse(fliers().isDown(other), "The plugin stopped");
        assertTrue(other.getAttribute(Attribute.MOVEMENT_SPEED).getValue() > 0);
    }
}
