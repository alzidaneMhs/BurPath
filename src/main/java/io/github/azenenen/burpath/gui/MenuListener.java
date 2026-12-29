package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.util.Platform;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;

/** Blocks every item movement while a menu is open and passes clicks and closing on to it. */
public final class MenuListener implements Listener {

    private final Plugin plugin;
    private final Platform platform;

    public MenuListener(Plugin plugin, Platform platform) {
        this.plugin = plugin;
        this.platform = platform;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        Menu menu = menuOf(event.getView());
        if (menu == null) {
            return;
        }
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (event.getClickedInventory() != event.getView().getTopInventory()
                || click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        // Inventories must not be opened or closed inside this event.
        int slot = event.getSlot();
        Player player = (Player) event.getWhoClicked();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && menuOf(player.getOpenInventory()) == menu) {
                menu.click(slot);
            }
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (menuOf(event.getView()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        Menu menu = event.getReason() == InventoryCloseEvent.Reason.PLAYER ? menuOf(event.getView()) : null;
        if (menu != null) {
            menu.closed();
        }
    }

    /** Menus stop working when the plugin does, and show old data after a reload, so none may stay open. */
    public void closeAll() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (menuOf(player.getOpenInventory()) != null) {
                player.closeInventory();
            }
        }
    }

    /** Returns {@code null} if the player looks at something else. */
    private Menu menuOf(InventoryView view) {
        return platform.holder(view.getTopInventory()) instanceof Menu menu ? menu : null;
    }
}
