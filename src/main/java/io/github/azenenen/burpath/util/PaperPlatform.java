package io.github.azenenen.burpath.util;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.Vector;

/** The real server. */
public final class PaperPlatform implements Platform {

    /** Blocks that a player can be inside of or stand on, but should not. */
    private static final Set<Material> HARMFUL = EnumSet.of(Material.FIRE, Material.SOUL_FIRE, Material.LAVA,
            Material.WATER, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.COBWEB,
            Material.CACTUS, Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.POINTED_DRIPSTONE, Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY,
            Material.TRIPWIRE);

    @Override
    public Set<Biome> biomeTag(Key tag) {
        return members(RegistryKey.BIOME, tag);
    }

    @Override
    public Set<DamageType> damageTag(Key tag) {
        return members(RegistryKey.DAMAGE_TYPE, tag);
    }

    private static <T extends Keyed> Set<T> members(RegistryKey<T> key, Key tag) {
        Registry<T> registry = RegistryAccess.registryAccess().getRegistry(key);
        return !registry.hasTag(key.tagKey(tag)) ? null : registry.getTag(key.tagKey(tag)).values().stream()
                .map(entry -> registry.getOrThrow(entry)).collect(Collectors.toSet());
    }

    @Override
    public boolean isUnderWater(Player player) {
        return player.isUnderWater();
    }

    @Override
    public float attackCharge(Player player) {
        return player.getAttackCooldown();
    }

    @Override
    public boolean isClear(Location from, Location to) {
        Vector way = to.toVector().subtract(from.toVector());
        double distance = way.length();
        return distance < 0.1
                || from.getWorld().rayTraceBlocks(from, way, distance, FluidCollisionMode.NEVER, true) == null;
    }

    @Override
    public boolean isSafe(Location location) {
        Block feet = location.getBlock();
        Block head = feet.getRelative(BlockFace.UP);
        Block ground = feet.getRelative(BlockFace.DOWN);
        return feet.isPassable() && head.isPassable() && ground.isSolid() && !ground.isPassable()
                && !HARMFUL.contains(feet.getType()) && !HARMFUL.contains(head.getType())
                && !HARMFUL.contains(ground.getType());
    }

    @Override
    public void push(LivingEntity target, Vector direction, double strength) {
        // Minecraft wants to know where the hit comes from.
        target.knockback(strength, -direction.getX(), -direction.getZ());
    }

    @Override
    public InventoryHolder holder(Inventory inventory) {
        return inventory.getHolder(false);
    }
}
