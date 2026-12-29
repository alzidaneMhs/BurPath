package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.api.PathSelectEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class SelectionTest extends PluginTestBase {

    @Test
    void newPlayersGetTheSelection() {
        assertFalse(data(player).hasPath());
        ticks(45);
        assertEquals("Choose your Path", title(player));
        assertTrue(chat(player).contains("the choice is permanent."));
        long paths = java.util.Arrays.stream(menu(player).getContents())
                .filter(item -> item != null && plain(item.displayName()).contains("Path of the")).count();
        assertEquals(10, paths);
    }

    @Test
    void choosingNeedsAConfirmation() {
        ticks(45);
        click(player, "Path of the Sun");
        assertEquals("Path of the Sun", title(player));
        click(player, "Choose this Path");
        assertEquals("Are you sure?", title(player));
        assertFalse(data(player).hasPath());
        click(player, "Cancel");
        assertEquals("Path of the Sun", title(player));
        assertFalse(data(player).hasPath());

        click(player, "Choose this Path");
        chat(player);
        click(player, "Confirm");
        assertEquals("sun", data(player).path());
        assertEquals(0, data(player).tier());
        assertTrue(chat(player).contains("Your first ability is Ember Skin."));
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
    }

    @Test
    void closingLeavesTheChoiceOpen() {
        ticks(45);
        player.closeInventory();
        assertFalse(data(player).hasPath());
        player.performCommand("burpath choose");
        assertEquals("Choose your Path", title(player));
    }

    @Test
    void returningPlayersAreNotAskedAgain() {
        give(player, "tide", 1);
        leave(player);
        rejoin(player);
        ticks(100);
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        assertEquals("tide", data(player).path());
        assertTrue(run(player, "burpath choose").contains("already chosen"));
    }

    @Test
    void anOldMenuCannotChooseTwice() {
        ticks(45);
        click(player, "Path of the Sun");
        click(player, "Choose this Path");
        // An administrator is faster.
        console("burpath admin setpath Tester frost");
        settle();
        click(player, "Confirm");
        assertEquals("frost", data(player).path());
        assertTrue(chat(player).contains("already chosen"));
    }

    @Test
    void otherPluginsCanPreventAChoice() {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onSelect(PathSelectEvent event) {
                event.setCancelled(event.getPath().equals("void"));
            }
        }, MockBukkit.createMockPlugin("Other"));
        ticks(45);
        click(player, "Path of the Void");
        click(player, "Choose this Path");
        click(player, "Confirm");
        assertFalse(data(player).hasPath());
    }

    @Test
    void aFailedStorageChangesNothing() {
        ticks(45);
        click(player, "Path of the Sun");
        click(player, "Choose this Path");
        plugin.storageFails = true;
        click(player, "Confirm");
        plugin.storageFails = false;
        assertFalse(data(player).hasPath());
        assertTrue(chat(player).contains("could not be saved"));
        assertEquals(1, errors.size());
        errors.clear();
    }

    @Test
    void playersWhoCannotBeLoadedAreNotTreatedAsNew() {
        give(player, "end", 2);
        leave(player);
        plugin.storageFails = true;
        player.reconnect();
        ticks(20);
        settle();
        assertTrue(plugin.data().get(player.getUniqueId()).isEmpty());
        assertTrue(run(player, "burpath").contains("not loaded yet"));
        assertTrue(run(player, "burpath choose").contains("not loaded yet"));
        assertFalse(errors.isEmpty());
        errors.clear();

        plugin.storageFails = false;
        ticks(600);
        settle();
        assertEquals("end", data(player).path());
        assertEquals(23, maxHealth(player));
    }

    @Test
    void theSelectionCanBeTurnedOff() throws Exception {
        configure("config.yml", "open-on-join: true", "open-on-join: false");
        PlayerMock other = join("Other");
        ticks(45);
        assertEquals(InventoryType.CRAFTING, other.getOpenInventory().getType());
        assertTrue(chat(other).contains("/burpath choose"));
    }
}
