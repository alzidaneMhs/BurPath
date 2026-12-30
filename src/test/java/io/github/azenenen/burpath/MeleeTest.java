package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.lang.reflect.Proxy;
import org.bukkit.Material;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

@SuppressWarnings("UnstableApiUsage")
class MeleeTest extends PluginTestBase {

    private boolean enchantmentRunning;

    /** A BurEnchant that only knows whether an enchantment is running. */
    @Override
    protected void beforeLoad() {
        Plugin burEnchant = MockBukkit.createMockPlugin("BurEnchant");
        BurEnchantApi api = (BurEnchantApi) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{BurEnchantApi.class}, (proxy, method, arguments) ->
                        method.getName().equals("isActivating") ? enchantmentRunning : null);
        server.getServicesManager().register(BurEnchantApi.class, api, burEnchant, ServicePriority.Normal);
    }

    private void swing(Entity target) {
        new PrePlayerAttackEntityEvent(player, target, true).callEvent();
    }

    /** What Minecraft reports when damage of the player arrives, and what is left of it. */
    private double damage(LivingEntity target, DamageType type, Entity direct, DamageCause cause, double damage) {
        DamageSource source = DamageSource.builder(type).withCausingEntity(player).withDirectEntity(direct).build();
        EntityDamageByEntityEvent event = new EntityDamageByEntityEvent(direct, target, cause, source, damage);
        return event.callEvent() ? event.getDamage() : -1;
    }

    private double hit(LivingEntity target, double damage) {
        swing(target);
        return damage(target, DamageType.PLAYER_ATTACK, player, DamageCause.ENTITY_ATTACK, damage);
    }

    @Test
    void theBonusStartsAtTierFour() {
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(1, hit(zombie, 1), "Without a Path");
        give(player, "tide", 3);
        assertEquals(1, hit(zombie, 1));
        give(player, "tide", 4);
        assertEquals(3, hit(zombie, 1));
        give(player, "tide", 5);
        assertEquals(3, hit(zombie, 1));
    }

    @Test
    void itIsAddedToAnyWeapon() {
        give(player, "tide", 4);
        for (Material held : new Material[]{Material.NETHERITE_SWORD, Material.DIAMOND_PICKAXE, Material.STICK}) {
            player.getInventory().setItemInMainHand(new ItemStack(held));
            assertEquals(10, hit(spawn(Zombie.class, 2), 8), held.name());
        }
    }

    @Test
    void everySwingCountsOnce() {
        give(player, "tide", 4);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(3, hit(zombie, 1));
        // For example an enchantment or a plugin that deals more damage because of the hit.
        assertEquals(1, damage(zombie, DamageType.PLAYER_ATTACK, player, DamageCause.ENTITY_ATTACK, 1));
    }

    @Test
    void damageOfPluginsIsNoHit() {
        give(player, "tide", 4);
        Zombie zombie = spawn(Zombie.class, 2);
        assertEquals(1, damage(zombie, DamageType.PLAYER_ATTACK, player, DamageCause.ENTITY_ATTACK, 1));
        // A swing at somebody else, or an old one, does not count either.
        swing(spawn(Zombie.class, 3));
        assertEquals(1, damage(zombie, DamageType.PLAYER_ATTACK, player, DamageCause.ENTITY_ATTACK, 1));
        swing(zombie);
        ticks(1);
        assertEquals(1, damage(zombie, DamageType.PLAYER_ATTACK, player, DamageCause.ENTITY_ATTACK, 1));
    }

    @Test
    void enchantmentsOfBurEnchantGetNoBonus() {
        give(player, "tide", 4);
        Zombie zombie = spawn(Zombie.class, 2);
        enchantmentRunning = true;
        assertEquals(1, hit(zombie, 1));
        enchantmentRunning = false;
        assertEquals(3, hit(zombie, 1));
    }

    @Test
    void projectilesOnlyIfConfigured() throws Exception {
        give(player, "tide", 4);
        Zombie zombie = spawn(Zombie.class, 5);
        Arrow arrow = player.getWorld().spawn(player.getLocation(), Arrow.class);
        assertEquals(6, damage(zombie, DamageType.ARROW, arrow, DamageCause.PROJECTILE, 6));
        configure("config.yml", "additional-causes: []", "additional-causes: [PROJECTILE]");
        assertEquals(8, damage(zombie, DamageType.ARROW, arrow, DamageCause.PROJECTILE, 6));
    }

    @Test
    void spearsCountAsWell() {
        give(player, "tide", 4);
        assertEquals(6, damage(spawn(Zombie.class, 3), DamageType.SPEAR, player, DamageCause.ENTITY_ATTACK, 4));
    }

    @Test
    void weakSwingsGetLess() throws Exception {
        give(player, "tide", 4);
        Zombie zombie = spawn(Zombie.class, 2);
        plugin.platform.charge = 0.5f;
        assertEquals(1 + 2 * 0.4, hit(zombie, 1), 1e-6);
        configure("config.yml", "scale-with-charge: true", "scale-with-charge: false");
        assertEquals(3, hit(zombie, 1));
    }

    @Test
    void itCanBeAdjustedForPlayersAndPaths() throws Exception {
        give(player, "tide", 4);
        var other = join("Other");
        assertEquals(3, hit(other, 1));
        configure("config.yml", "melee-damage-multiplier: 1.0", "melee-damage-multiplier: 0.5");
        assertEquals(2, hit(other, 1));
        assertEquals(3, hit(spawn(Zombie.class, 2), 1));
        configure("tiers.yml", "melee-damage: 2", "melee-damage: 3");
        assertEquals(4, hit(spawn(Zombie.class, 2), 1));
    }

    @Test
    void cancelledHitsStayCancelled() {
        give(player, "tide", 4);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
            public void onDamage(EntityDamageByEntityEvent event) {
                event.setCancelled(true);
            }
        }, MockBukkit.createMockPlugin("Protection"));
        assertEquals(-1, hit(spawn(Zombie.class, 2), 1));
    }

    @Test
    void notInDisabledWorlds() throws Exception {
        give(player, "tide", 4);
        configure("config.yml", "disabled-worlds: []", "disabled-worlds: [world]");
        assertEquals(1, hit(spawn(Zombie.class, 2), 1));
    }

    @Test
    void theAdministratorSeesTheConnection() {
        player.setOp(true);
        player.performCommand("burpath admin");
        String lore = String.join("\n", menu(player).getItem(48).lore().stream().map(PluginTestBase::plain).toList());
        assertTrue(lore.contains("BurEnchant: connected"), lore);
        assertTrue(lore.contains("Akashic: not installed"), lore);
        assertTrue(lore.contains("WorldGuard: not installed"), lore);
    }
}
