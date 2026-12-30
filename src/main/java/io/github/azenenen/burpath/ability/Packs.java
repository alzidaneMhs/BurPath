package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.ability.Powers.Rivals;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;

/**
 * Wolves that fight for a player for a while. Minecraft moves them like tamed ones: they go for whoever hits the
 * player or is hit by them. They are never saved with the world.
 */
public final class Packs {

    private static final int INTERVAL = 10;
    private static final double DISTANCE = 1.8;

    private record Helper(Wolf wolf, Player leader, double toPlayer, int until) {
    }

    private final Powers powers;
    private final List<Helper> helpers = new ArrayList<>();

    Packs(Powers powers) {
        this.powers = powers;
    }

    /** Returns whether any of them came, which a region or another plugin can prevent. */
    boolean call(Actions.Pack pack, Player leader, Entity enemy) {
        dismiss(leader);
        for (int i = 0; i < pack.count(); i++) {
            Wolf wolf = leader.getWorld().spawn(place(leader, i, pack.count()), Wolf.class, made -> {
                made.setPersistent(false);
                made.setAdult();
                made.setAgeLock(true);
                made.setTamed(true);
                made.setOwner(leader);
                made.setCollarColor(DyeColor.LIME);
                set(made, Attribute.MAX_HEALTH, pack.health());
                set(made, Attribute.ATTACK_DAMAGE, pack.damage());
                made.setHealth(pack.health());
            });
            if (wolf.isValid()) {
                helpers.add(new Helper(wolf, leader, pack.toPlayer(), powers.now() + pack.ticks()));
                if (enemy instanceof LivingEntity target && !target.isDead() && mayAttack(wolf, target)) {
                    wolf.setTarget(target);
                }
            }
        }
        return helpers.stream().anyMatch(helper -> helper.leader().equals(leader));
    }

    private static void set(Wolf wolf, Attribute attribute, double value) {
        AttributeInstance instance = wolf.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Next to the player if there is room, and otherwise where the player stands. */
    private Location place(Player leader, int index, int count) {
        Location here = leader.getLocation();
        double angle = Math.toRadians(here.getYaw()) + 2 * Math.PI * (index + 0.5) / count;
        Location beside = here.clone().add(Math.cos(angle) * DISTANCE, 0, Math.sin(angle) * DISTANCE);
        return powers.platform().isSafe(beside)
                && powers.platform().isClear(leader.getEyeLocation(), beside.clone().add(0, 0.6, 0)) ? beside : here;
    }

    void tick() {
        if (helpers.isEmpty() || powers.now() % INTERVAL != 0) {
            return;
        }
        for (Helper helper : List.copyOf(helpers)) {
            Player leader = helper.leader();
            if (powers.now() >= helper.until() || !helper.wolf().isValid() || !leader.isOnline() || leader.isDead()
                    || !leader.getWorld().equals(helper.wolf().getWorld())) {
                dismiss(helper);
            }
        }
    }

    private void dismiss(Helper helper) {
        helpers.remove(helper);
        if (helper.wolf().isValid()) {
            powers.stage().vanish(helper.wolf(), helper.leader());
            powers.holds().forget(helper.wolf());
            helper.wolf().remove();
        }
    }

    void dismiss(Player leader) {
        List.copyOf(helpers).stream().filter(helper -> helper.leader().equals(leader)).forEach(this::dismiss);
    }

    void dismissAll() {
        List.copyOf(helpers).forEach(this::dismiss);
    }

    /** Whether one of them may go for somebody. Everybody else may do what they want. */
    public boolean mayAttack(Entity wolf, Entity target) {
        Helper helper = find(wolf);
        return helper == null || target instanceof LivingEntity victim
                && powers.isEnemy(helper.leader(), victim, Creatures.ALL, Rivals.ALL);
    }

    /** What a bite of one of them does to a player. */
    public double bite(Entity wolf) {
        return find(wolf).toPlayer();
    }

    private Helper find(Entity wolf) {
        for (Helper helper : helpers) {
            if (helper.wolf().equals(wolf)) {
                return helper;
            }
        }
        return null;
    }

    /** Whether it is one of them, and not an animal that belongs to somebody. */
    public boolean isHelper(Entity entity) {
        return find(entity) != null;
    }

    boolean isLedBy(Player leader, Entity entity) {
        Helper helper = find(entity);
        return helper != null && helper.leader().equals(leader);
    }
}
