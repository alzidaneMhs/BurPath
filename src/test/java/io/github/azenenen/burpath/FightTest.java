package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Fights;
import io.papermc.paper.event.entity.TameableDeathMessageEvent;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Cow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** A Path harms nobody on its own until its player fights, and what the Paths can do in a fight. */
class FightTest extends PluginTestBase {

    private static void press(PlayerMock who) {
        who.setSneaking(true);
        new PlayerSwapHandItemsEvent(who, ItemStack.empty(), ItemStack.empty()).callEvent();
        who.setSneaking(false);
    }

    private PlayerMock rival(double distance) {
        PlayerMock rival = join("Rival");
        rival.teleport(player.getLocation().add(distance, 0, 0));
        return rival;
    }

    /** Lets somebody hit somebody, and waits for what that triggers. */
    private double blow(LivingEntity attacker, LivingEntity victim, double damage) {
        double done = hurt(victim, attacker instanceof Player ? DamageType.PLAYER_ATTACK : DamageType.MOB_ATTACK,
                attacker, damage);
        ticks(1);
        return done;
    }

    private Fights fights() {
        return plugin.abilities().powers().fights();
    }

    private Zombie strongZombie(double distance) {
        Zombie zombie = spawn(Zombie.class, distance);
        zombie.getAttribute(Attribute.MAX_HEALTH).setBaseValue(200);
        zombie.setHealth(200);
        return zombie;
    }

    private List<Wolf> wolves() {
        return player.getWorld().getEntitiesByClass(Wolf.class).stream().filter(Wolf::isValid).toList();
    }

    // When a Path is awake

    @Test
    void twoPlayersCanStandNextToEachOther() {
        give(player, "frost", 5);
        PlayerMock other = rival(3);
        give(other, "sun", 5);
        player.setHealth(maxHealth(player));
        other.setHealth(maxHealth(other));
        Zombie zombie = strongZombie(3);
        ticks(60 * 20);
        assertEquals(maxHealth(other), other.getHealth());
        assertEquals(maxHealth(player), player.getHealth());
        assertEquals(200, zombie.getHealth());
        assertTrue(player.getFireTicks() <= 0);
        assertEquals(0, other.getFreezeTicks());
    }

    @Test
    void whoeverHitsSomebodyWakesThePath() {
        give(player, "frost", 5);
        Zombie zombie = strongZombie(3);
        Cow cow = spawn(Cow.class, 4);
        actionBar(player);
        blow(player, zombie, 1);
        assertEquals("Path of the Frost is awake", actionBar(player));
        double health = zombie.getHealth();
        ticks(3 * 20);
        assertTrue(zombie.getHealth() < health);
        assertTrue(cow.getHealth() < 20, "Everybody around");
    }

    @Test
    void whoeverIsHitWakesThePath() {
        give(player, "frost", 5);
        Zombie zombie = strongZombie(3);
        blow(zombie, player, 1);
        double health = zombie.getHealth();
        ticks(3 * 20);
        assertTrue(zombie.getHealth() < health);
    }

    @Test
    void theActiveAbilityWakesThePathsOfBoth() {
        give(player, "frost", 5);
        PlayerMock rival = rival(4);
        give(rival, "sun", 5);
        press(player);
        assertTrue(fights().isFighting(player));
        assertTrue(fights().isFighting(rival));
        ticks(3 * 20);
        assertTrue(rival.getHealth() < maxHealth(rival));
        assertTrue(player.getFireTicks() > 0);
    }

    @Test
    void anActiveAbilityThatReachesNobodyIsNoFight() {
        give(player, "sun", 5);
        press(player);
        assertFalse(fights().isFighting(player));
        blow(player, spawn(ArmorStand.class, 2), 1);
        hurt(player, DamageType.FALL, null, 1);
        ticks(1);
        assertFalse(fights().isFighting(player));
    }

