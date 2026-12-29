package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.SoundSpec;
import java.util.List;
import java.util.Set;
import org.bukkit.Particle;

/**
 * An ability as written in abilities.yml.
 *
 * @param path           ID of the Path it belongs to
 * @param tier           from which on it is available
 * @param replaces       IDs of abilities that this one turns off
 * @param permission     that is needed for it, or an empty text
 * @param enabled        {@code false} if it is turned off in the file
 * @param pvp            whether it reacts to other players
 * @param ignoresRegions whether it works where a region turns abilities off
 * @param trigger        {@code null} unless the type is triggered
 * @param interval       in ticks, for periodic abilities
 * @param cooldown       in ticks, for triggered abilities
 * @param sound          or {@code null}
 * @param particle       or {@code null}
 */
public record Ability(String id, String path, int tier, AbilityType type, String name, String description,
                      Set<String> replaces, String permission, Set<String> disabledWorlds, boolean enabled,
                      boolean pvp, boolean ignoresRegions, Trigger trigger, int interval, int cooldown,
                      List<Condition> conditions, List<Lasting> lasting, List<Action> actions, SoundSpec sound,
                      Particle particle) {

    /** Whether it shows its own text when it runs. */
    public boolean hasOwnText() {
        return actions.stream().anyMatch(Action::hasOwnText);
    }
}
