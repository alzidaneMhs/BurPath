package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Platform;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

/** Something that must be true for an ability to work. */
@FunctionalInterface
public interface Condition {

    /** @param ticksSinceCombat time since the player last gave or took damage */
    record Situation(Player player, Platform platform, long ticksSinceCombat) {
    }

    boolean test(Situation situation);

    static Condition inWater(boolean wanted) {
        return situation -> situation.player().isInWater() == wanted;
    }

    static Condition underWater(boolean wanted) {
        return situation -> situation.platform().isUnderWater(situation.player()) == wanted;
    }

    static Condition sneaking(boolean wanted) {
        return situation -> situation.player().isSneaking() == wanted;
    }

    static Condition sprinting(boolean wanted) {
        return situation -> situation.player().isSprinting() == wanted;
    }

    static Condition environment(Set<World.Environment> environments) {
        return situation -> environments.contains(situation.player().getWorld().getEnvironment());
    }

    static Condition biome(Set<Biome> biomes) {
        return situation -> biomes.contains(situation.player().getLocation().getBlock().getBiome());
    }

    static Condition belowY(double y) {
        return situation -> situation.player().getLocation().getY() < y;
    }

    static Condition light(int min, int max) {
        return situation -> {
            int light = situation.player().getEyeLocation().getBlock().getLightLevel();
            return light >= min && light <= max;
        };
    }

    /** Also true for layers such as snow, which a player stands in rather than on. */
    static Condition standingOn(Set<Material> blocks) {
        return situation -> {
            Block feet = situation.player().getLocation().getBlock();
            return blocks.contains(feet.getType()) || blocks.contains(feet.getRelative(BlockFace.DOWN).getType());
        };
    }

    static Condition outOfCombat(int ticks) {
        return situation -> situation.ticksSinceCombat() >= ticks;
    }

    static Condition belowHealth(double share) {
        return situation -> healthShare(situation.player()) < share;
    }

    static double healthShare(Player player) {
        return player.getHealth() / EffectKeeper.maxHealth(player);
    }
}
