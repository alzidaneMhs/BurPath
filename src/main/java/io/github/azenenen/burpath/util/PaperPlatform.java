package io.github.azenenen.burpath.util;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The real server. */
public final class PaperPlatform implements Platform {

    private final Plugin plugin;

    public PaperPlatform(Plugin plugin) {
        this.plugin = plugin;
    }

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
    public boolean isInRain(Player player) {
        return player.isInRain();
    }

    @Override
    @SuppressWarnings("UnstableApiUsage")
    public boolean strike(LivingEntity target, Player attacker, double damage, DamageType type) {
        double health = target.getHealth() + target.getAbsorptionAmount();
        int pause = target.getNoDamageTicks();
        double last = target.getLastDamage();
        // Minecraft ignores blows that follow each other quickly. That must neither stop an ability, nor may an
        // ability protect somebody from the next blow with a sword.
        target.setNoDamageTicks(0);
        target.damage(damage, DamageSource.builder(type).withCausingEntity(attacker).withDirectEntity(attacker)
                .build());
        target.setNoDamageTicks(pause);
        target.setLastDamage(last);
        return target.isDead() || target.getHealth() + target.getAbsorptionAmount() < health;
    }

    @Override
    public boolean isPassable(Block block) {
        return block.isPassable();
    }

    @Override
    public void lightning(Location location) {
        location.getWorld().strikeLightningEffect(location);
    }

    @Override
    public void particles(List<Player> crowd, World world, Particle particle, double x, double y, double z, int count,
                          double spreadX, double spreadY, double spreadZ, double extra, Object data) {
        // Not forced, so that players who have turned particles down in their settings see fewer of them.
        world.spawnParticle(particle, crowd, null, x, y, z, count, spreadX, spreadY, spreadZ, extra, data, false);
    }

    @Override
    public BlockDisplay display(Location place, List<Player> crowd, Consumer<BlockDisplay> settings) {
        BlockDisplay drawn = place.getWorld().spawn(place, BlockDisplay.class, display -> {
            display.setPersistent(false);
            // Before anybody has been told about it.
            display.setVisibleByDefault(crowd == null);
            settings.accept(display);
        });
        if (crowd != null) {
            crowd.forEach(player -> player.showEntity(plugin, drawn));
        }
        return drawn;
    }

    @Override
    public Prop outline(Player viewer, Block block, Color color) {
        return display(block.getLocation(), List.of(viewer), display -> {
            display.setBlock(block.getBlockData());
            // A little smaller than the block, so that only the outline can be seen.
            display.setTransformation(new Transformation(new Vector3f(0.02f), new Quaternionf(),
                    new Vector3f(0.96f), new Quaternionf()));
            display.setGlowing(true);
            display.setGlowColorOverride(color);
        })::remove;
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
