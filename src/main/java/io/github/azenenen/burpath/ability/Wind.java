package io.github.azenenen.burpath.ability;

import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

/** Moves creatures and players through the air. Whoever resists knockback resists the wind as well. */
final class Wind {

    /** Nobody is thrown past the middle and out again on the other side, even if it pulls twice a second. */
    private static final double SHARE_OF_WAY = 0.12;
    /** Blocks above the middle. Whoever is there already is not carried any higher. */
    private static final double HIGHEST = 3;

    private Wind() {
    }

    /**
     * @param center what the wind pulls them to
     * @param pull   at most this fast, in blocks per tick
     * @param lift   how fast they rise
     */
    static void carry(LivingEntity target, Location center, double pull, double lift) {
        AttributeInstance resistance = target.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
        double left = resistance == null ? 1 : 1 - Math.clamp(resistance.getValue(), 0, 1);
        if (left == 0 || target.isInsideVehicle()) {
            return;
        }
        Vector velocity = target.getVelocity();
        Vector way = center.toVector().subtract(target.getLocation().toVector()).setY(0);
        double distance = way.length();
        if (pull > 0 && distance > 0.1) {
            way.multiply(Math.min(pull, distance * SHARE_OF_WAY) * left / distance);
            velocity.setX(way.getX()).setZ(way.getZ());
        }
        // Whoever has wings would only be glad about it.
        if (lift > 0 && !(target instanceof Player player && player.isGliding())
                && target.getLocation().getY() < center.getY() + HIGHEST) {
            velocity.setY(Math.max(velocity.getY(), lift * left));
        }
        target.setVelocity(velocity);
    }
}
