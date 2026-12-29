package io.github.azenenen.burpath.integration;

import org.bukkit.Location;
import org.bukkit.entity.Player;

/** What the regions of a protection plugin allow. */
public interface RegionGuard {

    /** Allows everything, for servers without such a plugin. */
    RegionGuard NONE = new RegionGuard() {
        @Override
        public boolean allowsAbilities(Player player, Location location) {
            return true;
        }

        @Override
        public boolean canTeleport(Player player, Location location) {
            return true;
        }
    };

    boolean allowsAbilities(Player player, Location location);

    /** Whether an ability may move the player from, through or to this place. */
    boolean canTeleport(Player player, Location location);
}
