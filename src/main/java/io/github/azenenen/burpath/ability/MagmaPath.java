package io.github.azenenen.burpath.ability;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.block.EntityBlockFormEvent;

/** Lava that is magma for as long as somebody walks on it. Afterwards it is the same lava again. */
public final class MagmaPath {

    private static final int INTERVAL = 20;
    private static final int LASTS = 5 * 20;
    private static final double NEAR = 2.5;

    private static final class Step {
        private final BlockData lava;
        private final UUID walker;
        private int until;

        private Step(BlockData lava, UUID walker, int until) {
            this.lava = lava;
            this.walker = walker;
            this.until = until;
        }
    }

    private final Powers powers;
    private final Map<Block, Step> steps = new HashMap<>();

    MagmaPath(Powers powers) {
        this.powers = powers;
    }

    /** Hardens the lava below a player, three blocks wide in both directions. */
    public void walk(Player player, Location feet) {
        Block at = feet.getBlock();
        Block below = at.getRelative(BlockFace.DOWN);
        if (at.isLiquid()) {
            return;
        }
        if (powers.platform().isPassable(below) && below.getType() != Material.LAVA) {
            // Falling or jumping. The next block may be the lava already.
            below = below.getRelative(BlockFace.DOWN);
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Block block = below.getRelative(x, 0, z);
                Step step = steps.get(block);
                if (step != null) {
                    step.until = powers.now() + LASTS;
                } else if (block.getType() == Material.LAVA && isOpen(block.getRelative(BlockFace.UP))) {
                    harden(player, block);
                }
            }
        }
    }

    private boolean isOpen(Block block) {
        return powers.platform().isPassable(block) && !block.isLiquid();
    }

    private void harden(Player player, Block block) {
        BlockState magma = block.getState();
        magma.setType(Material.MAGMA_BLOCK);
        // The same event as for Frost Walker, so that protection plugins know what to do.
        if (!powers.regions().canBuild(player, block) || !new EntityBlockFormEvent(player, block, magma).callEvent()) {
            return;
        }
        steps.put(block, new Step(block.getBlockData(), player.getUniqueId(), powers.now() + LASTS));
        block.setType(Material.MAGMA_BLOCK, false);
    }

    void tick() {
        if (steps.isEmpty() || powers.now() % INTERVAL != 0) {
            return;
        }
        for (Block block : List.copyOf(steps.keySet())) {
            Step step = steps.get(block);
            if (powers.now() >= step.until && !isNear(block, block.getWorld().getPlayers(), step.walker)) {
                restore(block);
            }
        }
    }

    private static boolean isNear(Block block, List<Player> players, UUID walker) {
        Location middle = block.getLocation().toCenterLocation();
        return players.stream().anyMatch(player -> player.getUniqueId().equals(walker)
                && player.getLocation().distanceSquared(middle) <= NEAR * NEAR);
    }

    private void restore(Block block) {
        Step step = steps.remove(block);
        if (block.getType() == Material.MAGMA_BLOCK) {
            block.setBlockData(step.lava, false);
        }
    }

    void restoreAll() {
        List.copyOf(steps.keySet()).forEach(this::restore);
    }

    /** Whether a block is lava that only looks like magma for the moment. */
    public boolean isStep(Block block) {
        return steps.containsKey(block);
    }
}
