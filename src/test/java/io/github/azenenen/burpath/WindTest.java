package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Objects;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** The Storm is more than lightning: its wind moves others, and lightning is stronger in the air. */
class WindTest extends PluginTestBase {

    /** Where everybody stands at first. */
    private static final double FLOOR = 5;

    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private Zombie zombie(double distance) {
        return sturdy(Zombie.class, distance);
    }

    private <T extends LivingEntity> T sturdy(Class<T> type, double distance) {
        T one = spawn(type, distance);
        Objects.requireNonNull(one.getAttribute(Attribute.MAX_HEALTH)).setBaseValue(200);
        one.setHealth(200);
        ((EntityMock) one).setOnGround(true);
        return one;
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

    /** Moves everybody like Minecraft does, because the simulated server does not. */
    private void drift(int ticks, LivingEntity... all) {
        for (int i = 0; i < ticks; i++) {
            ticks(1);
            for (LivingEntity one : all) {
                Vector way = one.getVelocity();
                Location place = one.getLocation().add(way);
                boolean lands = place.getY() <= FLOOR;
                place.setY(Math.max(FLOOR, place.getY()));
                one.teleport(place);
                ((EntityMock) one).setOnGround(lands);
                one.setVelocity(new Vector(way.getX() * 0.91, lands ? 0 : (way.getY() - 0.08) * 0.98,
                        way.getZ() * 0.91));
            }
        }
    }

    private static double height(LivingEntity one) {
        return one.getLocation().getY() - FLOOR;
    }

    private PlayerMock rival(double distance) {
        PlayerMock rival = join("Rival" + server.getOnlinePlayers().size());
        rival.teleport(player.getLocation().add(0, 0, distance));
        rival.setOnGround(true);
        return rival;
    }

    /** Presses the key and lands far away. */
    private void leap() {
        press();
        player.teleport(player.getLocation().add(25, 0, 0));
    }

    @Test
    void theTornadoLiftsEverybody() {
        give(player, "storm", 1);
        Location start = player.getLocation();
        Zombie zombie = zombie(2);
        // Nothing else can push it.
        IronGolem golem = sturdy(IronGolem.class, 4);
        resist(golem, 1);
        PlayerMock rival = rival(3);
        Warden boss = spawn(Warden.class, 3);
        leap();
        for (int i = 0; i < 35; i++) {
            drift(1, zombie, golem, rival);
        }
        double lowest = 0;
        for (int i = 35; i < 59; i++) {
            double before = height(rival);
            drift(1, zombie, golem, rival);
            lowest = Math.min(lowest, height(rival) - before);
            for (LivingEntity one : List.of(zombie, golem, rival)) {
                assertTrue(height(one) > 15 && height(one) < 19, one.getType() + " at " + height(one));
                assertTrue(one.getLocation().distance(start.clone().add(0, height(one), 0)) < 5);
            }
        }
        assertTrue(lowest < -0.04, "Minecraft throws out whoever only hangs in the air: " + lowest);
        assertEquals(0, lift(boss), "Not a boss");
        assertTrue(boss.getHealth() < 500);
        drift(60, zombie, golem, rival);
        assertEquals(0, height(zombie));
        assertEquals(0, height(golem));
        assertEquals(0, height(rival));
    }

    @Test
    void lightningStrikesWhereThePlayerWas() {
        give(player, "storm", 1);
        Zombie caught = zombie(3);
        Zombie there = zombie(25);
        leap();
        drift(59, caught, there);
        // On the ground, and then five times in the air.
        assertEquals(200 - 2 - 2.5 - 5 * 2.5 * 1.3, caught.getHealth(), 1e-9);
        assertEquals(6, plugin.platform.lightning);
        assertEquals(200, there.getHealth(), "Nothing happens where the player lands");
        assertEquals(0, height(there));
        // It is over.
        drift(40, caught);
        assertEquals(200 - 2 - 2.5 - 5 * 2.5 * 1.3, caught.getHealth(), 1e-9);
        assertEquals(0, height(caught));
    }

    @Test
    void whoeverRunsIntoTheTornadoIsCaughtAsWell() {
        give(player, "storm", 1);
        Zombie late = zombie(12);
        leap();
        drift(20, late);
        assertEquals(0, height(late));
        assertEquals(200, late.getHealth());
        late.teleport(late.getLocation().add(-9, 0, 0));
        drift(35, late);
        assertTrue(height(late) > 12);
        assertTrue(late.getHealth() < 200 - 2 - 2.5 * 3);
    }

    @Test
    void theCycloneIsLarger() {
        give(player, "storm", 4);
        Zombie zombie = zombie(7);
        leap();
        drift(50, zombie);
        assertTrue(height(zombie) > 21, "At " + height(zombie));
        assertTrue(Math.hypot(zombie.getLocation().getX() - player.getLocation().getX() + 25,
                zombie.getLocation().getZ() - player.getLocation().getZ()) < 4, "To the middle");
    }

    @Test
    void theTornadoStandsOnTheGround() {
        give(player, "storm", 1);
        Zombie zombie = zombie(2);
        raise(player, 4);
        leap();
        drift(50, zombie);
        assertTrue(height(zombie) > 15 && height(zombie) < 19, "At " + height(zombie));
    }

    @Test
    void theTornadoEndsWithThePlayer() {
        give(player, "storm", 1);
        Zombie zombie = zombie(3);
        leap();
        drift(20, zombie);
        leave(player);
        double health = zombie.getHealth();
        drift(60, zombie);
        assertEquals(0, height(zombie));
        assertEquals(health, zombie.getHealth());
    }

    @Test
    void whoeverStandsFirmResistsTheTornado() {
        give(player, "storm", 1);
        PlayerMock heavy = rival(3);
        resist(heavy, 1);
        PlayerMock half = rival(2);
        resist(half, 0.5);
        leap();
        drift(8, heavy, half);
        assertEquals(0, height(heavy));
        assertTrue(heavy.getHealth() < 20, "Lightning strikes them all the same");
        assertTrue(height(half) > 2 && height(half) < 5, "At " + height(half));
        // They fall like everybody else if it is not because of the tornado.
        assertEquals(12, fall(heavy, 12));
    }

    private static double fall(LivingEntity one, double damage) {
        return land(one, null, DamageCause.FALL, DamageSource.builder(DamageType.FALL).build(), damage).getDamage();
    }

    @Test
    void playersFallOutOfItWithoutDying() {
        give(player, "storm", 1);
        PlayerMock rival = rival(3);
        Zombie zombie = zombie(3);
        leap();
        drift(59, rival, zombie);
        drift(5, rival, zombie);
        assertTrue(height(rival) > 5);
        assertEquals(3, fall(rival, 15));
        assertEquals(1, fall(rival, 1));
        assertEquals(15, fall(zombie, 15), "Creatures fall like always");
        drift(60, rival);
        assertEquals(15, fall(rival, 15), "Only the fall out of it");
    }

    /** Also if it went straight up, and slow falling is over long before. */
    @Test
    void theLeapEndsSoftly() {
        give(player, "storm", 1);
        player.setOnGround(true);
        player.setRotation(0, -90);
        press();
        assertEquals(2.2, lift(player), 1e-9);
        drift(35, player);
        assertTrue(height(player) > 10, "At " + height(player));
        assertTrue(new EntityToggleGlideEvent(player, true).callEvent(), "The player can open their wings");
        assertFalse(plugin.abilities().powers().whirls().isCarried(player));
        assertTrue(land(player, null, DamageCause.FALL, DamageSource.builder(DamageType.FALL).build(), 18)
                .isCancelled());
        drift(40, player);
        assertEquals(0, height(player));
        assertEquals(18, fall(player, 18), "Only after the leap");
    }

    @Test
    void nobodyFliesInTheTornado() {
        give(player, "storm", 1);
        PlayerMock glider = rival(3);
        raise(glider, 2);
        glider.setGliding(true);
        leap();
        drift(10, glider);
        assertFalse(glider.isGliding());
        assertTrue(glider.getHealth() < 20 - 1, "Lightning finds them");
        assertFalse(new EntityToggleGlideEvent(glider, true).callEvent());
        drift(60, glider);
        assertTrue(new EntityToggleGlideEvent(glider, true).callEvent(), "It is over");
    }

    @Test
    void whoeverGetsAwayIsFree() {
        give(player, "storm", 1);
        PlayerMock pearl = rival(3);
        PlayerMock creative = rival(2);
        Zombie dead = zombie(2);
        leap();
        drift(20, pearl, creative, dead);
        pearl.teleport(pearl.getLocation().add(0, 0, 15));
        creative.setGameMode(GameMode.CREATIVE);
        dead.setHealth(0);
        double health = pearl.getHealth();
        drift(10, pearl, creative);
        assertTrue(lift(pearl) < 0);
        assertTrue(lift(creative) < 0);
        assertEquals(health, pearl.getHealth());
        // Its wind does not leave anything behind, whatever happens to whom it has carried.
        leave(pearl);
        plugin.abilities().powers().clear();
        assertFalse(plugin.abilities().powers().whirls().isCarried(creative));
    }

    /** They only go along, or they would fall off. */
    @Test
    void ridersStayOnTheirMount() {
        give(player, "storm", 1);
        Zombie rider = zombie(2);
        Zombie mount = zombie(2);
        mount.addPassenger(rider);
        leap();
        ticks(4);
        assertEquals(1, lift(mount), 1e-9);
        assertEquals(mount, rider.getVehicle());
        assertEquals(0, rider.getVelocity().length());
    }

    @Test
    void mistakesInTheTornadoAreReported() throws Exception {
        change("abilities.yml", "tornado: {height: 18, fall-damage-players: 3}", "tornado: {height: 100, speed: 3}");
        console("burpath admin reload");
        String all = String.join("\n", warnings);
        for (String part : List.of("height must be a number from 2 to 64", "speed is not a known setting")) {
            assertTrue(all.replace(": ", " ").contains(part), part + " in\n" + all);
        }
        warnings.clear();
        change("abilities.yml", "tornado: {height: 100, speed: 3}\n      effects:", "tornado: {height: 18}\n      x:");
        console("burpath admin reload");
        assertTrue(String.join("\n", warnings).contains("nothing else tells the tornado whom to carry"));
    }

    /** Every wind of the Storm moves them, and not only the one of the tornado. */
    @Test
    void golemsFeelTheWind() {
        give(player, "storm", 2);
        IronGolem golem = sturdy(IronGolem.class, 2);
        resist(golem, 1);
        hit(golem, 2);
        assertEquals(0.7, lift(golem), 1e-9);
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
        ticks(5);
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
        ticks(5);
        assertEquals(0, lift(friend));
        assertEquals(20, friend.getHealth());
        assertEquals(place, friend.getLocation());
    }
}
