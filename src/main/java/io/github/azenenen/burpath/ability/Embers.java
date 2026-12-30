package io.github.azenenen.burpath.ability;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Server;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** Fire that does not go out by itself. Whatever puts out fire in Minecraft, such as water, ends it. */
public final class Embers {

    private static final int INTERVAL = 10;
    /** Longer than the interval. If less is left at the next look, something has put the fire out. */
    static final int BURNING = 60;

    private final Server server;
    /** Whether each of them is a player, who may come back later. */
    private final Map<UUID, Boolean> burning = new HashMap<>();

    Embers(Server server) {
        this.server = server;
    }

    /** Returns {@code false} if the fire is already there. */
    boolean light(LivingEntity target) {
        target.setFireTicks(Math.max(target.getFireTicks(), BURNING));
        return burning.put(target.getUniqueId(), target instanceof Player) == null;
    }

    void tick() {
        if (burning.isEmpty() || server.getCurrentTick() % INTERVAL != 0) {
            return;
        }
        burning.entrySet().removeIf(entry -> {
            Entity entity = entry.getValue() ? server.getPlayer(entry.getKey()) : server.getEntity(entry.getKey());
            if (entity == null) {
                // Leaving does not help against it.
                return !entry.getValue();
            }
            if (entity.isDead() || entity.getFireTicks() <= 0) {
                return true;
            }
            entity.setFireTicks(Math.max(entity.getFireTicks(), BURNING));
            return false;
        });
    }

    public boolean isBurning(Entity entity) {
        return burning.containsKey(entity.getUniqueId());
    }

    /** Whoever dies has paid for it. */
    public void forget(Entity entity) {
        burning.remove(entity.getUniqueId());
    }
}
