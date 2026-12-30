package io.github.azenenen.burpath.ability;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

/**
 * Who fights right now. What a Path does to others on its own waits for a fight, so that nobody gets into one by
 * accident. Only blows and abilities that a player starts count. Otherwise the powers of two players could keep each
 * other awake forever.
 */
public final class Fights {

    private static final int NEVER = -1;

    private static final class Fight {
        private final Player player;
        private int last;
        private int lastDuel = NEVER;

        private Fight(Player player) {
            this.player = player;
        }
    }

    private final Powers powers;
    private final Map<UUID, Fight> fights = new HashMap<>();
    /** Two players who fight with each other, and when they last did. */
    private final Map<Set<UUID>, Integer> foes = new HashMap<>();
    private BiConsumer<Player, Boolean> onChange = (player, fighting) -> { };

    Fights(Powers powers) {
        this.powers = powers;
    }

    /** @param listener is told when a player begins to fight, and {@code false} when it is over */
    void onChange(BiConsumer<Player, Boolean> listener) {
        onChange = listener;
    }

    /** Somebody has hit somebody else, or has reached them with an ability that they started themself. */
    public void note(LivingEntity one, LivingEntity other) {
        if (one.equals(other) || !isFighter(one) || !isFighter(other)) {
            return;
        }
        boolean duel = one instanceof Player && other instanceof Player;
        if (duel && !one.isDead() && !other.isDead()) {
            foes.put(Set.of(one.getUniqueId(), other.getUniqueId()), powers.now());
        }
        enter(one, duel);
        enter(other, duel);
    }

    /** An armor stand is alive for Minecraft as well. */
    private static boolean isFighter(LivingEntity entity) {
        return entity instanceof Player || entity instanceof Mob;
    }

    private void enter(LivingEntity entity, boolean duel) {
        // Whoever an ability has just killed does not fight anymore.
        if (!(entity instanceof Player player) || player.isDead()) {
            return;
        }
        boolean before = isFighting(player);
        Fight fight = fights.computeIfAbsent(player.getUniqueId(), id -> new Fight(player));
        fight.last = powers.now();
        if (duel) {
            fight.lastDuel = powers.now();
        }
        if (!before) {
            onChange.accept(player, true);
        }
    }

    /** Whether the player has hit somebody or was hit a moment ago. */
    public boolean isFighting(Player player) {
        Fight fight = fights.get(player.getUniqueId());
        return fight != null && isRecent(fight.last);
    }

    /** The same, but only with another player. */
    boolean isDueling(Player player) {
        Fight fight = fights.get(player.getUniqueId());
        return fight != null && isRecent(fight.lastDuel);
    }

    boolean areFoes(Player player, Player other) {
        return isRecent(foes.getOrDefault(Set.of(player.getUniqueId(), other.getUniqueId()), NEVER));
    }

    /** How long ago the last blow of the player was, in ticks. */
    long since(Player player) {
        Fight fight = fights.get(player.getUniqueId());
        return fight == null ? Long.MAX_VALUE : powers.now() - fight.last;
    }

    private boolean isRecent(int tick) {
        return tick != NEVER && powers.now() - tick < powers.settings().combatTicks();
    }

    /** Ends what is over. Once per second is enough, because everybody who asks looks at the time. */
    void expire() {
        foes.values().removeIf(last -> !isRecent(last));
        for (Iterator<Fight> all = fights.values().iterator(); all.hasNext(); ) {
            Fight fight = all.next();
            if (!isRecent(fight.last)) {
                all.remove();
                onChange.accept(fight.player, false);
            }
        }
    }

    /** For somebody who has died or left. Nobody continues a fight in their next life. */
    public void forget(Entity entity) {
        if (!(entity instanceof Player)) {
            return;
        }
        fights.remove(entity.getUniqueId());
        foes.keySet().removeIf(pair -> pair.contains(entity.getUniqueId()));
    }
}
