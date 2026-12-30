package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.util.Durations;
import io.github.azenenen.burpath.util.Prop;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Creatures and players that cannot move for a while. */
public final class Holds {

    /** Noted on creatures, so that one that is saved while it cannot move is set free when it is loaded again. */
    private static final NamespacedKey MARK = new NamespacedKey(EffectKeeper.NAMESPACE, "held");
    /** Not in the namespace of {@link EffectKeeper}, which would remove it. */
    private static final NamespacedKey STILL = new NamespacedKey("burpath-held", "still");
    private static final int DROWNING_INTERVAL = 20;
    /** Players see frost at the edge of their screen. With 140, Minecraft would start to hurt them. */
    private static final int NEARLY_FROZEN = 130;
    /** Counted from 0, so this is Slowness IV. */
    private static final int BOSS_SLOWNESS = 3;
    /** How many get everything that there is to see and hear in the same tick. */
    private static final int MOST_SHOWN = 16;
    /** Whoever is free again sooner than this was not held at all. */
    private static final int SHORTEST = 5;
    /** Whoever gets further away than this was teleported, for example by an ender pearl, and is free. */
    private static final double ESCAPED = 3;

    private static final class Hold {
        private final LivingEntity target;
        private final Location place;
        private int until;
        private Look look;
        private Prop prop;
        /** Whoever cannot see this player does not see how it ends either. */
        private Player by;
        /** Whether BurPath has turned the creature off, and not somebody else before. */
        private boolean stopped;
        private Player drownedBy;
        private double drowning;
        private int nextDrowning;

        private Hold(LivingEntity target) {
            this.target = target;
            this.place = target.getLocation();
        }
    }

    private final Powers powers;
    private final Map<UUID, Hold> held = new HashMap<>();
    private int countedTick;
    private int counted;

    Holds(Powers powers) {
        this.powers = powers;
    }

