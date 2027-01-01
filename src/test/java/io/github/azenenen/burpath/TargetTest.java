package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.Action;
import io.github.azenenen.burpath.ability.Actions;
import io.github.azenenen.burpath.ability.Actions.SenseTarget;
import io.github.azenenen.burpath.ability.Aura;
import io.github.azenenen.burpath.ability.Creatures;
import io.github.azenenen.burpath.ability.Lasting;
import io.github.azenenen.burpath.ability.Powers.Rivals;
import io.github.azenenen.burpath.ability.Zone;
import io.github.azenenen.burpath.integration.RegionGuard;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Abilities reach every creature and every player, and only those that the settings name are spared. */
class TargetTest extends PluginTestBase {

    /** The simulated server does not know how large they are, so nothing can be drawn around them. */
    private static final Set<EntityType> UNMEASURED = Set.of(EntityType.CAMEL_HUSK, EntityType.COPPER_GOLEM,
            EntityType.CREAKING, EntityType.HAPPY_GHAST, EntityType.MAGMA_CUBE, EntityType.NAUTILUS, EntityType.PARCHED,
            EntityType.SLIME, EntityType.ZOMBIE_NAUTILUS);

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

    /** One of every creature in the game. */
    private List<Mob> everyCreature(boolean measured) {
        List<Mob> creatures = new ArrayList<>();
        for (EntityType type : EntityType.values()) {
            if (type.getEntityClass() != null && Mob.class.isAssignableFrom(type.getEntityClass())
                    && UNMEASURED.contains(type) != measured) {
                double angle = creatures.size();
                Location place = player.getLocation().add(3 * Math.cos(angle), 0, 3 * Math.sin(angle));
                Mob mob = (Mob) player.getWorld().spawnEntity(place, type);
                mob.getAttribute(Attribute.MAX_HEALTH).setBaseValue(400);
                mob.setHealth(400);
                creatures.add(mob);
            }
        }
        assertTrue(!measured || creatures.size() > 70, "Only " + creatures.size());
        return creatures;
    }

    private static boolean feelsIt(LivingEntity target, double health) {
        return target.getHealth() < health || !target.getActivePotionEffects().isEmpty() || target.getFireTicks() > 0
                || target.getVelocity().lengthSquared() > 0;
    }

    /** Whatever can be put into another action, too. */
    private static Stream<Action> all(List<Action> actions) {
        return actions.stream().flatMap(action -> Stream.concat(Stream.of(action), switch (action) {
            case Zone zone -> all(zone.actions());
            case Actions.Later later -> all(later.actions());
            case Actions.When when -> all(List.of(when.action()));
            default -> Stream.empty();
        }));
    }

    @ParameterizedTest
    @CsvSource({"sun", "tide", "echo", "end", "nether", "wild", "stone", "frost", "void"})
    void theActiveAbilityReachesLiterallyEverybody(String path) {
        give(player, path, 1);
        List<Mob> creatures = everyCreature(true);
        PlayerMock rival = rival(3);
        press();
        for (Mob creature : creatures) {
            assertTrue(feelsIt(creature, 400), "Not " + creature.getType());
        }
        assertTrue(feelsIt(rival, 20));
        assertTrue(player.getHealth() >= 20);
    }

    @Test
    void theRemainingCreaturesAreReachedAsWell() {
        give(player, "sun", 1);
        List<Mob> creatures = everyCreature(false);
        assertEquals(UNMEASURED.size(), creatures.size());
        press();
        for (Mob creature : creatures) {
            assertTrue(creature.getFireTicks() > 0, "Not " + creature.getType());
        }
    }