    @Test
    void theFightEndsAfterAWhile() {
        give(player, "frost", 5);
        Zombie zombie = strongZombie(3);
        blow(player, zombie, 1);
        ticks(9 * 20);
        actionBar(player);
        ticks(2 * 20);
        assertEquals("Path of the Frost rests", actionBar(player), "Its own cold does not count as a blow");
        double health = zombie.getHealth();
        ticks(20 * 20);
        assertEquals(health, zombie.getHealth());
    }

    @Test
    void bystandersAreSparedUntilAPlayerFights() throws Exception {
        give(player, "frost", 5);
        PlayerMock other = rival(3);
        Zombie zombie = strongZombie(3);
        fight(zombie, 10 * 20);
        assertEquals(20, other.getHealth());
        assertFalse(fights().isFighting(other));

        PlayerMock third = join("Third");
        third.teleport(player.getLocation().add(30, 0, 0));
        fight(third, 5 * 20);
        assertTrue(other.getHealth() < 20, "In a fight between players it reaches everybody");

        ticks(15 * 20);
        other.setHealth(20);
        configure("config.yml", "spare-bystanders: true", "spare-bystanders: false");
        fight(zombie, 5 * 20);
        assertTrue(other.getHealth() < 20);
    }

    @Test
    void itCanWorkAllTheTime() throws Exception {
        configure("config.yml", "only-in-fights: true", "only-in-fights: false");
        configure("config.yml", "fight-messages: true", "fight-messages: false");
        give(player, "frost", 5);
        Zombie zombie = strongZombie(3);
        ticks(5 * 20);
        assertTrue(zombie.getHealth() < 200);
        actionBar(player);
        blow(player, zombie, 1);
        assertFalse(actionBar(player).contains("awake"));
    }

    @Test
    void oneAuraCanWorkInPeace() throws Exception {
        configure("abilities.yml", "      damage: 8\n      damage-players: 1\n",
                "      in-peace: true\n      damage: 8\n      damage-players: 1\n");
        give(player, "frost", 5);
        Zombie zombie = strongZombie(3);
        PlayerMock other = rival(3);
        ticks(5 * 20);
        assertTrue(zombie.getHealth() < 200);
        assertEquals(20, other.getHealth());
    }

    @Test
    void deathAndLeavingEndIt() {
        give(player, "frost", 5);
        PlayerMock rival = rival(3);
        fight(rival);
        leave(rival);
        assertFalse(fights().isFighting(rival));
        assertTrue(fights().isFighting(player));
        player.setHealth(0);
        ticks(1);
        assertFalse(fights().isFighting(player));
    }

    @Test
    void whoeverIsKilledByAnAbilityDoesNotFightOn() {
        give(player, "sun", 5);
        PlayerMock rival = rival(3);
        rival.setHealth(1);
        press(player);
        assertTrue(rival.isDead());
        assertTrue(fights().isFighting(player));
        assertFalse(fights().isFighting(rival));
    }

    @Test
    void anAbilityCanDependOnAFight() throws Exception {
        configure("abilities.yml", "  type: passive\n  name: Ember Heart\n",
                "  type: conditional\n  name: Ember Heart\n  conditions: {fighting: true}\n");
        give(player, "sun", 1);
        Zombie zombie = strongZombie(2);
        assertEquals(1, blow(player, zombie, 1), 0.001);
        ticks(20);
        assertEquals(1.1, blow(player, zombie, 1), 0.001);
    }

    // Path of the Sun

