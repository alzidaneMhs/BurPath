package io.github.azenenen.burpath.visual;

/**
 * When and where a shape is shown.
 *
 * @param delay   in ticks
 * @param atStart whether it is where the player was at first, for example before a teleport
 * @param follows whether it goes with the player or creature
 */
public record Cue(Shape shape, int delay, boolean atStart, boolean follows) {

    public static Cue now(Shape shape) {
        return new Cue(shape, 0, false, false);
    }
}
