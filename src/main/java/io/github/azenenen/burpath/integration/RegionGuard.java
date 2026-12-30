package io.github.azenenen.burpath.integration;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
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

        @Override
        public boolean canHarm(Player player, LivingEntity target) {
            return true;
        }

        @Override
        public boolean canBuild(Player player, Block block) {
            return true;
        }
    };

    boolean allowsAbilities(Player player, Location location);

    /** Whether an ability may move the player from, through or to this place. */
    boolean canTeleport(Player player, Location location);

    /** Whether a player may hurt another player, or a creature that is not a monster. */
    boolean canHarm(Player player, LivingEntity target);

    boolean canBuild(Player player, Block block);
}
