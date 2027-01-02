package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Location;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Zombie;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** How the End gets away, comes back, and strikes after it. */
class EscapeTest extends PluginTestBase {

    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private Location far(int tier) {
        give(player, "end", tier);
        Location start = player.getLocation();
        start.setYaw(-90);
        start.setPitch(0);
        player.teleport(start);
        press();
        return start;
    }

    private double distance(Location place) {
        return player.getLocation().distance(place);
    }

    @Test
    void theStepCanBeTakenBack() {
        Location start = far(1);
        assertEquals("Far Step · press again within 5s to return", actionBar(player));
        assertEquals(12, distance(start), 1);
        Location there = player.getLocation();
        press();
        assertEquals(there, player.getLocation(), "Twice by accident");
        ticks(10);
        Zombie near = player.getWorld().spawn(there.clone().add(2, 0, 0), Zombie.class);
        player.setVelocity(player.getVelocity().setX(1));
        actionBar(player);
        press();
        assertEquals(0, distance(start), 0.01);
        assertEquals("Far Step", actionBar(player));
        assertEquals(0, player.getVelocity().length());
        assertEquals(20, near.getHealth(), "It is for getting away");
        press();
        assertEquals(0, distance(start), 0.01, "Only once");
        assertTrue(actionBar(player).startsWith("Far Step is ready in "));
    }

    @Test
    void theWayBackCloses() {
        Location start = far(1);
        ticks(5 * 20);
        press();
        assertEquals(12, distance(start), 1, "Too late");

        ticks(8 * 20);
        player.teleport(start);
        press();
        ticks(20);
        plugin.platform.safe = false;
        press();
        assertEquals(12, distance(start), 1, "Somebody has closed it");
        plugin.platform.safe = true;
        press();
        assertEquals(0, distance(start), 0.01, "It was not used up");
    }

    @Test
    void theWayBackIsForgotten() {
        Location start = far(1);
        ticks(10);
        player.teleport(start.clone().add(200, 0, 0));
        press();
        assertEquals(200, distance(start), 0.01, "Somebody brought the player elsewhere");

        player.teleport(start);
        ticks(8 * 20);
        press();
        ticks(10);
        player.teleport(server.addSimpleWorld("elsewhere").getSpawnLocation());
        player.teleport(start.clone().add(20, 0, 0));
        press();
        assertEquals(20, distance(start), 0.01, "Been in another world");

        player.teleport(start);
        ticks(8 * 20);
        press();
        leave(player);
        rejoin(player);
        Location here = player.getLocation();
        ticks(10);
        press();
        assertEquals(here, player.getLocation(), "Left");

        ticks(8 * 20);
        press();
        player.setHealth(0);
        player.respawn();
        here = player.getLocation();
        ticks(10);
        press();
        assertNotEquals(start, here);
    }

    @Test
    void whoeverIsHeldCannotReturn() {
        Location start = far(1);
        PlayerMock frost = join("Frost");
        frost.teleport(player.getLocation().add(3, 0, 0));
        give(frost, "frost", 1);
        ticks(10);
        frost.setSneaking(true);
        new PlayerSwapHandItemsEvent(frost, ItemStack.empty(), ItemStack.empty()).callEvent();
        press();
        assertEquals(12, distance(start), 1);
    }

    @Test
    void theLongStepReplacesTheFarOne() {
        Location start = far(4);
        assertEquals("Long Step · press again within 6s to return", actionBar(player));
        assertEquals(18, distance(start), 1);
    }

    /** Whoever is blind cannot start to sprint, and that is what the fast ones need. */
    @Test
    void theRiftStopsWhoeverHunts() {
        int[] blind = {0, 0, 0, 50, 60, 60};
        for (int tier = 3; tier <= 5; tier++) {
            give(player, "end", tier);
            ticks(61 * 20);
            player.setHealth(5);
            PlayerMock hunter = join("Hunter" + tier);
            hunter.teleport(player.getLocation().add(3, 0, 0));
            Zombie zombie = spawn(Zombie.class, 20);
            zombie.setTarget(player);
            // Backstep would be the first
            player.setSneaking(true);
            Location start = player.getLocation();
            hurt(player, DamageType.PLAYER_ATTACK, hunter, 1);
            ticks(1);
            player.setSneaking(false);
            assertTrue(distance(start) > 3, "Tier " + tier);
            assertTrue(hunter.getPotionEffect(PotionEffectType.BLINDNESS).getDuration() >= blind[tier] - 2);
            assertNull(zombie.getTarget(), "Creatures lose the player");
            zombie.remove();
            leave(hunter);
        }
    }

    /** With every other place in sight, only the one around the corner is good. */
    @Test
    void theRiftLeadsOutOfSight() {
        give(player, "end", 5);
        ticks(61 * 20);
        PlayerMock hunter = join("Hunter");
        Location start = player.getLocation();
        hunter.teleport(start.clone().add(-3, 0, 0));
        Location eyes = hunter.getEyeLocation();
        // A wall to the north that only the hunter cannot look past
        plugin.platform.sight = (from, to) -> from.distanceSquared(eyes) > 0.01 || to.getZ() > start.getZ() - 5;
        player.setHealth(5);
        player.setSneaking(true);
        hurt(player, DamageType.PLAYER_ATTACK, hunter, 1);
        ticks(1);
        assertTrue(player.getLocation().getZ() <= start.getZ() - 5, "Behind the wall");
        assertTrue(distance(start) <= 32);
    }

    @Test
    void theBladeIsSharperAfterATeleport() {
        give(player, "end", 2);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(10, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10));
        player.teleport(player.getLocation().add(0.5, 0, 0), TeleportCause.ENDER_PEARL);
        zombie.setHealth(20);
        zombie.setNoDamageTicks(0);
        assertEquals(11, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        ticks(3 * 20 + 1);
        zombie.setHealth(20);
        assertEquals(10, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10));
        player.teleport(player.getLocation().add(0.5, 0, 0), TeleportCause.COMMAND);
        zombie.setHealth(20);
        assertEquals(10, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10), "Only what folds space");

        give(player, "end", 4);
        player.teleport(player.getLocation().add(0.5, 0, 0), TeleportCause.ENDER_PEARL);
        zombie.setHealth(20);
        assertEquals(11.5, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        give(player, "void", 4);
        assertFalse(plugin.abilities().damageDealt(player, zombie) > 1.1);
    }
}