    @Test
    void thePhoenixComesBackFromDeath() {
        give(player, "sun", 5);
        PlayerMock rival = rival(3);
        Zombie zombie = strongZombie(-3);
        assertEquals(-1, blow(rival, player, 500));
        assertEquals(6, player.getHealth(), 1.01);
        assertNotNull(player.getPotionEffect(PotionEffectType.REGENERATION));
        assertNotNull(player.getPotionEffect(PotionEffectType.SLOW_FALLING));
        assertTrue(rival.getHealth() < 20, "Has " + rival.getHealth());
        assertTrue(rival.getFireTicks() > 0);
        assertTrue(zombie.getHealth() <= 190);
        assertTrue(fights().isFighting(player));

        var phoenix = configuration().abilities().get("sun-phoenix");
        ticks(5 * 60 * 20 - 5);
        assertTrue(plugin.abilities().cooldownLeft(player.getUniqueId(), phoenix) > 0, "Only once in 5 minutes");
        ticks(5);
        assertEquals(-1, blow(rival, player, 500));
        assertTrue(blow(rival, player, 500) > 0);
        assertTrue(player.isDead());
    }

    @Test
    void goldenHeartsDoNotHideADeadlyBlow() {
        PlayerMock rival = rival(3);
        for (String path : List.of("sun", "stone")) {
            give(player, path, 5);
            player.setHealth(4);
            player.setAbsorptionAmount(4);
            assertEquals(6, blow(rival, player, 6), 2, "They take most of it");
            assertTrue(player.getHealth() < 4 && !player.isDead(), path);

            player.setHealth(4);
            player.setAbsorptionAmount(4);
            player.setNoDamageTicks(0);
            // More than what is left, but less than the golden hearts on top of that once more.
            assertEquals(-1, hurt(player, DamageType.GENERIC, null, 9), path);
            assertTrue(player.getHealth() > 4, path);
            assertEquals(player.getMaximumNoDamageTicks(), player.getNoDamageTicks(), "As after every other blow");
            assertTrue(player.getLastDamage() >= 20);
        }
    }

    @Test
    void thePhoenixAlsoHelpsAgainstTheOwnTnt() throws Exception {
        configure("config.yml", "triggered-abilities: true", "triggered-abilities: false");
        give(player, "sun", 5);
        assertEquals(-1, hurt(player, DamageType.PLAYER_EXPLOSION, player, 500));
        assertFalse(player.isDead());
    }

    @Test
    void foresightAlsoSavesGoldenHearts() {
        give(player, "echo", 5);
        Zombie zombie = strongZombie(2);
        player.setAbsorptionAmount(8);
        assertEquals(-1, blow(zombie, player, 3));
        assertEquals(8, player.getAbsorptionAmount());
        assertTrue(blow(zombie, player, 3) > 0, "Only one of them");
    }

    @Test
    void theFlareBreaksTheIce() {
        give(player, "sun", 1);
        PlayerMock rival = rival(4);
        give(rival, "frost", 1);
        press(rival);
        assertTrue(plugin.abilities().powers().holds().isFrozen(player));
        press(player);
        assertFalse(plugin.abilities().powers().holds().isHeld(player));
        assertTrue(rival.getHealth() < maxHealth(rival));
    }

    @Test
    void iceMeltsSoonerForTheSun() {
        PlayerMock rival = rival(4);
        give(rival, "frost", 1);
        give(player, "sun", 5);
        press(rival);
        // 5 seconds, and 40% less.
        ticks(3 * 20 - 5);
        assertTrue(plugin.abilities().powers().holds().isFrozen(player));
        ticks(10);
        assertFalse(plugin.abilities().powers().holds().isFrozen(player));
    }

    @Test
    void itsBlowsBurn() {
        give(player, "sun", 2);
        Zombie zombie = strongZombie(2);
        blow(player, zombie, 1);
        assertTrue(zombie.getFireTicks() > 0);
        zombie.setFireTicks(0);
        blow(player, zombie, 1);
        assertEquals(0, zombie.getFireTicks(), "Every 3 seconds");
    }

    // Path of the Echo

