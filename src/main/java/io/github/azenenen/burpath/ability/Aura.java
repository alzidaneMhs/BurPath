package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.ability.Powers.Rivals;
import io.github.azenenen.burpath.visual.Appearance;
import io.github.azenenen.burpath.visual.Brush;
import io.github.azenenen.burpath.visual.Spot;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

/**
 * Does something to creatures and players around. Who is spared, such as pets and the own team, is up to
 * {@link Powers#isEnemy}.
 *
 * @param inPeace whether it does not wait for a fight, if it belongs to an ability that works on its own
 * @param atStart whether its middle is where the player was at first, and not where they are now
 * @param wave    drawn as a growing ring, or {@code null}
 * @param bolt    drawn for everybody it reaches, or {@code null}
 */
public record Aura(double radius, Who who, Creatures creatures, Rivals rivals, boolean undeadOnly, boolean inPeace,
                   boolean atStart, Harm harm, Brush wave, Bolt bolt) implements Action {

    /** Showing it more often at the same time would only cost time. */
    private static final int MOST_SHOWN = 10;
    /** Thunder can be heard very far away, and many at once are only loud. */
    private static final int MOST_THUNDER = 2;

    public enum Who {
        /** Everybody around. */
        AROUND,
        /** Whoever has hit the player, wherever they are. */
        ATTACKER,
        /** Whoever was hit by the player. */
        VICTIM,
        BOTH,
        /** Everybody that the ability has already reached. */
        REACHED
    }

    public enum Bolt {
        /** The attack of the Warden. */
        SONIC_BOOM,
        LIGHTNING
    }

    /**
     * What it does to them.
     *
     * @param damage     to creatures
     * @param toPlayers  damage to players
     * @param toBosses   damage to bosses
     * @param ignite     how long they burn, in ticks
     * @param untilWater whether they burn until something puts the fire out
     * @param hold       how long they cannot move, in ticks
     * @param drowning   damage per second while they cannot move
     */
    public record Harm(double damage, double toPlayers, double toBosses, DamageType type, List<PotionEffect> potions,
                       int ignite, boolean untilWater, int freeze, double knockback, int hold, Look look,
                       double drowning) {

        private double damageTo(LivingEntity target) {
            return target instanceof Player ? toPlayers : Powers.isBoss(target) ? toBosses : damage;
        }

        /** Calm creatures only mind this. Potion effects do not make them angry. */
        private boolean isOnlyPotions() {
            return damage == 0 && ignite == 0 && !untilWater && freeze == 0 && knockback == 0 && hold == 0;
        }

    }

    @Override
    public boolean run(Context context) {
        if (!isStarted(context) && !inPeace && context.settings().onlyInFights()
                && !context.powers().fights().isFighting(context.player())) {
            return false;
        }
        Location center = atStart ? context.start() : context.place().get();
        if (atStart && context.player().getWorld().equals(center.getWorld())
                && context.player().getLocation().distanceSquared(center) < 1) {
            // The step before this one did not work.
            return false;
        }
        List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity target : targets(context, center)) {
            Location place = target.getLocation();
            if (affect(context, center, target, hit.size())) {
                if (hit.size() < MOST_SHOWN && !context.reached().contains(target)) {
                    show(context, target, place);
                }
                hit.add(target);
            }
        }
        context.reached().addAll(hit);
        if (wave != null && (atStart || !hit.isEmpty())) {
            context.powers().stage().wave(center, radius, wave, context.player());
        }
        return !hit.isEmpty();
    }

    /** Whether the player wanted it to happen, and does not only have to live with it. */
    private static boolean isStarted(Context context) {
        return context.ability().type() == AbilityType.ACTIVE;
    }

    /** Whoever fights with a creature does not want to hurt the players next to them. */
    private Rivals rivals(Context context) {
        if (!context.ability().pvp()) {
            return Rivals.NONE;
        }
        return rivals == Rivals.ALL && !isStarted(context) && context.settings().spareBystanders()
                && !context.powers().fights().isDueling(context.player()) ? Rivals.FOES : rivals;
    }

    @Override
    public boolean needsFight() {
        return !inPeace;
    }

    @Override
    public double reach() {
        return !atStart && (who == Who.AROUND || who == Who.BOTH) ? radius : 0;
    }

    /** Whoever did not survive it is still shown where they were. */
    private static void show(Context context, LivingEntity target, Location place) {
        Appearance look = context.powers().stage().look(context.ability().id());
        if (!look.hit().isEmpty()) {
            context.powers().stage().play(look.hit(), target.isDead() ? Spot.at(place, context.player())
                    : Spot.at(target, context.player()));
        }
    }

    private List<LivingEntity> targets(Context context, Location center) {
        Powers powers = context.powers();
        Player player = context.player();
        Rivals reached = rivals(context);
        List<LivingEntity> targets = new ArrayList<>();
        if (who == Who.REACHED) {
            context.reached().stream().filter(target -> !target.isDead() && target.isValid()).forEach(targets::add);
        } else if (who == Who.AROUND || who == Who.BOTH) {
            targets.addAll(Powers.around(player, center, radius,
                    target -> powers.isEnemy(player, target, creatures, reached)));
        }
        if (who != Who.AROUND && who != Who.REACHED && context.cause() instanceof LivingEntity attacker
                && !attacker.isDead() && !targets.contains(attacker) && attacker.getWorld().equals(center.getWorld())
                && (attacker instanceof Player ? powers.isEnemy(player, attacker, creatures, reached)
                : powers.allowed(creatures) != Creatures.NONE)) {
            targets.addFirst(attacker);
        }
        targets.removeIf(target -> undeadOnly && !Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.getType())
                || !harm.isOnlyPotions() && target != context.cause() && powers.isCalm(target, creatures));
        return targets;
    }

    private boolean affect(Context context, Location center, LivingEntity target, int before) {
        Powers powers = context.powers();
        Player player = context.player();
        if (before < MOST_SHOWN && bolt == Bolt.SONIC_BOOM) {
            powers.stage().sonicBoom(player.getEyeLocation(), target.getEyeLocation(), player);
        } else if (before < MOST_THUNDER && bolt == Bolt.LIGHTNING && context.settings().particles()) {
            context.platform().lightning(target.getLocation());
        } else if (before < MOST_SHOWN && bolt == Bolt.LIGHTNING) {
            powers.stage().bolt(target, player);
        }
        double damage = harm.damageTo(target);
        // Where a plugin protects players or animals from a blow, nothing else may happen to them either.
        if (damage > 0 && !powers.strike(player, target, damage, harm.type()) && !(target instanceof Enemy)) {
            return false;
        }
        // Only what a player does themself starts a fight. Otherwise two of them could never stop.
        if (isStarted(context)) {
            powers.fights().note(player, target);
        }
        if (target.isDead()) {
            return true;
        }
        harm.potions().forEach(effect -> powers.afflict(target, effect));
        if (harm.ignite() > 0) {
            powers.ignite(player, target, harm.ignite());
        }
        if (harm.freeze() > 0) {
            target.setFreezeTicks(Math.max(target.getFreezeTicks(),
                    (int) (harm.freeze() * powers.holdLeft(target, Look.ICE))));
        }
        Vector way = target.getLocation().toVector().subtract(center.toVector()).setY(0);
        if (harm.knockback() > 0 && way.lengthSquared() > 0.01) {
            context.platform().push(target, way.normalize(), harm.knockback());
        }
        if (harm.hold() > 0) {
            powers.holds().hold(target, player, harm.hold(), harm.look(), harm.drowning());
        }
        // Somebody who is burning already is no reason to start the cooldown again.
        return !harm.untilWater() || powers.ignite(player, target, Embers.BURNING) && powers.embers().light(target);
    }
}
