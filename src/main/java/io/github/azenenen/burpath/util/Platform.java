package io.github.azenenen.burpath.util;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.BlockDisplay;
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

    boolean isInRain(Player player);

    /**
     * Hurts somebody in the name of a player. It is not an attack by hand.
     *
     * @return whether they lost any health
     */
    boolean strike(LivingEntity target, Player attacker, double damage, DamageType type);

    /** Whether somebody can walk through a block, like air, grass or water. */
    boolean isPassable(Block block);

    /** Lightning that can be seen and heard, but does nothing. */
    void lightning(Location location);

    /**
     * Shows particles to certain players.
     *
     * @param count 0 for a single particle that flies off, with the spread as its way
     * @param data  what this kind of particle needs to know, or {@code null}
     */
    void particles(List<Player> crowd, World world, Particle particle, double x, double y, double z, int count,
                   double spreadX, double spreadY, double spreadZ, double extra, Object data);

    /**
     * Draws a block that is not part of the world and never saved with it.
     *
     * @param crowd who sees it, or {@code null} for everybody
     */
    BlockDisplay display(Location place, List<Player> crowd, Consumer<BlockDisplay> settings);

    /** Shows the outline of a block through walls, only to one player. */
    Prop outline(Player viewer, Block block, Color color);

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
