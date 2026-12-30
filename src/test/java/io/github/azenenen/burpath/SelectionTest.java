package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.api.PathSelectEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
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

    /** What a player does with Esc or E. Other plugins and buttons close menus for another reason. */
    private String close() {
        chat(player);
        player.closeInventory(InventoryCloseEvent.Reason.PLAYER);
        return chat(player);
    }

    @Test
    void newPlayersAreToldHowToChoose() {
        ticks(45);
        String shown = chat(player);
        assertTrue(shown.contains("1. Open the Paths with /burpath choose."), shown);
        assertTrue(shown.contains("[Choose a Path]") && shown.contains("[Read the guide]"), shown);
    }

    @Test
    void closingWithoutAChoiceTellsHowToComeBack() {
        ticks(45);
        assertTrue(close().contains("/burpath choose"));
        player.performCommand("burpath choose");
        click(player, "Path of the Sun");
        assertTrue(close().contains("/burpath choose"));
        player.performCommand("burpath choose");
        click(player, "Path of the Sun");
        click(player, "Choose this Path");
        assertTrue(close().contains("/burpath choose"));
    }

    @Test
    void onlyThoseWhoCouldChooseAreReminded() {
        PlayerMock other = join("Other");
        give(other, "sun", 0);
        player.setOp(true);
        ticks(45);
        // From one menu to the next.
        chat(player);
        click(player, "Path of the Sun");
        click(player, "Back");
        assertEquals("", chat(player));
        // An administrator without a Path, in menus that have nothing to do with it.
        for (String command : new String[]{"burpath admin", "burpath profile Other"}) {
            run(player, command);
            assertEquals("", close(), command);
        }
        // Chosen in the meantime.
        player.performCommand("burpath choose");
        give(player, "tide", 0);
        assertEquals("", close());
    }

    @Test
    void thoseWhoHaveChosenAreToldWhatComesNext() {
        ticks(45);
        click(player, "Path of the Sun");
        click(player, "Choose this Path");
        chat(player);
        click(player, "Confirm");
        String shown = chat(player);
        assertTrue(shown.contains("Reach Path level 100 to advance to Tier 1."), shown);
        assertTrue(shown.contains("[My abilities]"), shown);
        assertFalse(shown.contains("/burpath choose"), shown);
    }

    @Test
    void theGuideKnowsTheRequirements() throws Exception {
        configure("tiers.yml", "level: 200", "level: 180");
        run(player, "burpath guide");
        String text = guide();
        assertTrue(text.contains("Tier 1: level 100\nTier 2: level 180\nTier 3: level 300"), text);
        assertTrue(text.contains("Every point counts"), text);
        useMinecraftLevels();
        run(player, "burpath guide");
        assertTrue(guide().contains("You keep your levels."));
        assertFalse(text.contains("<"), text);
        configure("tiers.yml", "consume-levels: false", "consume-levels: true");
        run(player, "burpath guide");
        assertTrue(guide().contains("These levels are used up."));
    }

    @Test
    void theSelectionLeadsToTheGuide() {
        ticks(45);
        chat(player);
        click(player, "Choose your Path");
        assertTrue(guide().contains("You can only choose once"));
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
        assertEquals("", chat(player));
    }

    private String guide() {
        return String.join("\n\n", ((TestPlayer) player).book.pages().stream().map(PluginTestBase::plain).toList());
    }

    /** Every command behind a button exists and can be used by everybody. */
    @Test
    void theButtonsWork() {
        ticks(45);
        List<Component> texts = new ArrayList<>();
        for (Component line = player.nextComponentMessage(); line != null; line = player.nextComponentMessage()) {
            texts.add(line);
        }
        run(player, "burpath guide");
        texts.addAll(((TestPlayer) player).book.pages());
        Set<String> commands = new HashSet<>();
        for (Component text : texts) {
            for (Component part : text.iterable(ComponentIteratorType.DEPTH_FIRST)) {
                if (part.clickEvent() != null) {
                    commands.add(((ClickEvent.Payload.Text) part.clickEvent().payload()).value());
                }
            }
        }
        assertEquals(Set.of("/burpath", "/burpath choose", "/burpath guide", "/burpath abilities",
                "/burpath progress", "/burpath top"), commands);
        for (String command : commands) {
            String answer = run(player, command.substring(1));
            assertFalse(answer.contains("Unknown") || answer.contains("permission"), command + ": " + answer);
        }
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
