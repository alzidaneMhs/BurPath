package io.github.azenenen.burpath.ability;

import java.util.Set;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffectType;

/** An effect that stays for as long as its ability is on. Amounts are shares from 0 to 1 unless noted. */
public sealed interface Lasting {

    /** @param amount in the unit of the attribute, or a share of its base value */
    record AttributeBonus(Attribute attribute, Operation operation, double amount) implements Lasting {
    }

    /** @param level 1 is the weakest */
    record KeptPotion(PotionEffectType type, int level) implements Lasting {
    }

    /**
     * Less damage. Both conditions must match.
     *
     * @param types     empty for all
     * @param attackers empty for all; otherwise only damage from these creatures and their projectiles
     */
    record DamageReduction(Set<DamageType> types, Set<EntityType> attackers, double amount) implements Lasting {
    }

    /**
     * Nothing holds the player for as long as others.
     *
     * @param looks what they are held with, or empty for everything
     */
    record HoldResistance(Set<Look> looks, double amount) implements Lasting {
    }

    /** Heals the player by a share of the damage that their blows do. */
    record LifeSteal(double amount) implements Lasting {
    }

    /** Shortens bad potion effects. */
    record PotionResistance(Set<PotionEffectType> types, double amount) implements Lasting {
    }

    /** Shortens the time between two ender pearls. */
    record PearlCooldown(double amount) implements Lasting {
    }

    /** Slows down hunger. */
    record HungerReduction(double amount) implements Lasting {
    }

    /** Heals more when a full stomach heals. */
    record Regeneration(double amount) implements Lasting {
    }

    /** Makes creatures notice the player later. */
    record Stealth(double amount) implements Lasting {
    }

    /**
     * More damage by the player.
     *
     * @param targets  empty for all
     * @param affected only to those who have one of these potion effects, or empty for all
     * @param after    only for so many ticks after the player has teleported, or 0 for always
     */
    record DamageBonus(Set<EntityType> targets, Set<PotionEffectType> affected, int after, double amount)
            implements Lasting {

        boolean isFor(Entity target) {
            return (targets.isEmpty() || targets.contains(target.getType()))
                    && (affected.isEmpty() || target instanceof LivingEntity living
                    && affected.stream().anyMatch(living::hasPotionEffect));
        }
    }

    /** Breaks some blocks faster. */
    record MiningBonus(Set<Material> blocks, double amount) implements Lasting {
    }

    /**
     * Golden hearts that come back.
     *
     * @param amount in health points
     * @param refill how long they take to come back after some of them were lost, in ticks
     */
    record GoldenHearts(double amount, int refill) implements Lasting {
    }

    /** Lava becomes solid under the feet of the player. */
    record LavaWalk() implements Lasting {
    }
}
