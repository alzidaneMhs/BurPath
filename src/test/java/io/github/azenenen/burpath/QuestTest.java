package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.quest.Quest;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Blaze;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class QuestTest extends PluginTestBase {

    private int done() {
        return data(player).quest();
    }

    private void defeat(LivingEntity victim, PlayerMock killer) {
        victim.setKiller(killer);
        new EntityDeathEvent(victim, DamageSource.builder(DamageType.GENERIC).build(), new ArrayList<>()).callEvent();
    }

    private void breakBlock(Material type) {
        Block block = player.getLocation().add(1, 0, 0).getBlock();
        block.setType(type);
        new BlockBreakEvent(block, player).callEvent();
    }

    private void walk(double x) {
        player.setLocation(player.getLocation().add(x, 0, 0));
        ticks(20);
    }

    @Test
    void everyTierOfEveryPathHasAQuest() {
        for (String path : configuration().paths().keySet()) {
            for (int tier = 1; tier <= 5; tier++) {
                Quest quest = configuration().quest(path, tier).orElseThrow();
                assertTrue(quest.amount() > 0 && !quest.text().contains("%"), path + " " + tier + " " + quest);
                assertTrue(quest.text().length() < 50, quest.text());
            }
        }
    }

    @Test
    void onlyTheRightCreaturesCount() {
        PlayerMock other = join("Other");
        give(player, "sun", 0);
        actionBar(player);
        defeat(spawn(Zombie.class, 2), player);
        assertEquals("Defeat 50 zombies or skeletons: 1 / 50", actionBar(player));
        defeat(spawn(Blaze.class, 2), player);
        defeat(spawn(Cow.class, 2), player);
        defeat(spawn(Zombie.class, 2), other);
        defeat(spawn(Zombie.class, 2), null);
        assertEquals(1, done());
        leave(player);
        rejoin(player);
        assertEquals(1, done());
    }

    @Test
    void levelAndQuestAreBothNeeded() {
        give(player, "sun", 0);
        pathLevel(player, 110);
        console("burpath admin setquest Tester 49");
        settle();
        player.performCommand("burpath progress");
        assertThrows(AssertionError.class, () -> click(player, "Confirm"));
        chat(player);
        defeat(spawn(Zombie.class, 2), player);
        String told = chat(player);
        assertTrue(told.contains("Quest finished: Defeat 50 zombies or skeletons"), told);
        assertTrue(told.contains("Tier 1 is within reach"), told);
        defeat(spawn(Zombie.class, 2), player);
        assertEquals("", chat(player));
        assertEquals(50, done());
        player.performCommand("burpath progress");
        click(player, "Confirm");
        assertEquals(1, data(player).tier());
        assertEquals(0, done(), "The next quest starts from the beginning");
        assertTrue(run(player, "burpath progress").isEmpty());
    }

    /** A click on Confirm is refused if the quest is not done any more, and the player learns why. */
    @Test
    void theMenuDoesNotReplaceTheQuest() {
        give(player, "sun", 0);
        prepare(player);
        player.performCommand("burpath progress");
        console("burpath admin setquest Tester 3");
        settle();
        chat(player);
        click(player, "Confirm");
        assertEquals(0, data(player).tier());
        assertTrue(chat(player).contains("Finish the quest first: Defeat 50 zombies or skeletons."));
    }

    /** What is done while the advancement is being saved belongs to the Tier before. */
    @Test
    void nothingIsCarriedOverToTheNextQuest() {
        give(player, "wild", 3);
        prepare(player);
        console("burpath admin setquest Tester 100");
        settle();
        player.performCommand("burpath progress");
        simulate(player).simulateInventoryClick(30);
        service().gain(player, 5, 2);
        ticks(1);
        settle();
        service().saveGains();
        settle();
        assertEquals(4, data(player).tier());
        assertEquals(0, done());
        assertEquals(configuration().tiers().points(4) + 5, data(player).points());
    }

    @Test
    void silkTouchDoesNotCount() {
        give(player, "sun", 1);
        breakBlock(Material.GLOWSTONE);
        breakBlock(Material.STONE);
        assertEquals(1, done());
        ItemStack pickaxe = new ItemStack(Material.DIAMOND_PICKAXE);
        pickaxe.addUnsafeEnchantment(Enchantment.SILK_TOUCH, 1);
        player.getInventory().setItemInMainHand(pickaxe);
        breakBlock(Material.GLOWSTONE);
        assertEquals(1, done());
    }

    @Test
    void breedingCounts() {
        give(player, "wild", 0);
        Cow cow = spawn(Cow.class, 1);
        new EntityBreedEvent(cow, cow, cow, player, null, 1).callEvent();
        new EntityBreedEvent(cow, cow, cow, null, null, 1).callEvent();
        assertEquals(1, done());
    }

    @Test
    void onlyFishCountAsFish() {
        give(player, "tide", 0);
        for (Material caught : List.of(Material.COD, Material.LEATHER_BOOTS)) {
            Item item = player.getWorld().dropItem(player.getLocation(), new ItemStack(caught));
            FishHook hook = player.getWorld().spawn(player.getLocation(), FishHook.class);
            new PlayerFishEvent(player, item, hook, PlayerFishEvent.State.CAUGHT_FISH).callEvent();
        }
        assertEquals(1, done());
    }

    @Test
    void thrownPearlsCount() {
        give(player, "end", 0);
        EnderPearl pearl = player.getWorld().spawn(player.getLocation(), EnderPearl.class);
        pearl.setShooter(player);
        new ProjectileLaunchEvent(pearl).callEvent();
        assertEquals(1, done());
    }

    @Test
    void onlyTheWayOnFootCountsAndOnlyUnderTheConditions() {
        give(player, "echo", 0);
        ticks(20);
        walk(5);
        assertEquals(0, done(), "The Echo has to sneak");
        player.setSneaking(true);
        walk(1.5);
        walk(1.5);
        assertEquals(3, done(), "Parts of blocks add up");
        player.teleport(player.getLocation().add(30, 0, 0));
        ticks(20);
        assertEquals(3, done());
        walk(500);
        assertEquals(3, done(), "Nobody is that fast");
        walk(2);
        assertEquals(5, done());
    }

    /** Text above the hotbar for every block would hide everything else. */
    @Test
    void longWaysAreNotShownAllTheTime() {
        give(player, "echo", 0);
        player.setSneaking(true);
        ticks(20);
        actionBar(player);
        walk(8);
        assertEquals("", actionBar(player));
        walk(4);
        assertEquals("Sneak 500 blocks: 12 / 500", actionBar(player));
    }

    @Test
    void creativeModeDoesNotCount() {
        give(player, "sun", 0);
        player.setGameMode(GameMode.CREATIVE);
        defeat(spawn(Zombie.class, 2), player);
        assertEquals(0, done());
    }

    @Test
    void questsCanBeTurnedOffOrLeftOut() throws Exception {
        give(player, "sun", 0);
        pathLevel(player, 100);
        configure("tiers.yml", "quests: true", "quests: false");
        player.performCommand("burpath progress");
        click(player, "Confirm");
        assertEquals(1, data(player).tier());

        Files.writeString(file("quests.yml"), "tide:\n  2: {type: kill, text: Defeat %amount%, amount: 1500}\n"
                + "gone:\n  1: {type: kill, text: Nothing, amount: 1}\n");
        configure("tiers.yml", "quests: false", "quests: true");
        assertTrue(configuration().quest("sun", 2).isEmpty());
        assertEquals("Defeat 1,500", configuration().quest("tide", 2).orElseThrow().text());
        give(player, "tide", 1);
        defeat(spawn(Cow.class, 1), player);
        defeat(spawn(Blaze.class, 1), player);
        assertEquals(1, done(), "Without targets, it is about hostile creatures");
        assertFalse(configuration().quest("gone", 1).isPresent());
    }

    @Test
    void afterARestartAMistakeOnlyCostsTheQuestItIsIn() throws Exception {
        change("quests.yml", "targets: [glowstone]", "targets: [glowstones]");
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
        settle();
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(configuration().quest("sun", 2).isEmpty());
        assertTrue(configuration().quest("sun", 3).isPresent());
    }
}