    /**
     * Keeps somebody in place. Bosses are too strong for that and only get much slower.
     *
     * @param wanted   how long, in ticks. Some players are free sooner
     * @param drowning damage per second, 0 for none
     */
    void hold(LivingEntity target, Player by, int wanted, Look look, double drowning) {
        if (Powers.isBoss(target)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, wanted, BOSS_SLOWNESS, true, false,
                    true));
            return;
        }
        int ticks = (int) (wanted * powers.holdLeft(target, look));
        if (ticks < SHORTEST) {
            powers.stage().melt(target, by, look == Look.ICE);
            return;
        }
        Hold hold = held.get(target.getUniqueId());
        if (hold == null) {
            hold = new Hold(target);
            held.put(target.getUniqueId(), hold);
            stop(hold);
            if (target instanceof Player player) {
                // Nobody sees much from inside a block of ice, and it should not feel like a broken server.
                Messages messages = powers.configuration().messages();
                player.sendActionBar(messages.text("ability.held", "time", Durations.write(messages, ticks)));
            }
        }
        hold.until = Math.max(hold.until, powers.now() + ticks);
        if (hold.look != look && (hold.look == null || look != Look.NONE)) {
            if (hold.prop != null) {
                hold.prop.remove();
            }
            hold.look = look;
            boolean shown = isWorthShowing();
            hold.prop = Props.around(target, look, shown, powers);
            hold.by = by;
            if (shown && look.startSound() != null) {
                powers.stage().sound(target.getLocation(), look.startSound(), 0.8f, 1.2f);
            }
        }
        if (drowning > 0) {
            hold.drownedBy = by;
            hold.drowning = drowning;
            hold.nextDrowning = powers.now() + DROWNING_INTERVAL;
        }
    }

    /** Whoever freezes or sets free a whole farm at once needs neither all the crystals nor all the noise. */
    private boolean isWorthShowing() {
        if (countedTick != powers.now()) {
            countedTick = powers.now();
            counted = 0;
        }
        return counted++ < MOST_SHOWN;
    }

    private static void stop(Hold hold) {
        if (hold.target instanceof Mob mob) {
            if (mob.hasAI()) {
                mob.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
                mob.setAI(false);
                hold.stopped = true;
            }
        } else if (hold.target instanceof Player player) {
            player.leaveVehicle();
            for (Attribute attribute : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null && instance.getModifier(STILL) == null) {
                    instance.addTransientModifier(new AttributeModifier(STILL, -1,
                            AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
                }
            }
        }
        hold.target.setVelocity(new Vector());
    }

    void tick() {
        if (held.isEmpty()) {
            return;
        }
        for (Hold hold : List.copyOf(held.values())) {
            LivingEntity target = hold.target;
            if (powers.now() >= hold.until || target.isDead() || !target.isValid() || hasEscaped(hold)) {
                release(hold);
                continue;
            }
            if (target instanceof Creeper creeper) {
                // The fuse burns on even without a mind of its own.
                creeper.setFuseTicks(0);
            }
            if (target instanceof Player && hold.prop != null
                    && target.getLocation().distanceSquared(hold.place) > 0.01) {
                hold.place.setY(target.getLocation().getY());
                hold.prop.moveTo(hold.place);
            }
            if (hold.look == Look.ICE) {
                target.setFreezeTicks(Math.max(target.getFreezeTicks(), NEARLY_FROZEN));
            }
            if (hold.drowning > 0 && powers.now() >= hold.nextDrowning) {
                hold.nextDrowning = powers.now() + DROWNING_INTERVAL;
                target.setRemainingAir(0);
                powers.strike(hold.drownedBy, target, hold.drowning, DamageType.MAGIC);
            }
        }
    }

    private static boolean hasEscaped(Hold hold) {
        Location now = hold.target.getLocation();
        return !now.getWorld().equals(hold.place.getWorld())
                || Math.hypot(now.getX() - hold.place.getX(), now.getZ() - hold.place.getZ()) > ESCAPED;
    }

    private void release(Hold hold) {
        held.remove(hold.target.getUniqueId());
        if (hold.stopped && hold.target instanceof Mob mob) {
            wake(mob);
        } else if (hold.target instanceof Player player) {
            for (Attribute attribute : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH)) {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    instance.removeModifier(STILL);
                }
            }
        }
        if (hold.prop != null) {
            hold.prop.remove();
        }
        if (!isWorthShowing()) {
            return;
        }
        if (hold.look.debris() != null) {
            powers.stage().shatter(hold.target, hold.look.debris().createBlockData(), hold.by);
        }
        if (hold.look.endSound() != null) {
            powers.stage().sound(hold.target.getLocation(), hold.look.endSound(), 0.8f, 1);
        }
    }

    private static void wake(Mob mob) {
        mob.setAI(true);
        mob.getPersistentDataContainer().remove(MARK);
    }

    void releaseAll() {
        List.copyOf(held.values()).forEach(this::release);
    }

    /** Sets a creature free that was saved while it could not move, for example because the server crashed. */
    public void afterLoading(Entity entity) {
        if (entity instanceof Mob mob && !held.containsKey(mob.getUniqueId())
                && mob.getPersistentDataContainer().has(MARK)) {
            wake(mob);
        }
    }

    public void forget(Entity entity) {
        Hold hold = held.get(entity.getUniqueId());
        if (hold != null) {
            release(hold);
        }
    }

    /** Lets somebody break out. Returns whether they were held. */
    boolean breakFree(Player player) {
        boolean wasHeld = isHeld(player);
        forget(player);
        return wasHeld;
    }

    public boolean isHeld(Entity entity) {
        return held.containsKey(entity.getUniqueId());
    }

    /** Whether somebody can neither move nor hit. */
    public boolean isFrozen(Entity entity) {
        Hold hold = held.get(entity.getUniqueId());
        return hold != null && hold.look.stopsBlows();
    }
}
