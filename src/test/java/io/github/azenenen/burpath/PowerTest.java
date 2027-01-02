package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.List;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Cow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wither;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.entity.ZombieVillagerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** What the strongest abilities do to creatures, to other players and to the world, and that all of it ends. */
class PowerTest extends PluginTestBase {

    /** What a Solar Flare does, with the 10% more of the Path. */
    private static final double FLARE = 8.8;

    /** Starts the active ability. */
    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private PlayerMock rival(double distance) {
        PlayerMock rival = join("Rival");
        rival.teleport(player.getLocation().add(distance, 0, 0));
        return rival;
    }

    /** Lets somebody hit the player and waits for what that triggers. */
    private void attackedBy(LivingEntity attacker, double damage) {
        hurt(player, attacker instanceof Player ? DamageType.PLAYER_ATTACK : DamageType.MOB_ATTACK, attacker, damage);
        ticks(1);
    }

    private boolean canMove(PlayerMock who) {
        Location from = who.getLocation();
        PlayerMoveEvent event = new PlayerMoveEvent(who, from, from.clone().add(1, 0, 0));
        event.callEvent();
        return event.getTo().getX() != from.getX();
    }

    private boolean canHit(PlayerMock who) {
        return new PrePlayerAttackEntityEvent(who, player, true).callEvent();
    }

    /** Blocks that show who is held. Everything else that is drawn is only decoration. */
    private long displays() {
        return player.getWorld().getEntitiesByClass(BlockDisplay.class).stream()
                .filter(display -> plugin.platform.crowds.get(display) == null).count();
    }

    private WorldMock world() {
        return (WorldMock) player.getWorld();
    }

    private Block below(double x) {
        return player.getLocation().add(x, -1, 0).getBlock();
    }

    // Whom abilities reach

    @Test
    void theFlareReachesEverybodyAround() {
        give(player, "sun", 1);
        Zombie near = spawn(Zombie.class, 3);
        Zombie behind = spawn(Zombie.class, -5);
        Zombie far = spawn(Zombie.class, 12);
        Cow cow = spawn(Cow.class, 2);
        PlayerMock rival = rival(4);
        press();
        for (LivingEntity target : List.of(near, behind, rival, cow)) {
            assertEquals(20 - FLARE, target.getHealth(), 0.001);
            assertTrue(target.getFireTicks() >= 6 * 20);
        }
        assertTrue(near.getVelocity().getX() > 1);
        assertTrue(behind.getVelocity().getX() < -1, "Away from the player");
        assertEquals(20, far.getHealth());
        assertTrue(player.getFireTicks() <= 0);
    }

    @Test
    void playersCanBeSafe() throws Exception {
        give(player, "sun", 1);
        PlayerMock rival = rival(3);
        Team team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("friends");
        team.addEntry(player.getName());
        press();
        assertEquals(20 - FLARE, rival.getHealth(), 0.001, "Only one of them is in the team");

        team.addEntry(rival.getName());
        assertUntouched(rival);
        team.unregister();
        configure("config.yml", "area-abilities: true", "area-abilities: false");
        assertUntouched(rival);
        configure("config.yml", "area-abilities: false", "area-abilities: true");
        configure("abilities.yml", "  name: Solar Flare\n", "  name: Solar Flare\n  pvp: false\n");
        assertUntouched(rival);
        configure("abilities.yml", "  pvp: false\n", "");
        world().setGameRule(GameRules.PVP, false);
        assertUntouched(rival);
        world().setGameRule(GameRules.PVP, true);
        rival.setGameMode(GameMode.CREATIVE);
        assertUntouched(rival);
        rival.setGameMode(GameMode.SURVIVAL);
        ticks(45 * 20);
        press();
        assertEquals(20 - FLARE, rival.getHealth(), 0.001);
    }

    private void assertUntouched(PlayerMock rival) {
        ticks(45 * 20);
        rival.setHealth(20);
        rival.setFireTicks(0);
        press();
        assertEquals(20, rival.getHealth());
        assertEquals(0, rival.getFireTicks());
    }

    // Sun