    @ParameterizedTest
    @CsvSource({"sun, 4", "sun, 5", "echo, 5", "wild, 5", "frost, 5"})
    void whatWorksOnItsOwnReachesLiterallyEverybody(String path, int tier) {
        give(player, path, tier);
        List<Mob> creatures = everyCreature(true);
        List<LivingEntity> left = new ArrayList<>(creatures);
        PlayerMock rival = rival(3);
        left.add(rival);
        ticks(22 * 20);
        assertEquals(List.of(), left.stream().filter(target -> target.getHealth() < (target instanceof Player ? 20
                : 400) || target.getFireTicks() > 0 || target.hasPotionEffect(PotionEffectType.SLOWNESS)
                || plugin.abilities().powers().holds().isHeld(target)).map(Entity::getType).toList(), "Nobody fights");
        // Some of it is over again after a moment.
        for (int second = 0; second < 22; second++) {
            fight(rival, 20);
            left.removeIf(target -> feelsIt(target, target instanceof Player ? 20 : 400)
                    || plugin.abilities().powers().holds().isHeld(target));
        }
        assertEquals(List.of(), left.stream().map(Entity::getType).toList());
    }

    @ParameterizedTest
    @CsvSource({"nether, 4", "nether, 5", "storm, 5", "frost, 3", "frost, 4", "frost, 5", "stone, 5"})
    void whatAnswersABlowReachesLiterallyEverybody(String path, int tier) {
        give(player, path, tier);
        List<Mob> creatures = everyCreature(true);
        PlayerMock rival = rival(3);
        player.setHealth(6);
        // Stone waits for a blow that would kill.
        hurt(player, DamageType.PLAYER_ATTACK, rival, path.equals("stone") ? 100 : 1);
        ticks(1);
        for (Mob creature : creatures) {
            assertTrue(feelsIt(creature, 400), "Not " + creature.getType());
        }
        assertTrue(feelsIt(rival, 20));
    }

    /** No ability can be forgotten, also not one that comes later. */
    @Test
    void noAbilityLeavesAnybodyOut() {
        for (Ability ability : configuration().abilities().values()) {
            List<Aura> auras = all(ability.actions()).filter(Aura.class::isInstance).map(Aura.class::cast)
                    .filter(aura -> !aura.undeadOnly()).toList();
            if (!auras.isEmpty()) {
                assertTrue(auras.stream().anyMatch(aura -> aura.creatures() == Creatures.ALL), ability.id());
                assertTrue(auras.stream().anyMatch(aura -> aura.rivals() == Rivals.ALL), ability.id());
                assertTrue(auras.stream().noneMatch(aura -> aura.creatures() == Creatures.HOSTILE), ability.id());
                assertTrue(auras.stream().noneMatch(aura -> aura.rivals() == Rivals.FOES), ability.id());
            }
            all(ability.actions()).filter(Actions.Sense.class::isInstance).map(Actions.Sense.class::cast)
                    .forEach(sense -> assertTrue(sense.targets().containsAll(List.of(SenseTarget.CREATURES,
                            SenseTarget.PLAYERS)), ability.id()));
            ability.lasting().stream().map(Ability.Kept::effect).filter(Lasting.DamageReduction.class::isInstance)
                    .map(Lasting.DamageReduction.class::cast)
                    .filter(reduction -> reduction.types().contains(DamageType.MOB_ATTACK))
                    .forEach(reduction -> assertTrue(reduction.types().containsAll(List.of(DamageType.PLAYER_ATTACK,
                            DamageType.MACE_SMASH, DamageType.SPEAR, DamageType.TRIDENT)), ability.id()));
        }
    }

    @Test
    void itDoesNotMatterWhereThePlayerLooks() {
        give(player, "frost", 1);
        Cow behind = spawn(Cow.class, -5);
        Location away = player.getLocation();
        away.setDirection(player.getLocation().toVector().subtract(behind.getLocation().toVector()));
        player.teleport(away);
        press();
        assertFalse(behind.hasAI());
        assertEquals("Frost Nova", actionBar(player));
    }

    // Who is spared

