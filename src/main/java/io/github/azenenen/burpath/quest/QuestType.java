package io.github.azenenen.burpath.quest;

/** What a player has to do. The amount of a quest counts these. */
public enum QuestType {
    /** Creatures that the player defeated. */
    KILL,
    /** Blocks that the player broke, without Silk Touch. */
    MINE,
    /** Young animals that the player got by feeding their parents. */
    BREED,
    /** What the player pulled out of the water. */
    FISH,
    /** Projectiles that the player threw or shot. */
    THROW,
    /** Blocks that the player moved while the conditions were met. */
    TRAVEL
}
