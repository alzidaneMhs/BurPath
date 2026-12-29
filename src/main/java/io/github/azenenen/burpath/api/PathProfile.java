package io.github.azenenen.burpath.api;

import java.util.UUID;

/**
 * The public state of a player.
 *
 * @param pathId   for example {@code sun}
 * @param pathName for example {@code Path of the Sun}
 * @param tier     from 0 to 5
 * @param title    without colors
 */
public record PathProfile(UUID player, String pathId, String pathName, int tier, String title) {
}