    @Test
    void petsAndTheMountAreSafeUnlessTheyAreNotWanted() throws Exception {
        give(player, "echo", 1);
        PlayerMock friend = join("Friend");
        friend.teleport(player.getLocation().add(30, 0, 0));
        Team team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("friends");
        team.addEntry(player.getName());
        team.addEntry(friend.getName());
        Wolf own = pet(player);
        Wolf ofFriend = pet(friend);
        Wolf ofStranger = pet(join("Stranger"));
        Wolf wild = spawn(Wolf.class, 2);
        Pig mount = spawn(Pig.class, 0);
        mount.addPassenger(player);
        assertEquals(mount, player.getVehicle());
        press();
        for (LivingEntity spared : List.of(own, ofFriend, mount)) {
            assertFalse(spared.isDead());
        }
        for (LivingEntity hit : List.of(ofStranger, wild)) {
            assertTrue(hit.isDead());
        }
        configure("config.yml", "spare-pets: true", "spare-pets: false");
        ticks(45 * 20);
        press();
        for (LivingEntity hit : List.of(own, ofFriend, mount)) {
            assertTrue(hit.isDead());
        }
    }

    private Wolf pet(Player owner) {
        Wolf wolf = spawn(Wolf.class, 3);
        wolf.setTamed(true);
        wolf.setOwner(owner);
        return wolf;
    }

    @Test
    void teamsAreSafeUnlessTheyAreNotWanted() throws Exception {
        give(player, "frost", 1);
        PlayerMock rival = rival(3);
        Team team = server.getScoreboardManager().getMainScoreboard().registerNewTeam("friends");
        team.addEntry(player.getName());
        team.addEntry(rival.getName());
        press();
        assertEquals(20, rival.getHealth());
        configure("config.yml", "spare-teams: true", "spare-teams: false");
        press();
        assertEquals(16, rival.getHealth());
    }

    @Test
    void theOldRulesCanBeBroughtBack() throws Exception {
        configure("config.yml", "creatures: all", "creatures: hostile");
        give(player, "frost", 1);
        Cow cow = spawn(Cow.class, 2);
        IronGolem golem = spawn(IronGolem.class, 2);
        golem.setTarget(player);
        press();
        assertTrue(cow.hasAI());
        assertFalse(golem.hasAI(), "It hunts the player");
        configure("config.yml", "creatures: hostile", "creatures: none");
        ticks(35 * 20);
        assertTrue(golem.hasAI());
        actionBar(player);
        press();
        assertTrue(golem.hasAI());
        assertEquals("Frost Nova: no creature or player within 7 blocks", actionBar(player));
    }

    @Test
    void oneAbilityCanBeLimited() throws Exception {
        configure("abilities.yml", "      players: all\n      damage: 8\n",
                "      players: foes\n      creatures: hostile\n      damage: 8\n");
        give(player, "frost", 5);
        Cow cow = spawn(Cow.class, 2);
        Zombie zombie = spawn(Zombie.class, 2);
        PlayerMock rival = rival(3);
        fight(zombie, 8 * 20);
        assertTrue(zombie.isDead());
        assertFalse(cow.isDead());
        assertEquals(20, rival.getHealth());
        press();
        assertFalse(cow.hasAI(), "The others still reach it");
    }

    @Test
    void whatIsNoCreatureIsLeftAlone() {
        give(player, "sun", 1);
        ArmorStand stand = spawn(ArmorStand.class, 2);
        Cow safe = spawn(Cow.class, 2);
        safe.setInvulnerable(true);
        press();
        assertFalse(feelsIt(stand, stand.getHealth()));
        assertTrue(safe.getFireTicks() <= 0);
        assertEquals("Solar Flare: no creature or player within 7 blocks", actionBar(player));
    }

    @Test
    void protectedAnimalsStaySafe() {
        plugin.abilities().regions(new RegionGuard() {
            @Override
            public boolean allowsAbilities(Player player, Location location) {
                return true;
            }

            @Override
            public boolean canTeleport(Player player, Location location) {
                return true;
            }

            @Override
            public boolean canHarm(Player player, LivingEntity target) {
                return !(target instanceof Villager);
            }

            @Override
            public boolean canBuild(Player player, Block block) {
                return true;
            }
        });
        give(player, "frost", 1);
        Villager villager = spawn(Villager.class, 2);
        Cow cow = spawn(Cow.class, 2);
        press();
        assertTrue(villager.hasAI());
        assertTrue(villager.getActivePotionEffects().isEmpty());
        assertFalse(cow.hasAI());
    }

