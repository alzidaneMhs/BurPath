package io.github.azenenen.burpath.visual;

import java.util.List;
import net.kyori.adventure.text.format.TextColor;

/**
 * What belongs to a Path.
 *
 * @param symbol  one letter that stands for it, or an empty text
 * @param accent  the second color, or {@code null}
 * @param advance when somebody chooses the Path or reaches a Tier. Empty for the simple rings of particles
 * @param last    when somebody reaches the final Tier
 * @param fight   when somebody begins to fight
 * @param motes   circle around players at the final Tier. Empty for the particle of the Path
 */
public record PathLook(String symbol, TextColor accent, List<Cue> advance, List<Cue> last, List<Cue> fight,
                       List<Brush> motes) {

    public static final PathLook NONE = new PathLook("", null, List.of(), List.of(), List.of(), List.of());
}
