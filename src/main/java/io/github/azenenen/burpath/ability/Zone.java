package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.visual.Brush;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

/**
 * An area that stays for a while and does the same thing again and again.
 *
 * @param interval         between two times, in ticks
 * @param follows          whether it moves with the player
 * @param onlyIfNeeded     whether it does not even start without anything to do
 * @param stopsProjectiles whether arrows and everything else that flies stops in it
 * @param reduction        share of damage that does not reach the player while they are inside
 * @param against          only damage from these creatures, or empty for all
 * @param reductionOthers  the share if somebody else has caused the damage
 * @param strikesBack      damage to everybody who hits the player with their hands
 * @param edge             drawn around it, or {@code null}
 * @param mist             drawn inside it, or {@code null}
 * @param ground           what the ground looks like, or {@code null}
 * @param whirl            carries everybody whom its actions have reached up into the air, or {@code null}
 */
public record Zone(double radius, int duration, int interval, boolean follows, boolean onlyIfNeeded,
                   boolean stopsProjectiles, double reduction, Set<EntityType> against, double reductionOthers,
                   double strikesBack, List<Action> actions, Brush edge, Brush mist, Ground ground,
                   Whirls.Whirl whirl)
        implements Action {

    /**
     * Blocks that seem to be there.
     *
     * @param onTop whether they are on the ground, like fire, and not part of it
     * @param share how much of the ground has them, from 0 to 1
     */
    public record Ground(BlockData look, boolean onTop, double share) {

        private static final int UP = 3;
        private static final int DOWN = 5;

        Map<Block, BlockData> around(Location center, double radius, Platform platform) {
            Map<Block, BlockData> blocks = new HashMap<>();
            Block middle = center.getBlock();
            int reach = (int) radius;
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    if (x * x + z * z <= radius * radius && isChosen(middle.getX() + x, middle.getZ() + z)) {
                        add(blocks, middle.getRelative(x, UP, z), platform);
                    }
                }
            }
            return blocks;
        }

        /** Looks random, but is always the same for the same place, so that nothing flickers. */
        private boolean isChosen(int x, int z) {
            return Math.floorMod(x * 7919 ^ z * 104729, 1000) < share * 1000;
        }

        private void add(Map<Block, BlockData> blocks, Block highest, Platform platform) {
            Block above = highest;
            for (int i = 0; i < UP + DOWN; i++) {
                Block below = above.getRelative(BlockFace.DOWN);
                if (platform.isPassable(above) && !above.isLiquid() && below.getType().isOccluding()) {
                    blocks.put(onTop ? above : below, look);
                    return;
                }
                above = below;
            }
        }
    }

    /** The share of damage that does not reach the player while they are inside. */
    double reduction(DamageSource source, Player player) {
        Entity cause = source.getCausingEntity();
        if (against.isEmpty() || cause != null && against.contains(cause.getType())) {
            return reduction;
        }
        return cause == null || cause.equals(player) ? 0 : reductionOthers;
    }

    @Override
    public boolean needsFight() {
        return onlyIfNeeded && actions.stream().allMatch(Action::needsFight);
    }

    @Override
    public boolean run(Context context) {
        if (onlyIfNeeded && !Action.runAll(actions, context)) {
            return false;
        }
        context.powers().zones().open(this, context);
        return true;
    }
}
