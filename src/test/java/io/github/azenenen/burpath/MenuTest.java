package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.path.PathDefinition;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;
import org.bukkit.Material;
import org.bukkit.entity.Zombie;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class MenuTest extends PluginTestBase {

    private boolean isBlocked(ClickType click, int rawSlot) {
        InventoryClickEvent event = new InventoryClickEvent(player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, rawSlot, click, InventoryAction.UNKNOWN, 3);
        event.callEvent();
        ticks(1);
        return event.isCancelled();
    }

    private boolean isDragBlocked() {
        ItemStack item = new ItemStack(Material.DIAMOND);
        InventoryDragEvent event = new InventoryDragEvent(player.getOpenInventory(), null, item, false,
                Map.of(0, item));
        event.callEvent();
        return event.isCancelled();
    }

    private void assertClosed() {
        assertEquals(InventoryType.CRAFTING, player.getOpenInventory().getType());
    }

    @Test
    void nothingCanBeTakenOrPutIn() {
        player.performCommand("burpath choose");
        for (ClickType click : ClickType.values()) {
            assertTrue(isBlocked(click, 0), click + " in the menu");
            assertTrue(isBlocked(click, menu(player).getSize() + 5), click + " in the inventory of the player");
        }
        assertTrue(isDragBlocked());
        assertEquals("Choose your Path", title(player));
        assertFalse(data(player).hasPath());
    }

    @Test
    void otherChestsWorkAsAlways() {
        Inventory chest = server.createInventory(null, 27);
        player.openInventory(chest);
        assertFalse(isBlocked(ClickType.LEFT, 0));
        assertFalse(isDragBlocked());
    }

    @Test
    void anOpenMenuDoesNotReplaceTheLevel() {
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        pathLevel(player, 20);
        chat(player);
        click(player, "Confirm");
        assertEquals(0, data(player).tier());
        assertTrue(chat(player).contains("You need Path level 100"));
    }

    @Test
    void anOpenMenuDoesNotReplaceThePermission() {
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        player.addAttachment(plugin, "burpath.use", false);
        click(player, "Confirm");
        assertEquals(0, data(player).tier());
        assertClosed();
    }

    @Test
    void theWayFromTheProfileToTheNextTier() {
        give(player, "sun", 0);
        pathLevel(player, 40);
        player.performCommand("burpath");
        assertEquals("Profile of Tester", title(player));
        assertTrue(texts(player).contains("Your Path level: 40"), texts(player));
        // 2,920 of 30,970 points
        assertTrue(texts(player).contains("9%"), texts(player));
        assertTrue(texts(player).contains("60 more levels"), texts(player));
        assertTrue(texts(player).contains("Defeat 50 zombies or skeletons\n|||||||||||||||||||| 0 / 50"), texts(player));
        clickToAdvance();
        assertEquals("Advance to Tier 1", title(player));
        assertThrows(AssertionError.class, () -> click(player, "Confirm"));
        player.closeInventory();

        pathLevel(player, 100);
        player.performCommand("burpath");
        assertTrue(texts(player).contains("Finish the quest."), texts(player));
        clickToAdvance();
        assertThrows(AssertionError.class, () -> click(player, "Confirm"));
        prepare(player);
        player.performCommand("burpath");
        click(player, "Advance to Tier 1");
        String shown = texts(player);
        assertTrue(shown.contains("+1 maximum health"), shown);
        assertTrue(shown.contains("+5% mining speed"), shown);
        assertTrue(shown.contains("Ability: Ash Ward"), shown);
        assertTrue(shown.contains("50 / 50\nFinished"), shown);
        click(player, "Confirm");
        assertEquals(1, data(player).tier());
        assertTrue(chat(player).contains("You reached Tier 1 and are now Initiate of the Sun"));
    }

    private void clickToAdvance() {
        simulate(player).simulateInventoryClick(40);
        ticks(1);
    }

    @Test
    void withoutConfirmationOneClickIsEnough() throws Exception {
        configure("tiers.yml", "require-confirmation: true", "require-confirmation: false");
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath");
        click(player, "Advance to Tier 1");
        assertEquals(1, data(player).tier());
    }

    @Test
    void theDetailsShowTiersAndCooldowns() {
        give(player, "frost", 3);
        player.performCommand("burpath abilities");
        String shown = texts(player);
        assertTrue(shown.contains("Current Tier"), shown);
        assertTrue(shown.contains("Cold Blood (replaced)"), shown);
        assertTrue(shown.contains("Rime Guard"), shown);
        assertTrue(shown.contains("Needs Path level 500\nQuest: Travel 15,000 blocks through snowy places"), shown);
        assertTrue(shown.contains("Rime Guard · 20s cooldown\nWhen you are hit"), shown);
        assertTrue(shown.contains("Frost Nova · 35s cooldown"), shown);

        spawn(Zombie.class, 2);
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.performCommand("burpath abilities");
        assertTrue(texts(player).contains("Frost Nova · ready in 35s"), texts(player));
    }

    @Test
    void abilitiesThatDoNothingAreOnlyNamed() {
        console("burpath admin disable frost-cold-blood");
        give(player, "frost", 3);
        player.performCommand("burpath abilities");
        assertTrue(texts(player).contains("Cold Blood (turned off)"), texts(player));
        assertFalse(texts(player).contains("Freezing hurts 50% less"), texts(player));
    }

    /** Minecraft cuts off what does not fit. Small windows have room for about 23 lines and 320 pixels. */
    @Test
    void everythingFitsOnASmallScreen() {
        List<String> tooLarge = new ArrayList<>();
        player.performCommand("burpath choose");
        measure("choose", tooLarge);
        for (PathDefinition path : configuration().paths().values()) {
            player.performCommand("burpath choose");
            click(player, path.name());
            measure(path.id() + " to choose", tooLarge);
            for (int tier = 0; tier <= 5; tier++) {
                give(player, path.id(), tier);
                for (String command : List.of("burpath", "burpath abilities")) {
                    player.performCommand(command);
                    measure(path.id() + " " + tier + " " + command, tooLarge);
                }
            }
            console("burpath admin reset Tester");
            console("burpath admin reset Tester confirm");
            settle();
        }
        assertEquals(List.of(), tooLarge);
    }

    private void measure(String menu, List<String> tooLarge) {
        for (ItemStack item : menu(player).getContents()) {
            if (item == null || item.lore() == null) {
                continue;
            }
            List<String> lines = new ArrayList<>();
            lines.add(plain(Objects.requireNonNull(item.getItemMeta().displayName())));
            item.lore().forEach(line -> lines.add(plain(line)));
            if (lines.size() > 20) {
                tooLarge.add(menu + ": " + lines.size() + " lines for " + lines.getFirst());
            }
            lines.stream().filter(line -> line.length() > 55)
                    .forEach(line -> tooLarge.add(menu + ": " + line.length() + " letters in " + line));
        }
    }

    private List<Material> items(int... slots) {
        return IntStream.of(slots).mapToObj(slot -> menu(player).getItem(slot).getType()).toList();
    }

    private List<Integer> glowing() {
        return IntStream.range(0, menu(player).getSize()).filter(slot -> {
            var meta = menu(player).getItem(slot).getItemMeta();
            return meta.hasEnchantmentGlintOverride() && meta.getEnchantmentGlintOverride();
        }).boxed().toList();
    }

    @Test
    void whileChoosingEveryTierHasItsOwnItemAndTheLastGlows() {
        for (var path : configuration().paths().values()) {
            player.performCommand("burpath choose");
            click(player, path.name());
            assertEquals(path.tierIcons(), items(19, 20, 21, 23, 24, 25), path.id());
            assertEquals(List.of(25), glowing(), path.id());
            assertEquals(Material.BLACK_STAINED_GLASS_PANE, menu(player).getItem(28).getType());
            player.closeInventory();
        }
    }

    @Test
    void marksShowWhichTiersAreReached() {
        PlayerMock other = join("Other");
        give(player, "sun", 2);
        give(other, "sun", 2);
        player.setOp(true);
        List<Material> marks = List.of(Material.LIME_DYE, Material.LIME_DYE, Material.NETHER_STAR,
                Material.GRAY_DYE, Material.GRAY_DYE, Material.GRAY_DYE);
        player.performCommand("burpath abilities");
        assertEquals(marks, items(28, 29, 30, 32, 33, 34));
        assertEquals(List.of(21), glowing());
        player.performCommand("burpath admin");
        click(player, "Other");
        assertEquals(configuration().paths().get("sun").tierIcons(), items(19, 20, 21, 23, 24, 25));
        assertEquals(marks, items(28, 29, 30, 32, 33, 34));
        assertEquals(List.of(21), glowing());
        click(player, "Set to Tier 5");
        assertEquals(List.of(25), glowing());
        assertEquals(List.of(Material.LIME_DYE, Material.NETHER_STAR), items(33, 34));
    }

    /** A Path that was removed from the configuration can still be managed. */
    @Test
    void administratorsCanManageAPathThatIsGone() throws Exception {
        PlayerMock other = join("Other");
        give(other, "sun", 2);
        // The Sun is the first one in every file.
        for (String name : List.of("paths.yml", "titles.yml", "abilities.yml")) {
            String text = Files.readString(file(name));
            Files.writeString(file(name), text.substring(text.indexOf("\ntide")));
        }
        assertEquals(List.of(), plugin.configuration().reload());
        player.setOp(true);
        player.performCommand("burpath admin");
        click(player, "Other");
        assertEquals(Material.PAPER, menu(player).getItem(19).getType());
        click(player, "Change the Path");
        click(player, "Path of the Tide");
        assertEquals("tide", data(other).path());
    }

    @Test
    void theMenuToAdvanceShowsTheNextTier() {
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        assertEquals(List.of(Material.GLOWSTONE_DUST), items(4));
    }

    @Test
    void profilesOfOthersHaveNoButtonToAdvance() {
        PlayerMock other = join("Other");
        give(other, "sun", 0);
        prepare(other);
        run(player, "burpath profile Other");
        assertFalse(texts(player).contains("Advance"));
        assertFalse(texts(player).contains("Path level"));
    }

    @Test
    void administratorsCanUseMenus() {
        PlayerMock other = join("Other");
        player.setOp(true);
        player.performCommand("burpath admin");
        click(player, "Other");
        assertEquals("Manage Other", title(player));
        click(player, "Change the Path");
        click(player, "Path of the Storm");
        assertEquals("storm", data(other).path());
        assertEquals("Manage Other", title(player));
        click(player, "Set to Tier 5");
        assertEquals(5, data(other).tier());
        click(player, "Reset");
        assertEquals("Are you sure?", title(player));
        assertTrue(data(other).hasPath());
        click(player, "Confirm");
        assertFalse(data(other).hasPath());
    }

    @Test
    void administratorsCanTurnAbilitiesOffInTheMenu() {
        player.setOp(true);
        player.performCommand("burpath admin");
        click(player, "Turn abilities on or off");
        click(player, "Ember Skin");
        assertTrue(configuration().disabled().contains("sun-ember-skin"));
        assertTrue(texts(player).contains("Off · click to turn on"));
        click(player, "Ember Skin");
        assertTrue(configuration().disabled().isEmpty());
        click(player, "Next page");
        assertThrows(AssertionError.class, () -> click(player, "Ember Skin"));
        click(player, "Previous page");
        click(player, "Ember Skin");
    }

    @Test
    void menusCloseWithThePlugin() {
        player.performCommand("burpath choose");
        server.getPluginManager().disablePlugin(plugin);
        assertClosed();
    }

    /** No text of any menu is missing something or shows a tag. */
    @Test
    void everyTextIsComplete() {
        player.setOp(true);
        player.performCommand("burpath choose");
        assertComplete();
        for (var path : configuration().paths().values()) {
            player.performCommand("burpath choose");
            click(player, path.name());
            assertComplete();
            player.closeInventory();
        }
        for (String path : configuration().paths().keySet()) {
            for (int tier = 0; tier <= 5; tier += 5) {
                give(player, path, tier);
                for (String command : new String[]{"", " abilities", " progress", " admin"}) {
                    player.performCommand("burpath" + command);
                    if (player.getOpenInventory().getType() == InventoryType.CHEST) {
                        assertComplete();
                    }
                    player.closeInventory();
                }
                String messages = chat(player);
                assertFalse(messages.contains("<") || messages.contains("%"), messages);
            }
        }
    }

    @Test
    void theMenusTellWhenAPathIsStrongest() throws Exception {
        // Files of earlier versions do not have it, and get it from the plugin.
        configure("paths.yml", "  strongest: Early game\n", "");
        configure("paths.yml", "  strongest: Late game\n", "  strongest: At noon\n");
        player.performCommand("burpath choose");
        assertTrue(texts(player).contains("Strongest: Early game"));
        assertTrue(texts(player).contains("Strongest: At noon"));
        assertTrue(texts(player).contains("Throw them into the air"));
    }

    private void assertComplete() {
        String shown = title(player) + "\n" + texts(player);
        assertFalse(shown.contains("<") || shown.contains("%amount") || shown.contains("menu."), shown);
    }

    /** All names and descriptions in the open menu. */
    private static String texts(PlayerMock of) {
        StringBuilder text = new StringBuilder();
        for (ItemStack item : menu(of).getContents()) {
            if (item == null || item.getType() == Material.BLACK_STAINED_GLASS_PANE) {
                continue;
            }
            text.append(plain(Objects.requireNonNull(item.getItemMeta().displayName()))).append('\n');
            if (item.lore() != null) {
                item.lore().forEach(line -> text.append(plain(line)).append('\n'));
            }
        }
        return text.toString();
    }

    @Test
    void namesAreNotCursive() {
        player.performCommand("burpath choose");
        ItemStack sun = java.util.Arrays.stream(menu(player).getContents())
                .filter(item -> item != null && item.getType() == Material.SUNFLOWER).findFirst().orElseThrow();
        assertEquals(net.kyori.adventure.text.format.TextDecoration.State.FALSE,
                sun.getItemMeta().displayName().decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC));
        assertNull(menu(player).getItem(0) == null ? null : menu(player).getItem(0).getItemMeta().lore());
    }
}
