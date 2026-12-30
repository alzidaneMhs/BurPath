package io.github.azenenen.burpath.visual;

/** Something that is drawn a little further with every tick. */
@FunctionalInterface
interface Scene {

    /**
     * Draws the next moment.
     *
     * @param age ticks since it began
     * @return whether it goes on
     */
    boolean draw(int age);

    /** Takes away what is still there. Always called at the end, also if it is stopped early. */
    default void end() {
    }
}
