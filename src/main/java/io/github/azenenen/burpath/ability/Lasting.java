package io.github.azenenen.burpath.ability;

import java.util.Set;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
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
}
