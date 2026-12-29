package io.github.azenenen.burpath.api;

import java.util.Collection;
import java.util.Optional;
import org.bukkit.entity.Player;

/**
 * Access for other plugins. Obtain it with
 * {@code Bukkit.getServicesManager().load(BurPathApi.class)}. Call it on the main thread.
 */
public interface BurPathApi {

    /** IDs of all Paths. */
    Collection<String> paths();

    /** Empty if the player has not chosen a Path or is still being loaded. */
    Optional<PathProfile> profile(Player player);

    /** Whether the player has reached an ability, it is turned on and no better one has replaced it. */
    boolean hasAbility(Player player, String abilityId);
}
