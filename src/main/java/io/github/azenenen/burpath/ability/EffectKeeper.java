package io.github.azenenen.burpath.ability;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Makes the attributes and permanent potion effects of a player match what they should have. It only touches its
 * own: attribute modifiers whose name starts with {@code burpath:}, and potion effects it has noted on the player.
 * Doing it twice changes nothing the second time, so nothing can stack.
 */
public final class EffectKeeper {

    public static final String NAMESPACE = "burpath";
    private static final NamespacedKey POTIONS = new NamespacedKey(NAMESPACE, "potions");
    private static final NamespacedKey HEALTH = new NamespacedKey(NAMESPACE, "health");

    /** @param key names the modifier and must start with the namespace of BurPath */
    public record Bonus(Attribute attribute, NamespacedKey key, Operation operation, double amount) {
    }

    private final Set<UUID> working = new HashSet<>();

    public static double maxHealth(Player player) {
        AttributeInstance health = player.getAttribute(Attribute.MAX_HEALTH);
        return health == null ? 20 : health.getValue();
    }

    /** Whether a potion effect that changes right now is changed by this class. */
    boolean isWorkingOn(Player player) {
        return working.contains(player.getUniqueId());
    }

    /**
     * Applies exactly these effects and removes all others of BurPath.
     *
     * @param potions levels, starting with 1
     */
    public void apply(Player player, Collection<Bonus> bonuses, Map<PotionEffectType, Integer> potions) {
        working.add(player.getUniqueId());
        try {
            applyAttributes(player, bonuses);
            applyPotions(player, potions);
        } finally {
            working.remove(player.getUniqueId());
        }
    }

