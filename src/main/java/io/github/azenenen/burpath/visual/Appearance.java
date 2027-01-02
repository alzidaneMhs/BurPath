package io.github.azenenen.burpath.visual;

import java.util.List;

/**
 * What an ability looks like.
 *
 * @param cast   around the player
 * @param hit    at everybody that it reaches
 * @param charge around the player, each time that the ability comes closer to working. Also where a tornado begins
 */
public record Appearance(List<Cue> cast, List<Cue> hit, List<Cue> charge) {

    public static final Appearance NONE = new Appearance(List.of(), List.of(), List.of());
}
