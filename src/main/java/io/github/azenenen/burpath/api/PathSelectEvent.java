package io.github.azenenen.burpath.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Called when a player has confirmed a Path, before it is saved. Not called for changes by administrators. */
public final class PathSelectEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String path;
    private boolean cancelled;

    public PathSelectEvent(Player player, String path) {
        super(player);
        this.path = path;
    }

    /** The ID of the Path, for example {@code sun}. */
    public String getPath() {
        return path;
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