    /** Other protection plugins listen to the events of Minecraft. */
    @Test
    void otherPluginsCanKeepAnimalsFromBurning() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onFire(EntityCombustByEntityEvent event) {
                assertEquals(player, event.getCombuster());
                event.setCancelled(event.getEntity() instanceof Cow);
            }
        }, plugin);
        give(player, "sun", 4);
        Cow cow = spawn(Cow.class, 5);
        Zombie zombie = spawn(Zombie.class, 5);
        fight(zombie, 13 * 20);
        assertNotNull(cow.getPotionEffect(PotionEffectType.GLOWING));
        assertTrue(cow.getFireTicks() <= 0);
        assertTrue(zombie.getFireTicks() > 0);
    }

    // What needs a special rule

    @Test
    void bossesFeelWhatWouldHoldThem() {
        give(player, "echo", 5);
        Warden boss = spawn(Warden.class, 3);
        fight(boss, 7 * 20);
        assertTrue(boss.hasAI());
        assertEquals(3, boss.getPotionEffect(PotionEffectType.SLOWNESS).getAmplifier());
    }

    @Test
    void theBloomHealsWhateverIsHarmless() {
        give(player, "wild", 5);
        Cow cow = spawn(Cow.class, 4);
        cow.setHealth(2);
        Zombie zombie = spawn(Zombie.class, 4);
        zombie.setHealth(2);
        ticks(21 * 20);
        assertNotNull(cow.getPotionEffect(PotionEffectType.REGENERATION));
        assertNull(zombie.getPotionEffect(PotionEffectType.REGENERATION));
    }

    @Test
    void whateverHuntsThePlayerIsNoticed() {
        give(player, "echo", 5);
        Cow cow = spawn(Cow.class, 4);
        IronGolem golem = spawn(IronGolem.class, 6);
        actionBar(player);
        target(cow, TargetReason.TEMPT);
        assertFalse(actionBar(player).contains("hunting"), "It only wants the wheat");
        target(golem, TargetReason.TARGET_ATTACKED_ENTITY);
        assertEquals("entity is hunting you · 6 m to your left", actionBar(player));
    }

    private void target(Entity hunter, TargetReason reason) {
        new EntityTargetLivingEntityEvent(hunter, player, reason).callEvent();
    }

    @Test
    void purgatoryProtectsFromEverybody() {
        give(player, "nether", 1);
        Zombie zombie = spawn(Zombie.class, 12);
        press();
        assertEquals(5, hurt(player, DamageType.MOB_ATTACK, spawn(Blaze.class, 12), 10), 1e-9);
        player.setHealth(20);
        assertEquals(6.5, hurt(player, DamageType.MOB_ATTACK, zombie, 10), 1e-9);
        player.setHealth(20);
        assertEquals(10, hurt(player, DamageType.FALL, null, 10), 1e-9);
    }

    /** A farm can have hundreds of animals in a few blocks. */
    @Test
    void aFrozenFarmDoesNotFloodTheGame() {
        give(player, "frost", 1);
        List<Cow> cows = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            cows.add(spawn(Cow.class, 1 + i % 5));
        }
        press();
        assertTrue(cows.stream().noneMatch(Mob::hasAI));
        long blocks = blocks();
        assertTrue(blocks >= 150, "Everybody sees who is frozen: " + blocks);
        assertTrue(blocks <= 150 + 16 * 6, "Too many: " + blocks);
        ticks(5 * 20 + 1);
        assertTrue(cows.stream().allMatch(Mob::hasAI));
        assertEquals(0, blocks());
    }

    private long blocks() {
        return player.getWorld().getEntitiesByClass(BlockDisplay.class).stream()
                .filter(display -> Objects.isNull(plugin.platform.crowds.get(display))).count();
    }
}
