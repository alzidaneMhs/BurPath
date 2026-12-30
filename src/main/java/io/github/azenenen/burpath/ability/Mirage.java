package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Prop;
import io.papermc.paper.math.Position;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

/**
 * Blocks that players nearby see although they are not there. The world never changes, so nothing can flow, burn or
 * be stolen, and nothing stays behind after a crash.
 */
final class Mirage implements Prop {

    private static final double SEEN_FROM = 64;

    private final World world;
    private Location center;
    private Map<Block, BlockData> shown = Map.of();
    /** Everybody who has been told about it, and so has to be told when it ends, wherever they are by then. */
    private final Set<UUID> viewers = new HashSet<>();

    Mirage(Location center) {
        this.world = center.getWorld();
        this.center = center;
    }

    /** Shows exactly these blocks. Whoever sees it already is only told what is different from before. */
    void show(Location around, Map<Block, BlockData> wanted) {
        center = around;
        Map<Position, BlockData> changes = new HashMap<>();
        shown.keySet().stream().filter(block -> !wanted.containsKey(block))
                .forEach(block -> changes.put(position(block), block.getBlockData()));
        wanted.forEach((block, look) -> {
            if (!look.equals(shown.get(block))) {
                changes.put(position(block), look);
            }
        });
        shown = Map.copyOf(wanted);
        if (!changes.isEmpty()) {
            for (Player player : world.getPlayers()) {
                if (viewers.contains(player.getUniqueId())) {
                    player.sendMultiBlockChange(changes);
                }
            }
        }
        welcome();
    }

    /** Shows it to those who have come closer since the last time. */
    void welcome() {
        if (shown.isEmpty()) {
            return;
        }
        Map<Position, BlockData> all = null;
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(center) <= SEEN_FROM * SEEN_FROM
                    && viewers.add(player.getUniqueId())) {
                if (all == null) {
                    all = new HashMap<>();
                    for (Map.Entry<Block, BlockData> entry : shown.entrySet()) {
                        all.put(position(entry.getKey()), entry.getValue());
                    }
                }
                player.sendMultiBlockChange(all);
            }
        }
    }

    private static Position position(Block block) {
        return Position.block(block.getX(), block.getY(), block.getZ());
    }

    @Override
    public void remove() {
        show(center, Map.of());
        viewers.clear();
    }
}
