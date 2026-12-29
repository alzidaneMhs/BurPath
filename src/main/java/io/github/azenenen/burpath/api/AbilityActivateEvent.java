package io.github.azenenen.burpath.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Called right before a triggered or periodic ability runs. Cancelling it does not start the cooldown. Passive
 * and conditional abilities do not call it.
 */
public final class AbilityActivateEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String ability;
    private boolean cancelled;

    public AbilityActivateEvent(Player player, String ability) {
        super(player);
        this.ability = ability;
    }

    /** The ID from abilities.yml, for example {@code end-rift-step}. */
    public String getAbility() {
        return ability;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
