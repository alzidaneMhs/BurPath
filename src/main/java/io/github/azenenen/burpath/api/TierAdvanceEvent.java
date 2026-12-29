package io.github.azenenen.burpath.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Called when a player has confirmed an advancement, before it is saved. Not called for changes by administrators. */
public final class TierAdvanceEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String path;
    private final int tier;
    private boolean cancelled;

    public TierAdvanceEvent(Player player, String path, int tier) {
        super(player);
        this.path = path;
        this.tier = tier;
    }

    /** The ID of the Path, for example {@code sun}. */
    public String getPath() {
        return path;
    }

    /** The Tier the player is about to reach. */
    public int getTier() {
        return tier;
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
