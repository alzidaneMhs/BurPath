package io.github.azenenen.burpath.util;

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

/** Server functions that the simulated server of the tests does not have. */
public interface Platform {

    /** The members of a tag, or {@code null} if there is no such tag. */
    Set<Biome> biomeTag(Key tag);

    /** The members of a tag, or {@code null} if there is no such tag. */
    Set<DamageType> damageTag(Key tag);

    boolean isUnderWater(Player player);

    /** How far the next swing is charged, from 0 to 1. */
    float attackCharge(Player player);

    /** Whether no solid block is between two places. */
    boolean isClear(Location from, Location to);

    /** Whether a player can stand at these feet without being hurt or stuck. */
    boolean isSafe(Location feet);

    /** Pushes a creature in a direction, less if it resists knockback. */
    void push(LivingEntity target, Vector direction, double strength);

    /** The owner of an inventory, without copying the contents if it is a block. */
    InventoryHolder holder(Inventory inventory);
}
