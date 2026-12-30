package io.github.azenenen.burpath.progression;

import org.bukkit.entity.Player;

/** Minecraft's rules for how many experience points a level takes. */
public final class Experience {

    private Experience() {
    }

    /** All points it takes to get from nothing to a level. */
    public static long points(long level) {
        if (level <= 16) {
            return level * level + 6 * level;
        }
        return level <= 31 ? level * (5 * level - 81) / 2 + 360 : level * (9 * level - 325) / 2 + 2220;
    }

    /** The level that these points are enough for. */
    public static int level(long points) {
        int low = 0;
        int high = 1;
        while (points(high) <= points && high < 1 << 30) {
            low = high;
            high *= 2;
        }
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (points(middle) <= points) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** The points a player has right now. */
    public static long of(Player player) {
        int level = player.getLevel();
        return points(level) + Math.round(player.getExp() * (points(level + 1) - points(level)));
    }
}