    @Test
    void theUndyingFlameOnlyFearsWater() {
        give(player, "sun", 5);
        Zombie zombie = spawn(Zombie.class, 2);
        PlayerMock rival = rival(2);
        attackedBy(zombie, 1);
        ticks(20);
        attackedBy(rival, 1);
        for (int i = 0; i < 30; i++) {
            for (LivingEntity burning : List.of(zombie, rival)) {
                // The simulated server has no fire that goes out.
                burning.setFireTicks(burning.getFireTicks() - 20);
                assertTrue(burning.getFireTicks() > 0, "After " + i + " seconds");
            }
            ticks(20);
        }
        leave(rival);
        rejoin(rival);
        ticks(20);
        assertTrue(rival.getFireTicks() > 0, "Leaving is not water");

        // Water puts it out. Far from the player, so that nothing else lights them again.
        rival.teleport(player.getLocation().add(40, 0, 0));
        rival.setFireTicks(0);
        ticks(40);
        assertEquals(0, rival.getFireTicks());
    }

    @Test
    void theDawnBurnsAllTheTime() {
        give(player, "sun", 5);
        Zombie zombie = spawn(Zombie.class, 15);
        zombie.getAttribute(Attribute.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        fight(zombie, 9 * 20);
        double health = zombie.getHealth();
        assertEquals(95.6, health, 0.001);
        assertTrue(zombie.getFireTicks() >= 8 * 20);
        fight(zombie, 8 * 20);
        assertEquals(health - 4.4, zombie.getHealth(), 0.001, "Every 8 seconds");
    }

    // Tide

    @Test
    void theKingOfTheSeaRulesInWater() {
        give(player, "tide", 5);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(10, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10));
        zombie.setHealth(20);
        player.setInWater(true);
        ticks(20);
        assertEquals(2, player.getPotionEffect(PotionEffectType.REGENERATION).getAmplifier());
        assertNotNull(player.getPotionEffect(PotionEffectType.DOLPHINS_GRACE));
        assertEquals(11, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        player.setInWater(false);
        ticks(20);
        assertNull(player.getPotionEffect(PotionEffectType.REGENERATION));
        zombie.setHealth(20);
        assertEquals(10, hurt(zombie, DamageType.PLAYER_ATTACK, player, 10));
    }

    @Test
    void theBreakerDrownsWhoeverWasThrownBack() {
        give(player, "tide", 1);
        Zombie zombie = spawn(Zombie.class, 3);
        press();
        assertEquals(18, zombie.getHealth());
        assertTrue(zombie.getVelocity().getX() > 2);
        ticks(30);
        assertTrue(zombie.hasAI(), "The player did not keep sneaking");

        ticks(45 * 20);
        press();
        // Far outside of the radius by then
        zombie.teleport(player.getLocation().add(11, 0, 0));
        player.setSneaking(true);
        ticks(21);
        assertFalse(zombie.hasAI());
        double health = zombie.getHealth();
        ticks(5 * 20 + 1);
        assertTrue(zombie.hasAI());
        assertTrue(health - zombie.getHealth() >= 8, "Lost " + (health - zombie.getHealth()));
    }

    // Echo

    @Test
    void theNoteKillsWithOneBlowButNotPlayersOrBosses() {
        give(player, "echo", 1);
        Zombie zombie = spawn(Zombie.class, 5);
        Wither boss = spawn(Wither.class, 6);
        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(300);
        boss.setHealth(300);
        PlayerMock rival = rival(4);
        press();
        assertTrue(zombie.isDead());
        assertEquals(270, boss.getHealth());
        assertEquals(10, rival.getHealth());
        assertEquals(List.of(DamageType.SONIC_BOOM, DamageType.SONIC_BOOM, DamageType.SONIC_BOOM),
                plugin.platform.strikes);
    }

    @Test
    void theSilenceStopsWhoeverComesClose() {
        give(player, "echo", 5);
        ticks(10 * 20);
        Zombie zombie = spawn(Zombie.class, 4);
        PlayerMock rival = rival(3);
        ticks(21);
        assertTrue(zombie.hasAI(), "Nobody fights");
        fight(rival, 21);
        assertFalse(zombie.hasAI(), "It was ready and waited");
        assertFalse(canMove(rival));
        assertFalse(canHit(rival));
        assertEquals(0, displays(), "Time has no look");
        ticks(2 * 20);
        assertFalse(canMove(rival), "3 seconds");
        ticks(20);
        assertTrue(canMove(rival), "Players are free sooner");
        assertTrue(canHit(rival));
        ticks(20);
        assertFalse(zombie.hasAI(), "5 seconds");
        ticks(20);
        assertTrue(zombie.hasAI());
        ticks(20);
        assertFalse(zombie.hasAI(), "Every 6 seconds");
        assertFalse(canMove(rival));
    }

    @Test
    void theEchoSeesOresAndCreatures() {
        give(player, "echo", 5);
        Block near = player.getLocation().add(6, -2, 0).getBlock();
        Block far = player.getLocation().add(13, -2, 0).getBlock();
        Block rich = player.getLocation().add(0, -3, 4).getBlock();
        near.setType(Material.DEEPSLATE_DIAMOND_ORE);
        far.setType(Material.DIAMOND_ORE);
        rich.setType(Material.ANCIENT_DEBRIS);
        Zombie zombie = spawn(Zombie.class, 20);
        ticks(8 * 20);
        assertEquals(List.of(rich, near), plugin.platform.outlined, "The nearest first, and only within 10 blocks");
        assertNotNull(zombie.getPotionEffect(PotionEffectType.GLOWING));
        ticks(6 * 20);
        assertEquals(List.of(rich, near), plugin.platform.outlined, "They are not made again and again");
        near.setType(Material.STONE);
        ticks(5);
        assertEquals(List.of(rich), plugin.platform.outlined, "Gone as soon as it was mined");
        player.teleport(player.getLocation().add(20, 0, 0));
        ticks(6 * 20);
        assertFalse(plugin.platform.outlined.contains(rich), "Too far away");
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(List.of(), plugin.platform.outlined);
    }

    // End

    @Test
    void theStepLeavesAWaveBehind() {
        give(player, "end", 1);
        Zombie atStart = spawn(Zombie.class, 3);
        Zombie atGoal = spawn(Zombie.class, -12);
        Location west = player.getLocation();
        west.setYaw(90);
        west.setPitch(0);
        player.teleport(west);
        press();
        assertTrue(player.getLocation().distance(west) > 10);
        assertEquals(10, atStart.getHealth(), "5 hearts");
        assertEquals(20, atGoal.getHealth());

        ticks(15 * 20);
        plugin.platform.clear = false;
        Zombie besides = spawn(Zombie.class, 2);
        press();
        assertEquals(20, besides.getHealth(), "No step, no wave");
    }

    /** Turns somebody, so that they look away from the player or at them. */
    private static void look(LivingEntity who, float yaw) {
        who.setRotation(yaw, 0);
    }

    @Test
    void theEndStepsBehindItsAttacker() {
        give(player, "end", 1);
        Location start = player.getLocation();
        PlayerMock rival = rival(3);
        // Towards the player in the west
        look(rival, 90);
        attackedBy(rival, 2);
        Location place = player.getLocation();
        double beyond = place.getX() - rival.getLocation().getX();
        assertTrue(beyond > 1 && beyond < 3, "Two blocks behind, not " + place);
        assertTrue(place.getDirection().getX() < -0.9, "With a view of their back");
        assertEquals(new Vector(), player.getVelocity());
        assertFalse(rival.hasPotionEffect(PotionEffectType.BLINDNESS));

        player.teleport(start);
        attackedBy(rival, 2);
        assertEquals(start, player.getLocation(), "Every 3 seconds");
        ticks(3 * 20);
        attackedBy(rival, 2);
        assertTrue(player.getLocation().getX() > 3);
    }

    @Test
    void theStepBehindNeedsRoomAndCanBeRefused() {
        give(player, "end", 3);
        Location start = player.getLocation();
        Zombie zombie = spawn(Zombie.class, 3);
        look(zombie, 90);
        player.setSneaking(true);
        attackedBy(zombie, 1);
        assertEquals(start, player.getLocation(), "Whoever sneaks stays");
        player.setSneaking(false);
        plugin.platform.safe = false;
        attackedBy(zombie, 1);
        assertEquals(start, player.getLocation(), "No room");
        assertFalse(zombie.hasPotionEffect(PotionEffectType.BLINDNESS), "No step, no blindness");
        plugin.platform.safe = true;
        attackedBy(spawn(Zombie.class, 13), 1);
        assertEquals(start, player.getLocation(), "Too far away");
        PlayerMock frost = rival(-3);
        give(frost, "frost", 1);
        frost.setSneaking(true);
        new PlayerSwapHandItemsEvent(frost, ItemStack.empty(), ItemStack.empty()).callEvent();
        attackedBy(zombie, 1);
        assertEquals(start, player.getLocation(), "Held");
        ticks(5 * 20 + 1);

        attackedBy(zombie, 1);
        assertTrue(player.getLocation().getX() > 3);
        assertTrue(zombie.hasPotionEffect(PotionEffectType.BLINDNESS));
    }

    /** Both happen at once, and the player must not end up next to the attacker again. */
    @Test
    void theRiftComesAfterTheStep() {
        for (int tier = 3; tier <= 5; tier++) {
            give(player, "end", tier);
            ticks(61 * 20);
            player.setHealth(9);
            Zombie zombie = spawn(Zombie.class, 3);
            look(zombie, 90);
            attackedBy(zombie, 3);
            assertTrue(player.getLocation().distance(zombie.getLocation()) > 4, "Tier " + tier);
            zombie.remove();
        }
    }

    @Test
    void theEndHitsHarderFromBehind() {
        give(player, "end", 1);
        Zombie zombie = spawn(Zombie.class, 2);
        look(zombie, 90);
        strikeAt(zombie, 1);
        assertEquals(19, zombie.getHealth(), 0.001, "It looks at the player");
        look(zombie, -90);
        strikeAt(zombie, 1);
        assertEquals(10, zombie.getHealth(), 0.001, "4 hearts more");
        strikeAt(zombie, 1);
        assertEquals(9, zombie.getHealth(), 0.001, "Every 3 seconds");

        give(player, "end", 5);
        PlayerMock rival = rival(2);
        look(rival, -90);
        player.setHealth(10);
        strikeAt(rival, 1);
        assertEquals(14, rival.getHealth(), 0.001);
        assertTrue(rival.hasPotionEffect(PotionEffectType.SLOWNESS));
        assertEquals(11, player.getHealth(), 0.001);
    }

    /** Lets the player hit somebody and waits for what that triggers. */
    private void strikeAt(LivingEntity target, double damage) {
        hurt(target, DamageType.PLAYER_ATTACK, player, damage);
        ticks(1);
    }

    @Test
    void theTideCrashesOnLandAsWell() {
        give(player, "tide", 2);
        Zombie zombie = spawn(Zombie.class, 2);
        PlayerMock rival = rival(-2);
        strikeAt(zombie, 1);
        assertEquals(13, zombie.getHealth(), 0.001);
        assertTrue(zombie.hasPotionEffect(PotionEffectType.SLOWNESS));
        assertEquals(20, rival.getHealth(), "Only whom it hits");

        give(player, "tide", 5);
        player.setHealth(10);
        strikeAt(rival, 2);
        assertEquals(10.3, player.getHealth(), 0.001, "15% of the blow");
        assertEquals(20 - 2 - 4 - 1, rival.getHealth(), 0.001);
        assertEquals(7.5, hurt(player, DamageType.PLAYER_ATTACK, spawn(Zombie.class, 2), 10) / 0.9, 0.001);
    }

    @Test
    void theVoidHitsHarderInTheDark() {
        give(player, "void", 3);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(1, hurt(zombie, DamageType.PLAYER_ATTACK, player, 1), 0.001);
        ticks(1);
        assertTrue(zombie.hasPotionEffect(PotionEffectType.DARKNESS));
        assertEquals(1.1, hurt(zombie, DamageType.PLAYER_ATTACK, player, 1), 0.001);

        give(player, "void", 5);
        player.setHealth(10);
        assertEquals(1.3, hurt(zombie, DamageType.PLAYER_ATTACK, player, 1), 0.001);
        assertEquals(10.13, player.getHealth(), 0.001);
        assertEquals(10 * 0.85 * 0.9, hurt(player, DamageType.MOB_ATTACK, zombie, 10), 0.001, "Deep underground");
    }

    @Test
    void theRiftHeals() {
        give(player, "end", 5);
        player.setHealth(9);
        attackedBy(spawn(Zombie.class, 2), 5);
        assertEquals(2, player.getPotionEffect(PotionEffectType.REGENERATION).getAmplifier());
    }

    // Nether

    @Test
    void purgatoryStopsWhateverFlies() {
        give(player, "nether", 1);
        Zombie zombie = spawn(Zombie.class, 4);
        Blaze blaze = spawn(Blaze.class, 20);
        press();
        assertEquals(16, zombie.getHealth());
        assertTrue(zombie.getFireTicks() > 0);
        assertEquals(5, hurt(player, DamageType.MOB_ATTACK, blaze, 10));

        Arrow arrow = player.getWorld().spawn(player.getLocation().add(3, 1, 0), Arrow.class);
        arrow.setShooter(blaze);
        arrow.setVelocity(new Vector(-2, 0, 0));
        ticks(1);
        assertEquals(new Vector(), arrow.getVelocity());
        assertFalse(arrow.hasGravity());
        assertFalse(new ProjectileHitEvent(arrow, player).callEvent());

        ticks(5 * 20);
        assertTrue(arrow.hasGravity(), "It falls down when the fire is over");
        assertTrue(new ProjectileHitEvent(arrow, player).callEvent());
        player.setHealth(20);
        assertEquals(10, hurt(player, DamageType.MOB_ATTACK, blaze, 10));
        assertEquals(0, zombie.getHealth(), "4 per second");
    }

    @Test
    void ownArrowsFlyOnInPurgatory() {
        give(player, "nether", 1);
        press();
        Arrow arrow = player.getWorld().spawn(player.getLocation().add(1, 1, 0), Arrow.class);
        arrow.setShooter(player);
        arrow.setVelocity(new Vector(2, 0, 0));
        ticks(1);
        assertTrue(arrow.getVelocity().getX() > 0);
    }

    private void step(double x) {
        Location to = player.getLocation().add(x, 0, 0);
        PlayerMoveEvent event = new PlayerMoveEvent(player, player.getLocation(), to);
        event.callEvent();
        player.teleport(event.getTo());
    }

    @Test
    void lavaCarriesTheUnderworldKing() {
        give(player, "nether", 5);
        for (int x = 2; x <= 9; x++) {
            for (int z = -2; z <= 2; z++) {
                below(x).getRelative(0, 0, z).setType(Material.LAVA);
            }
        }
        Block first = below(2);
        Block side = first.getRelative(0, 0, 1);
        Block outside = first.getRelative(0, 0, 2);
        step(1);
        assertEquals(Material.MAGMA_BLOCK, first.getType());
        assertEquals(Material.MAGMA_BLOCK, side.getType());
        assertEquals(Material.LAVA, outside.getType(), "Three blocks wide");
        assertFalse(new BlockBreakEvent(first, player).callEvent(), "It is still lava");
        assertEquals(-1, hurt(player, DamageType.HOT_FLOOR, null, 1));

        ticks(10 * 20);
        assertEquals(Material.MAGMA_BLOCK, first.getType(), "Not while the player stands there");
        for (int i = 0; i < 7; i++) {
            step(1);
        }
        ticks(6 * 20);
        assertEquals(Material.LAVA, first.getType());
        Block last = below(0);
        assertEquals(Material.MAGMA_BLOCK, last.getType());
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(Material.LAVA, last.getType(), "Nothing stays behind");
    }

    @Test
    void theNetherGivesGoldenHeartsAndStrength() {
        give(player, "nether", 5);
        assertEquals(12.5, hurt(spawn(Blaze.class, 3), DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        assertEquals(11, hurt(spawn(Zombie.class, 3), DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        assertEquals(11, hurt(rival(3), DamageType.PLAYER_ATTACK, player, 10), 1e-9);
        ticks(20);
        assertEquals(6, player.getAbsorptionAmount());
        ticks(20);
        player.setAbsorptionAmount(1);
        ticks(25 * 20);
        assertEquals(1, player.getAbsorptionAmount());
        ticks(6 * 20);
        assertEquals(6, player.getAbsorptionAmount(), "After 30 seconds");

        // Lost at once each time, before the plugin has looked at them again
        int returned = 0;
        for (int tick = 0; tick < 65 * 20; tick++) {
            player.setAbsorptionAmount(0);
            ticks(1);
            returned += player.getAbsorptionAmount() > 0 ? 1 : 0;
        }
        assertEquals(2, returned, "Twice in 65 seconds");
    }

    @Test
    void theNetherOpensFasterForItsKing() {
        give(player, "nether", 5);
        double normal = attribute(player, Attribute.BLOCK_BREAK_SPEED);
        dig(Material.BLACKSTONE);
        assertEquals(normal + 0.5, attribute(player, Attribute.BLOCK_BREAK_SPEED), 1e-9);
        dig(Material.BASALT);
        assertEquals(normal + 0.5, attribute(player, Attribute.BLOCK_BREAK_SPEED), 1e-9);
        dig(Material.STONE);
        assertEquals(normal, attribute(player, Attribute.BLOCK_BREAK_SPEED), 1e-9);
    }

    @SuppressWarnings("UnstableApiUsage")
    private void dig(Material type) {
        Block block = below(1);
        block.setType(type);
        new BlockDamageEvent(player, block, BlockFace.UP, ItemStack.empty(), false).callEvent();
    }

    // Wild

    @Test
    void theWrathHealsAndHolds() {
        give(player, "wild", 1);
        player.setHealth(6);
        Zombie zombie = spawn(Zombie.class, 4);
        PlayerMock rival = rival(3);
        press();
        assertEquals(16, player.getHealth());
        assertNotNull(player.getPotionEffect(PotionEffectType.REGENERATION));
        assertFalse(zombie.hasAI());
        assertFalse(canMove(rival));
        assertTrue(canHit(rival), "Thorns only hold");
        assertTrue(displays() > 5);
        ticks(5 * 20);
        assertFalse(canMove(rival));
        ticks(21);
        assertTrue(zombie.hasAI());
        assertTrue(canMove(rival));
        assertEquals(0, displays());
    }

    @Test
    void theBloomWaitsUntilSomebodyNeedsIt() {
        give(player, "wild", 5);
        PlayerMock friend = join("Friend");
        friend.teleport(player.getLocation().add(4, 0, 0));
        Team team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("friends");
        team.addEntry(player.getName());
        team.addEntry(friend.getName());
        friend.setHealth(12);
        ticks(30 * 20);
        assertNull(friend.getPotionEffect(PotionEffectType.REGENERATION));
        friend.setHealth(5);
        ticks(21);
        assertEquals(1, friend.getPotionEffect(PotionEffectType.REGENERATION).getAmplifier());
        assertNull(friend.getPotionEffect(PotionEffectType.SLOWNESS));

        Zombie zombie = spawn(Zombie.class, 10);
        zombie.getAttribute(Attribute.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        ticks(21);
        assertNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS), "Healing does not need a fight, but this does");
        fight(zombie, 21);
        assertNotNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS), "The ground is still in bloom");
        assertEquals(98, zombie.getHealth());
        fight(zombie, 11 * 20);
        zombie.removePotionEffect(PotionEffectType.SLOWNESS);
        fight(zombie, 21);
        assertNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS), "It rests");
        fight(zombie, 9 * 20);
        assertNotNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    // Stone

    @Test
    void theBulwarkProtectsAndStrikesBack() {
        give(player, "stone", 1);
        Zombie zombie = spawn(Zombie.class, 10);
        press();
        assertEquals(player, zombie.getTarget(), "It leaves the others alone");
        assertEquals(5, hurt(player, DamageType.MOB_ATTACK, zombie, 10));
        ticks(1);
        assertEquals(14, zombie.getHealth());
        assertEquals(List.of(DamageType.THORNS), plugin.platform.strikes);
        player.setHealth(20);
        ticks(8 * 20);
        attackedBy(zombie, 10);
        assertEquals(10, player.getHealth());
        assertEquals(14, zombie.getHealth());
    }

    @Test
    void theStoneTakesLessWithEveryStep() {
        Zombie zombie = spawn(Zombie.class, 2);
        double[] left = {10, 10, 9, 9, 8, 6.5};
        for (int tier = 0; tier <= 5; tier++) {
            give(player, "stone", tier);
            player.setHealth(20);
            assertEquals(left[tier], hurt(player, DamageType.MOB_ATTACK, zombie, 10), 1e-9, "Tier " + tier);
        }
        assertTrue(attribute(player, Attribute.KNOCKBACK_RESISTANCE) >= 1);
    }

    @Test
    void theStoneDoesNotBreakAtOnce() {
        give(player, "stone", 5);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(-1, hurt(player, DamageType.MOB_ATTACK, zombie, 100));
        assertEquals(10, player.getHealth());
        assertEquals(2, player.getPotionEffect(PotionEffectType.RESISTANCE).getAmplifier());
        assertTrue(zombie.getVelocity().getX() > 1);
        attackedBy(zombie, 100);
        assertTrue(player.isDead(), "Only once in 3 minutes");
    }

    @Test
    void nothingStopsTheCommandKill() {
        give(player, "stone", 5);
        assertEquals(1000, hurt(player, DamageType.GENERIC_KILL, null, 1000));
        assertTrue(player.isDead());
    }

    // Storm

    @Test
    void theThunderheadDashesAhead() {
        give(player, "storm", 5);
        Location up = player.getLocation();
        up.setYaw(-90);
        up.setPitch(-80);
        player.teleport(up);
        simulate(player).simulateSprint(true);
        assertTrue(player.getVelocity().getX() > 2, "Ahead, even though the player looks up");
        assertTrue(player.getVelocity().getY() < 0.5);
        assertEquals(5, player.getPotionEffect(PotionEffectType.SPEED).getAmplifier());
        simulate(player).simulateSprint(false);
        ticks(15 * 20);
        player.setVelocity(new Vector());
        simulate(player).simulateSprint(true);
        assertTrue(player.getVelocity().getX() > 2, "Every 15 seconds");
    }

    @Test
    void lightningStrikesForTheStormKing() {
        give(player, "storm", 5);
        Zombie archer = spawn(Zombie.class, 20);
        Zombie near = spawn(Zombie.class, 5);
        Zombie far = spawn(Zombie.class, 12);
        PlayerMock rival = rival(4);
        fight(rival);
        attackedBy(archer, 1);
        assertEquals(16, near.getHealth(), "The wind comes first");
        assertTrue(near.getVelocity().getY() > 0.7);
        ticks(10);
        assertEquals(6, archer.getHealth(), "Wherever they are");
        assertEquals(6, near.getHealth());
        assertEquals(20, far.getHealth());
        assertEquals(16.5, rival.getHealth());
        assertEquals(2, plugin.platform.lightning, "More thunder would only be loud");
        ticks(8 * 20);
        attackedBy(archer, 1);
        assertEquals(6, archer.getHealth());
        ticks(30);
        attackedBy(archer, 1);
        ticks(10);
        assertEquals(0, archer.getHealth());
    }

    // Frost

    @Test
    void theNovaFreezesEverybody() {
        give(player, "frost", 1);
        Zombie zombie = spawn(Zombie.class, 3);
        PlayerMock rival = rival(4);
        press();
        assertFalse(zombie.hasAI());
        assertFalse(canMove(rival));
        assertFalse(canHit(rival));
        assertEquals(2 * 7, displays(), "A block of ice with crystals for each");
        assertEquals(0, attribute(rival, Attribute.MOVEMENT_SPEED));
        assertEquals("You cannot move for 5s", actionBar(rival));
        assertTrue(canMove(player));
        ticks(4 * 20);
        assertFalse(canMove(rival));
        ticks(21);
        assertTrue(zombie.hasAI());
        assertTrue(canMove(rival));
        assertTrue(canHit(rival));
        assertTrue(attribute(rival, Attribute.MOVEMENT_SPEED) > 0);
        assertEquals(0, displays());
    }

    @Test
    void nobodyStaysFrozenForever() {
        give(player, "frost", 1);
        Zombie zombie = spawn(Zombie.class, 3);
        PlayerMock rival = rival(4);
        press();
        leave(rival);
        assertTrue(attribute(rival, Attribute.MOVEMENT_SPEED) > 0);
        server.getPluginManager().disablePlugin(plugin);
        assertTrue(zombie.hasAI());
        assertEquals(0, displays());
    }

    @Test
    void whoeverIsFrozenCanDoNothing() {
        give(player, "frost", 1);
        PlayerMock rival = rival(4);
        give(rival, "nether", 1);
        press();
        double health = player.getHealth();
        actionBar(rival);
        rival.setSneaking(true);
        new PlayerSwapHandItemsEvent(rival, ItemStack.empty(), ItemStack.empty()).callEvent();
        assertEquals("Purgatory has no effect right now", actionBar(rival));
        assertEquals(health, player.getHealth());
        assertTrue(rival.getFreezeTicks() < 140, "Minecraft would hurt them");
        PlayerInteractEvent use = new PlayerInteractEvent(rival, Action.RIGHT_CLICK_AIR,
                ItemStack.of(Material.ENDER_PEARL), null, BlockFace.SELF);
        use.callEvent();
        assertEquals(Event.Result.DENY, use.useItemInHand());

        ticks(5 * 20 + 1);
        new PlayerSwapHandItemsEvent(rival, ItemStack.empty(), ItemStack.empty()).callEvent();
        assertTrue(player.getHealth() < health);
    }

    /** What works on its own must not keep a fight going. */
    @Test
    void twoWintersMakePeaceIfOnlyFoesFeelThem() throws Exception {
        configure("abilities.yml", "      players: all\n      damage: 8\n", "      players: foes\n      damage: 8\n");
        give(player, "frost", 5);
        PlayerMock rival = rival(5);
        give(rival, "frost", 5);
        attackedBy(rival, 1);
        ticks(12 * 20);
        player.setHealth(20);
        rival.setHealth(20);
        ticks(20 * 20);
        assertEquals(20, player.getHealth());
        assertEquals(20, rival.getHealth());
    }

    @Test
    void whoeverIsBeingCuredIsSafeIfOnlyHostileOnesAreWanted() throws Exception {
        configure("config.yml", "creatures: all", "creatures: hostile");
        give(player, "frost", 5);
        boolean[] converting = {true};
        ZombieVillagerMock cured = new ZombieVillagerMock(server, UUID.randomUUID()) {
            @Override
            public boolean isConverting() {
                return converting[0];
            }
        };
        cured.setLocation(player.getLocation().add(3, 0, 0));
        server.registerEntity(cured);
        fight(cured, 5 * 20);
        assertEquals(20, cured.getHealth());
        converting[0] = false;
        fight(cured, 3 * 20);
        assertTrue(cured.getHealth() < 20);
    }

    @Test
    void bossesOnlyGetSlower() {
        give(player, "frost", 1);
        Wither boss = spawn(Wither.class, 3);
        press();
        assertTrue(boss.hasAI());
        assertNotNull(boss.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test
    void theHeartOfWinterFreezesTheAttacker() {
        give(player, "frost", 5);
        PlayerMock rival = rival(3);
        attackedBy(rival, 1);
        assertFalse(canMove(rival));
        assertNotNull(player.getPotionEffect(PotionEffectType.RESISTANCE));
        ticks(3 * 20 + 1);
        assertTrue(canMove(rival));
        ticks(5 * 20);
        attackedBy(rival, 1);
        assertFalse(canMove(rival), "Every 8 seconds");
    }

    @Test
    void theColdIsDeadlyForCreaturesAndHealsInSnow() {
        give(player, "frost", 5);
        player.setHealth(10);
        Zombie zombie = spawn(Zombie.class, 6);
        PlayerMock rival = rival(5);
        fight(rival, 5 * 20);
        assertTrue(zombie.getHealth() <= 4, "Has " + zombie.getHealth());
        assertTrue(zombie.getFreezeTicks() > 0);
        assertTrue(rival.getHealth() < 20 && rival.getHealth() >= 17, "Has " + rival.getHealth());
        assertEquals(10, player.getHealth());

        player.setHealth(10);
        below(0).setType(Material.SNOW_BLOCK);
        ticks(5 * 20);
        double healed = player.getHealth();
        assertTrue(healed >= 14, "Has " + healed);
        below(0).setType(Material.STONE);
        world().setBiome(player.getLocation(), Biome.SNOWY_PLAINS);
        ticks(5 * 20);
        assertTrue(player.getHealth() > healed);
    }

    // Void

    @Test
    void theDomainStaysWhereItIs() {
        give(player, "void", 1);
        Zombie zombie = spawn(Zombie.class, 5);
        PlayerMock rival = rival(4);
        press();
        for (LivingEntity target : List.of(zombie, rival)) {
            assertNotNull(target.getPotionEffect(PotionEffectType.DARKNESS));
            assertNotNull(target.getPotionEffect(PotionEffectType.SLOWNESS));
        }
        ticks(3 * 20);
        assertEquals(20 - 4 * 3, zombie.getHealth());
        assertEquals(16, rival.getHealth());
        // The Underdark helps as well, half as much against players.
        assertEquals(8.5 * 0.95, hurt(player, DamageType.PLAYER_ATTACK, rival, 10), 1e-9);

        Location inside = player.getLocation();
        player.teleport(inside.clone().add(-20, 0, 0));
        assertEquals(0.95, hurt(player, DamageType.PLAYER_ATTACK, rival, 1), 1e-9, "The player has left it");
        double health = rival.getHealth();
        ticks(3 * 20);
        assertTrue(rival.getHealth() < health);
        ticks(5 * 20);
        health = rival.getHealth();
        ticks(2 * 20);
        assertEquals(health, rival.getHealth(), "It is over after 10 seconds");
    }

    @Test
    void theVoidCarriesItsWalkerBack() {
        give(player, "void", 5);
        Location safe = player.getLocation();
        ticks(20);
        plugin.platform.safe = false;
        Location fallen = safe.clone().add(6, 0, 0);
        fallen.setY(-100);
        player.teleport(fallen);
        plugin.platform.safe = true;
        assertEquals(-1, hurt(player, DamageType.OUT_OF_WORLD, null, 4));
        assertTrue(player.getLocation().distance(safe) < 1.5, player.getLocation().toString());
        assertEquals(0, player.getFallDistance());

        // Not in the hands of another Tier
        give(player, "void", 4);
        player.teleport(fallen);
        assertEquals(4, hurt(player, DamageType.OUT_OF_WORLD, null, 4));
    }
}