    private static void applyAttributes(Player player, Collection<Bonus> bonuses) {
        Map<Attribute, Map<NamespacedKey, Bonus>> wanted = new HashMap<>();
        for (Bonus bonus : bonuses) {
            wanted.computeIfAbsent(bonus.attribute(), key -> new HashMap<>()).put(bonus.key(), bonus);
        }
        double health = player.getHealth();
        for (Attribute attribute : Registry.ATTRIBUTE) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                applyAttribute(instance, wanted.getOrDefault(attribute, Map.of()));
            }
        }
        // Replacing a modifier lowers the maximum for a moment, which must not cost health.
        double allowed = Math.min(health, maxHealth(player));
        if (allowed > 0 && player.getHealth() != allowed) {
            player.setHealth(allowed);
        }
    }

    private static void applyAttribute(AttributeInstance instance, Map<NamespacedKey, Bonus> wanted) {
        Set<NamespacedKey> present = new HashSet<>();
        for (AttributeModifier modifier : List.copyOf(instance.getModifiers())) {
            if (!modifier.getKey().getNamespace().equals(NAMESPACE)) {
                continue;
            }
            Bonus bonus = wanted.get(modifier.getKey());
            if (bonus != null && bonus.amount() == modifier.getAmount()
                    && bonus.operation() == modifier.getOperation()) {
                present.add(modifier.getKey());
            } else {
                instance.removeModifier(modifier);
            }
        }
        for (Bonus bonus : wanted.values()) {
            if (!present.contains(bonus.key()) && bonus.amount() != 0) {
                // Transient modifiers are not saved, so nothing stays behind after a crash or without the plugin.
                instance.addTransientModifier(new AttributeModifier(bonus.key(), bonus.amount(), bonus.operation(),
                        EquipmentSlotGroup.ANY));
            }
        }
    }

    private static void applyPotions(Player player, Map<PotionEffectType, Integer> wanted) {
        Map<PotionEffectType, Integer> owned = readOwned(player);
        Map<PotionEffectType, Integer> before = Map.copyOf(owned);
        for (Map.Entry<PotionEffectType, Integer> entry : before.entrySet()) {
            PotionEffectType type = entry.getKey();
            if (entry.getValue().equals(wanted.get(type))) {
                continue;
            }
            PotionEffect current = player.getPotionEffect(type);
            if (isKept(current, entry.getValue())) {
                player.removePotionEffect(type);
            } else if (hides(current, entry.getValue())) {
                uncover(player, current, entry.getValue());
            }
            owned.remove(type);
        }
        for (Map.Entry<PotionEffectType, Integer> entry : wanted.entrySet()) {
            PotionEffectType type = entry.getKey();
            int level = entry.getValue();
            PotionEffect current = player.getPotionEffect(type);
            boolean ours = Integer.valueOf(level).equals(owned.get(type));
            // Something stronger stays. When it ends, the event about that brings us back here.
            boolean stronger = current != null && current.getAmplifier() > level - 1;
            boolean sameForever = isKept(current, level);
            if (!stronger && !sameForever && (ours || !owned.containsKey(type))) {
                player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, level - 1, true, false,
                        true));
                owned.put(type, level);
            }
        }
        if (!owned.equals(before)) {
            writeOwned(player, owned);
        }
    }

    private static boolean isKept(PotionEffect effect, int level) {
        return effect != null && effect.isInfinite() && effect.getAmplifier() == level - 1;
    }

    /** Whether our effect waits below a stronger one. */
    private static boolean hides(PotionEffect effect, int level) {
        for (PotionEffect next = effect; next != null; next = next.getHiddenPotionEffect()) {
            if (isKept(next, level)) {
                return true;
            }
        }
        return false;
    }

    /** Takes our effect away from below a stronger one. It would come back otherwise when the stronger one ends. */
    private static void uncover(Player player, PotionEffect strongest, int level) {
        List<PotionEffect> others = new ArrayList<>();
        for (PotionEffect next = strongest; next != null; next = next.getHiddenPotionEffect()) {
            if (!isKept(next, level)) {
                others.add(new PotionEffect(next.getType(), next.getDuration(), next.getAmplifier(), next.isAmbient(),
                        next.hasParticles(), next.hasIcon()));
            }
        }
        player.removePotionEffect(strongest.getType());
        // The weakest first, so that each of them is hidden by the next one again.
        others.reversed().forEach(player::addPotionEffect);
    }

    private static Map<PotionEffectType, Integer> readOwned(Player player) {
        Map<PotionEffectType, Integer> owned = new HashMap<>();
        String text = player.getPersistentDataContainer().getOrDefault(POTIONS, PersistentDataType.STRING, "");
        for (String entry : text.split(";")) {
            String[] parts = entry.split("=");
            NamespacedKey key = parts.length == 2 ? NamespacedKey.fromString(parts[0]) : null;
            PotionEffectType type = key == null ? null : Registry.MOB_EFFECT.get(key);
            if (type != null) {
                owned.put(type, Integer.valueOf(parts[1]));
            }
        }
        return owned;
    }

    private static void writeOwned(Player player, Map<PotionEffectType, Integer> owned) {
        PersistentDataContainer container = player.getPersistentDataContainer();
        if (owned.isEmpty()) {
            container.remove(POTIONS);
            return;
        }
        StringBuilder text = new StringBuilder();
        owned.forEach((type, level) -> text.append(text.isEmpty() ? "" : ";").append(type.getKey()).append('=')
                .append(level));
        container.set(POTIONS, PersistentDataType.STRING, text.toString());
    }

    /**
     * Removes everything before the player leaves. Health above the normal maximum would be lost when the player
     * is loaded again, so it is noted on the player.
     */
    public void remove(Player player) {
        double health = player.getHealth();
        apply(player, List.of(), Map.of());
        if (health > maxHealth(player)) {
            player.getPersistentDataContainer().set(HEALTH, PersistentDataType.DOUBLE, health);
        } else {
            player.getPersistentDataContainer().remove(HEALTH);
        }
    }

    /** Applies the effects for the first time after joining, and gives back the health noted when leaving. */
    public void restore(Player player, Collection<Bonus> bonuses, Map<PotionEffectType, Integer> potions) {
        Double noted = player.getPersistentDataContainer().get(HEALTH, PersistentDataType.DOUBLE);
        player.getPersistentDataContainer().remove(HEALTH);
        // With less than the normal maximum, the player was hurt in the meantime.
        boolean untouched = player.getHealth() >= maxHealth(player);
        apply(player, bonuses, potions);
        if (noted != null && untouched && noted > player.getHealth()) {
            player.setHealth(Math.min(noted, maxHealth(player)));
        }
    }
}
