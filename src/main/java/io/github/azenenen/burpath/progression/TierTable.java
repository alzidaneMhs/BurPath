package io.github.azenenen.burpath.progression;

import java.util.List;

/**
 * Requirements and rewards of all Tiers.
 *
 * @param pathLevels    whether the levels are those of the Path, which only grow, or those of Minecraft
 * @param exactLevel    only with the levels of Minecraft
 * @param consumeLevels only with the levels of Minecraft
 * @param quests        whether the quest of a Tier has to be done
 * @param tiers starts with Tier 1 and always has every Tier up to {@link #HIGHEST}
 */
public record TierTable(int maxTier, boolean pathLevels, boolean exactLevel, boolean consumeLevels, boolean quests,
                        boolean confirmation, List<Tier> tiers) {

    public static final int HIGHEST = 5;

    /** Everything a player at a Tier gets, together with the Tiers before it. */
    public record Rewards(double maxHealth, double miningSpeed, int speed, double meleeDamage) {
    }

    public Tier tier(int number) {
        return tiers.get(number - 1);
    }

    /** The experience points on the Path that somebody at a saved Tier must have collected at least. */
    public long points(int savedTier) {
        int tier = Math.clamp(savedTier, 0, HIGHEST);
        return tier == 0 ? 0 : Experience.points(tier(tier).level());
    }

    /** The Tier that counts for a saved one, which can be too high after the limit was lowered. */
    public int effective(int savedTier) {
        return Math.clamp(savedTier, 0, maxTier);
    }

    public Rewards rewards(int tier) {
        double health = 0;
        double mining = 0;
        int speed = 0;
        double damage = 0;
        for (Tier each : tiers.subList(0, effective(tier))) {
            health += each.maxHealth();
            mining += each.miningSpeed();
            speed = Math.max(speed, each.speed());
            damage += each.meleeDamage();
        }
        return new Rewards(health, mining, speed, damage);
    }

    public boolean levelFits(int level, int required) {
        return exactLevel ? level == required : level >= required;
    }
}
