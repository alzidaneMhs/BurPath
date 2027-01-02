package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.util.Prop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.Vector;

/** Tests decide what the world looks like. */
public final class FakePlatform implements Platform {

    boolean underWater;
    boolean rain;
    float charge = 1;
    boolean clear = true;
    /** Walls between two places. */
    BiPredicate<Location, Location> sight = (from, to) -> true;
    boolean safe = true;
    int lightning;
    /** What abilities have hurt somebody with. */
    final List<DamageType> strikes = new ArrayList<>();
    /** Particles, and who was shown them. */
    record Dot(List<Player> crowd, Particle particle, Location place, int count, Vector spread, double extra,
               Object data) {
    }

    final List<Dot> dots = new ArrayList<>();
    /** Who sees a block that is drawn, or {@code null} for everybody. */
    final Map<BlockDisplay, List<Player>> crowds = new HashMap<>();
    /** Blocks that somebody sees through walls right now. */
    final List<Block> outlined = new ArrayList<>();

    /** The tags exist, but stay empty: which biomes they have is up to Minecraft. */
    @Override
    public Set<Biome> biomeTag(Key tag) {
        return tag.value().startsWith("is_") ? Set.of() : null;
    }

    @Override
    public Set<DamageType> damageTag(Key tag) {
        return tag.value().equals("is_fire") ? Set.of(DamageType.IN_FIRE, DamageType.LAVA) : null;
    }

    @Override
    public boolean isUnderWater(Player player) {
        return underWater;
    }

    @Override
    public boolean isInRain(Player player) {
        return rain;
    }

    @Override
    @SuppressWarnings({"UnstableApiUsage", "deprecation", "removal"})
    public boolean strike(LivingEntity target, Player attacker, double damage, DamageType type) {
        EntityDamageEvent event = PluginTestBase.land(target, attacker, DamageCause.CUSTOM,
                DamageSource.builder(type).withCausingEntity(attacker).withDirectEntity(attacker).build(), damage);
        if (event.isCancelled()) {
            return false;
        }
        strikes.add(type);
        return true;
    }

    @Override
    public boolean isPassable(Block block) {
        return !block.getType().isSolid();
    }

    @Override
    public void lightning(Location location) {
        lightning++;
    }

    @Override
    public void particles(List<Player> crowd, World world, Particle particle, double x, double y, double z, int count,
                          double spreadX, double spreadY, double spreadZ, double extra, Object data) {
        // The real server refuses everything else.
        assertTrue(data == null ? particle.getDataType() == Void.class : particle.getDataType().isInstance(data),
                particle + " with " + data);
        dots.add(new Dot(crowd, particle, new Location(world, x, y, z), count,
                new Vector(spreadX, spreadY, spreadZ), extra, data));
    }

    @Override
    public BlockDisplay display(Location place, List<Player> crowd, Consumer<BlockDisplay> settings) {
        BlockDisplay display = place.getWorld().spawn(place, BlockDisplay.class, settings::accept);
        display.setPersistent(false);
        crowds.put(display, crowd);
        return display;
    }

    @Override
    public Prop outline(Player viewer, Block block, Color color) {
        outlined.add(block);
        return () -> outlined.remove(block);
    }

    @Override
    public float attackCharge(Player player) {
        return charge;
    }

    @Override
    public boolean isClear(Location from, Location to) {
        return clear && sight.test(from, to);
    }

    @Override
    public boolean isSafe(Location feet) {
        return safe;
    }

    @Override
    public void push(LivingEntity target, Vector direction, double strength) {
        target.setVelocity(direction.clone().multiply(strength));
    }

    @Override
    public InventoryHolder holder(Inventory inventory) {
        // The simulated players have no crafting inventory.
        return inventory == null ? null : inventory.getHolder();
    }
}
