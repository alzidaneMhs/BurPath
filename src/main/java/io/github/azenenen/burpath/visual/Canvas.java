package io.github.azenenen.burpath.visual;

import io.github.azenenen.burpath.util.Platform;
import java.util.List;
import org.bukkit.World;
import org.bukkit.entity.Player;

/**
 * Draws particles, only for those who are close enough to see them.
 *
 * @param amount what numbers of particles are multiplied with
 */
public record Canvas(Platform platform, World world, List<Player> crowd, double amount) {

    boolean isEmpty() {
        return crowd.isEmpty();
    }

    /** How many particles to draw instead of the wanted number. */
    int amount(double wanted) {
        return Math.max(1, (int) Math.round(wanted * amount));
    }

    /** One particle that stays where it is, as far as its kind does. */
    public void dot(Brush brush, double x, double y, double z) {
        puff(brush, x, y, z, 1, 0, 0);
    }

    /** Particles in a small cloud. */
    public void puff(Brush brush, double x, double y, double z, int count, double spread, double speed) {
        if (!isEmpty()) {
            platform.particles(crowd, world, brush.particle(), x, y, z, count, spread, spread, spread, speed,
                    brush.data());
        }
    }

    /** One particle that flies off. */
    void fling(Brush brush, double x, double y, double z, double wayX, double wayY, double wayZ) {
        if (!isEmpty()) {
            // Without a number, the spread is the way it goes.
            platform.particles(crowd, world, brush.particle(), x, y, z, 0, wayX, wayY, wayZ, 1, brush.data());
        }
    }
}