    @Test
    void aBlowMissesWhoeverForesaw() {
        give(player, "echo", 5);
        Zombie zombie = strongZombie(3);
        double health = player.getHealth();
        assertEquals(-1, blow(zombie, player, 5));
        assertEquals(health, player.getHealth());
        assertNotNull(player.getPotionEffect(PotionEffectType.SPEED));
        assertTrue(blow(zombie, player, 5) > 0, "Only every 9 seconds");
        ticks(9 * 20);
        assertTrue(hurt(player, DamageType.FALL, null, 3) > 0, "Nobody hits them");
        assertEquals(-1, blow(zombie, player, 5));
    }

    @Test
    void nobodyDodgesWhileTheyAreHeld() {
        give(player, "echo", 5);
        PlayerMock rival = rival(4);
        give(rival, "wild", 1);
        press(rival);
        assertTrue(blow(rival, player, 5) > 0);
    }

    @Test
    void theBlowResounds() {
        give(player, "echo", 3);
        Zombie zombie = strongZombie(2);
        blow(player, zombie, 1);
        assertEquals(194, zombie.getHealth());
        blow(player, zombie, 1);
        assertEquals(193, zombie.getHealth());
    }

    // Path of the Storm

    @Test
    void everyThirdBlowCallsLightning() {
        give(player, "storm", 1);
        Zombie zombie = strongZombie(2);
        blow(player, zombie, 1);
        blow(player, zombie, 1);
        assertEquals(198, zombie.getHealth());
        blow(player, zombie, 1);
        assertEquals(187, zombie.getHealth());
        ticks(20);
        blow(player, zombie, 1);
        blow(player, zombie, 1);
        assertEquals(185, zombie.getHealth(), "It begins again");
        blow(player, zombie, 1);
        assertEquals(174, zombie.getHealth());
    }

    @Test
    void theChargeIsGoneAfterTheFight() {
        give(player, "storm", 1);
        Zombie zombie = strongZombie(2);
        blow(player, zombie, 1);
        blow(player, zombie, 1);
        ticks(12 * 20);
        blow(player, zombie, 1);
        assertEquals(197, zombie.getHealth());
    }

    @Test
    void theLightningJumpsToEverybody() {
        give(player, "storm", 3);
        Zombie zombie = strongZombie(2);
        Zombie other = strongZombie(5);
        PlayerMock bystander = rival(4);
        for (int i = 0; i < 3; i++) {
            blow(player, zombie, 1);
        }
        assertEquals(200 - 3 - 3 - 12 - 5, zombie.getHealth(), "With the wind of the second one");
        assertEquals(195, other.getHealth());
        assertEquals(20, bystander.getHealth(), "They do not fight with the player");
    }

    // Path of the Nether

    @Test
    void blowsWither() {
        give(player, "nether", 2);
        PlayerMock rival = rival(3);
        blow(player, rival, 1);
        assertEquals(19, rival.getHealth());
        assertEquals(1, rival.getPotionEffect(PotionEffectType.WITHER).getAmplifier());
    }

    @Test
    void wrathNeedsWoundsAndAFight() {
        give(player, "nether", 3);
        Zombie zombie = strongZombie(3);
        player.setHealth(5);
        ticks(40);
        assertEquals(1, plugin.abilities().damageDealt(player, zombie), "Not after a fall");
        blow(player, zombie, 1);
        ticks(20);
        assertEquals(1.15, plugin.abilities().damageDealt(player, zombie), 0.001);
        player.setHealth(5);
        assertEquals(11.5, blow(player, zombie, 10), 0.001);
        assertEquals(6.15, player.getHealth(), 0.001);
        player.setHealth(maxHealth(player));
        ticks(20);
        assertEquals(1, plugin.abilities().damageDealt(player, zombie));
    }

    // Path of the Wild

