package io.github.azenenen.burpath.quest;

import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.ability.Condition;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** Counts what players do for the experience of their Path and for their quest. */
public final class QuestListener implements Listener {

    /** Nobody moves further than this in a second. More is a teleport. */
    private static final double MOST_PER_SECOND = 80;

    /** Where a player was one second ago, and the part of a block that has not been counted yet. */
    private record Walk(Location from, double rest) {
    }

    private final Server server;
    private final ProgressionService progression;
    private final AbilityService abilities;
    private final Map<UUID, Walk> walks = new HashMap<>();

    public QuestListener(Server server, ProgressionService progression, AbilityService abilities) {
        this.server = server;
        this.progression = progression;
        this.abilities = abilities;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onExperience(PlayerExpChangeEvent event) {
        if (event.getAmount() > 0 && progression.isOn(event.getPlayer())) {
            progression.gain(event.getPlayer(), event.getAmount());
        }
    }

    /** The quest a player could do something for right now. */
    private Optional<Quest> open(Player player, QuestType type) {
        boolean playing = player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
        return !playing ? Optional.empty() : progression.openQuest(player).filter(quest -> quest.type() == type);
    }

    private boolean conditionsMet(Player player, Quest quest) {
        Condition.Situation situation = abilities.situation(player);
        return quest.conditions().stream().allMatch(condition -> condition.test(situation));
    }

    private void count(Player player, QuestType type, Predicate<Quest> fits) {
        open(player, type).filter(fits).filter(quest -> conditionsMet(player, quest))
                .ifPresent(quest -> progression.workOn(player, quest, 1));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null && !killer.equals(event.getEntity())) {
            count(killer, QuestType.KILL, quest -> quest.entities().isEmpty() ? event.getEntity() instanceof Enemy
                    : quest.counts(event.getEntityType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        // With Silk Touch, the same block could be placed and broken again and again.
        if (!event.getPlayer().getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH)) {
            count(event.getPlayer(), QuestType.MINE, quest -> quest.counts(event.getBlock().getType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (event.getBreeder() instanceof Player player) {
            count(player, QuestType.BREED, quest -> quest.counts(event.getEntityType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item caught) {
            count(event.getPlayer(), QuestType.FISH, quest -> quest.counts(caught.getItemStack().getType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onThrow(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player) {
            count(player, QuestType.THROW, quest -> quest.counts(event.getEntityType()));
        }
    }

    /** Runs once per second and measures the way of everybody who has to travel. */
    public void measure() {
        for (Player player : server.getOnlinePlayers()) {
            Quest quest = open(player, QuestType.TRAVEL).orElse(null);
            if (quest == null || player.isDead()) {
                walks.remove(player.getUniqueId());
                continue;
            }
            Location here = player.getLocation();
            Walk before = walks.get(player.getUniqueId());
            double way = before == null || !here.getWorld().equals(before.from().getWorld())
                    || !conditionsMet(player, quest) ? 0 : here.distance(before.from());
            double total = (before == null ? 0 : before.rest()) + (way > MOST_PER_SECOND ? 0 : way);
            int blocks = (int) total;
            walks.put(player.getUniqueId(), new Walk(here, total - blocks));
            if (blocks > 0) {
                progression.workOn(player, quest, blocks);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        walks.computeIfPresent(event.getPlayer().getUniqueId(), (id, walk) -> new Walk(event.getTo(), walk.rest()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        walks.remove(event.getPlayer().getUniqueId());
    }
}
