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
 * @param every          how often the trigger has to happen until it works, for triggered abilities. 1 is every time
 * @param interval       in ticks, for periodic abilities
 * @param cooldown       in ticks, for triggered and active abilities
 * @param sound          or {@code null}
 * @param particle       or {@code null}
 */
public record Ability(String id, String path, int tier, AbilityType type, String name, String description,
                      Set<String> replaces, String permission, Set<String> disabledWorlds, boolean enabled,
                      boolean pvp, boolean ignoresRegions, Trigger trigger, int every, int interval, int cooldown,
                      List<Condition> conditions, List<Kept> lasting, List<Action> actions, SoundSpec sound,
                      Particle particle) {

    /** @param conditions that this effect needs in addition to those of the ability */
    public record Kept(List<Condition> conditions, Lasting effect) {
    }

    /** Whether it shows its own text when it runs. */
    public boolean hasOwnText() {
        return actions.stream().anyMatch(Action::hasOwnText);
    }

    /** Whether the player can start it while they are frozen. */
    public boolean breaksFree() {
        return actions.stream().anyMatch(Action::breaksFree);
    }

    /** Whether nothing of it can happen outside of a fight. */
    public boolean needsFight() {
        return type != AbilityType.ACTIVE && !actions.isEmpty() && actions.stream().allMatch(Action::needsFight);
    }

    /** How far away somebody can be so that it still does something to them, or 0 if it is not about others. */
    public double reach() {
        return actions.stream().mapToDouble(Action::reach).max().orElse(0);
    }
}