    @Test
    void wolvesFightForThePlayer() {
        give(player, "wild", 4);
        Zombie zombie = strongZombie(3);
        PlayerMock friend = rival(5);
        blow(zombie, player, 1);
        assertEquals(2, wolves().size());
        Wolf wolf = wolves().getFirst();
        assertEquals(player, wolf.getOwner());
        assertEquals(zombie, wolf.getTarget());
        assertFalse(wolf.isPersistent());

        // Nobody can take them, and they leave friends alone.
        PlayerInteractEntityEvent touch = new PlayerInteractEntityEvent(player, wolf);
        assertFalse(touch.callEvent());
        Team team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("friends");
        team.addEntry(player.getName());
        team.addEntry(friend.getName());
        assertFalse(new EntityTargetLivingEntityEvent(wolf, friend, TargetReason.OWNER_ATTACKED_TARGET).callEvent());
        assertEquals(-1, hurt(friend, DamageType.MOB_ATTACK, wolf, 6));
        team.unregister();
        assertEquals(2, hurt(friend, DamageType.MOB_ATTACK, wolf, 6), "Less for players");
        assertEquals(6, hurt(zombie, DamageType.MOB_ATTACK, wolf, 6));

        assertFalse(new TameableDeathMessageEvent(wolf, Component.text("Wolf was slain")).callEvent());

        ticks(12 * 20 + 10);
        assertEquals(0, wolves().size());
        blow(zombie, player, 1);
        assertEquals(0, wolves().size(), "They need a rest");
        ticks(45 * 20);
        blow(zombie, player, 1);
        assertEquals(2, wolves().size());
        leave(player);
        assertEquals(0, wolves().size());
    }

    @Test
    void theOwnAbilitiesSpareTheWolves() {
        give(player, "wild", 5);
        blow(strongZombie(3), player, 1);
        assertEquals(3, wolves().size());
        press(player);
        for (Wolf wolf : wolves()) {
            assertEquals(40, wolf.getHealth());
            assertFalse(plugin.abilities().powers().holds().isHeld(wolf));
        }
        plugin.getServer().getPluginManager().disablePlugin(plugin);
        assertEquals(0, wolves().size());
    }

    @Test
    void blowsHealTheWild() {
        give(player, "wild", 5);
        Zombie zombie = strongZombie(3);
        player.setHealth(10);
        blow(player, zombie, 10);
        assertEquals(12, player.getHealth(), 0.001);
        blow(player, spawn(ArmorStand.class, 2), 10);
        assertEquals(12, player.getHealth(), 0.001);
        zombie.setHealth(1);
        hurt(zombie, DamageType.PLAYER_ATTACK, player, 1000);
        assertTrue(player.getHealth() < 12.5, "Not by more than they had");
    }

    @Test
    void thornsAnswerABlow() {
        give(player, "wild", 3);
        PlayerMock rival = rival(3);
        blow(rival, player, 1);
        assertEquals(19, rival.getHealth());
        Zombie zombie = strongZombie(3);
        ticks(3 * 20);
        blow(zombie, player, 1);
        assertEquals(196, zombie.getHealth());
    }

    // Path of the Stone

    @Test
    void theGroundQuakesInAFight() {
        give(player, "stone", 5);
        Zombie zombie = strongZombie(5);
        PlayerMock rival = rival(4);
        ticks(20 * 20);
        assertEquals(200, zombie.getHealth());
        fight(rival, 21);
        assertEquals(194, zombie.getHealth());
        assertNotNull(zombie.getPotionEffect(PotionEffectType.SLOWNESS));
        assertEquals(17.5, rival.getHealth());
        assertNull(rival.getPotionEffect(PotionEffectType.SLOWNESS));
    }

    @Test
    void theGroundHoldsWhoeverHitsTheStone() {
        give(player, "stone", 4);
        PlayerMock rival = rival(3);
        blow(rival, player, 1);
        assertTrue(plugin.abilities().powers().holds().isHeld(rival));
        assertFalse(plugin.abilities().powers().holds().isFrozen(rival), "They can still fight");
        ticks(2 * 20 + 2);
        assertFalse(plugin.abilities().powers().holds().isHeld(rival));
    }
}
