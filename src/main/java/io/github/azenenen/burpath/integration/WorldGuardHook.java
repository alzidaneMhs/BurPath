package io.github.azenenen.burpath.integration;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Only load this class if WorldGuard is installed. */
final class WorldGuardHook implements RegionGuard {

    private static final String FLAG = "burpath-abilities";

    private final StateFlag abilities;

    private WorldGuardHook(StateFlag abilities) {
        this.abilities = abilities;
    }

    /** Adds the region flag. WorldGuard only accepts that before it is enabled. */
    static RegionGuard register() {
        FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
        try {
            StateFlag flag = new StateFlag(FLAG, true);
            registry.register(flag);
            return new WorldGuardHook(flag);
        } catch (FlagConflictException | IllegalStateException exception) {
            // The flag is already there if the plugin was loaded a second time.
            Flag<?> present = registry.get(FLAG);
            if (present instanceof StateFlag flag) {
                return new WorldGuardHook(flag);
            }
            throw new IllegalStateException("The region flag " + FLAG + " could not be added", exception);
        }
    }

    private static ApplicableRegionSet regions(Location location) {
        return WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                .getApplicableRegions(BukkitAdapter.adapt(location));
    }

    @Override
    public boolean allowsAbilities(Player player, Location location) {
        return regions(location).testState(WorldGuardPlugin.inst().wrapPlayer(player), abilities);
    }

    @Override
    public boolean canTeleport(Player player, Location location) {
        LocalPlayer local = WorldGuardPlugin.inst().wrapPlayer(player);
        return regions(location).testState(local, abilities, Flags.ENDERPEARL, Flags.ENTRY);
    }
}
