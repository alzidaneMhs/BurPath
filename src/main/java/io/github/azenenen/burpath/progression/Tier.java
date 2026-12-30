package io.github.azenenen.burpath.progression;

/**
 * One Tier from 1 on.
 *
 * @param level       needed level, see {@link TierTable#pathLevels}
 * @param maxHealth   added health points
 * @param miningSpeed share of extra block breaking speed
 * @param speed       level of the Speed effect, 0 for none
 * @param meleeDamage added damage points
 */
public record Tier(int number, int level, double maxHealth, double miningSpeed, int speed, double meleeDamage) {
}
