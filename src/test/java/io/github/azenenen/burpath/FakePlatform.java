package io.github.azenenen.burpath;

import io.github.azenenen.burpath.util.Platform;
import java.util.Set;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.util.Vector;

/** Tests decide what the world looks like. */
public final class FakePlatform implements Platform {

    boolean underWater;
    float charge = 1;
    boolean clear = true;
    boolean safe = true;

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
    public float attackCharge(Player player) {
        return charge;
    }

    @Override
    public boolean isClear(Location from, Location to) {
        return clear;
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
