package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.ability.EffectKeeper.Bonus;
import io.github.azenenen.burpath.api.AbilityActivateEvent;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.integration.RegionGuard;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Durations;
import io.github.azenenen.burpath.util.Platform;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;

/**
 * Works out what every player has from their Path and Tier, keeps it applied and runs abilities. Everything is
 * derived from the saved data each time, so there is no reward that could be given twice.
 */
public final class AbilityService {

    /** How often conditions are checked and periodic abilities can run. */
    public static final int HEARTBEAT = 20;
    /** Not right away, so that two plugins that disagree about a potion effect do not fight every tick. */
    private static final int REPAIR_DELAY = 10;
    private static final int COOLDOWN_MESSAGE_PAUSE = 5 * 20;

    private static final class Session {
        private boolean restored;
        /** {@code null} while BurPath does nothing for the player. */
        private PathDefinition path;
        private int tier;
        private List<Ability> unlocked = List.of();
        /** Passive and conditional abilities that are on right now. */
        private List<Ability> active = List.of();
        private Set<PotionEffectType> potions = Set.of();
        private final Map<String, Integer> nextRun = new HashMap<>();
        private final Map<String, Integer> nextCooldownMessage = new HashMap<>();
        private int lastCombat;
        private int hiddenUntil;
        private boolean repairing;
    }

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;
    private final EffectKeeper keeper;
    private final Platform platform;
    private RegionGuard regions = RegionGuard.NONE;
    private final Map<UUID, Session> sessions = new HashMap<>();
    /** The tick from which on an ability is ready. Kept when a player leaves, so that rejoining does not help. */
    private final Map<UUID, Map<String, Integer>> cooldowns = new HashMap<>();

    public AbilityService(JavaPlugin plugin, Supplier<Configuration> configuration, PlayerDataService data,
                          EffectKeeper keeper, Platform platform) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.data = data;
        this.keeper = keeper;
        this.platform = platform;
    }

    public void regions(RegionGuard guard) {
        regions = guard;
    }

    private int now() {
        return plugin.getServer().getCurrentTick();
    }

    /** Applies the current data and configuration to an online player. Can be called at any time. */
    public void refresh(Player player) {
        Optional<PlayerData> saved = data.get(player.getUniqueId());
        if (saved.isEmpty()) {
            return;
        }
        Configuration current = configuration.get();
        Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> {
            Session created = new Session();
            created.lastCombat = now() - current.settings().combatTicks();
            return created;
        });
        PathDefinition path = saved.get().hasPath() ? current.paths().get(saved.get().path()) : null;
        String world = player.getWorld().getName();
        boolean on = path != null && player.hasPermission("burpath.use")
                && !current.settings().disabledWorlds().contains(world);
        session.path = on ? path : null;
        session.tier = current.tiers().effective(saved.get().tier());
        session.unlocked = !on ? List.of() : current.unlocked(path.id(), session.tier).stream()
                .filter(ability -> !ability.disabledWorlds().contains(world))
                .filter(ability -> ability.permission().isEmpty() || player.hasPermission(ability.permission()))
                .toList();
        session.nextRun.keySet().retainAll(session.unlocked.stream().map(Ability::id).toList());
        session.active = findActive(player, session);
        apply(player, session);
    }

    public void refreshAll() {
        plugin.getServer().getOnlinePlayers().forEach(this::refresh);
    }

    /** Takes everything back before a player leaves or the plugin stops. */
    public void leave(Player player) {
        if (sessions.remove(player.getUniqueId()) != null) {
            keeper.remove(player);
        }
    }

    private List<Ability> findActive(Player player, Session session) {
        boolean regionAllows = session.path == null || regions.allowsAbilities(player, player.getLocation());
        return session.unlocked.stream().filter(ability -> ability.type().isLasting())
                .filter(ability -> regionAllows || ability.ignoresRegions())
                .filter(ability -> conditionsMet(player, session, ability)).toList();
    }

    private boolean conditionsMet(Player player, Session session, Ability ability) {
        if (ability.conditions().isEmpty()) {
            return true;
        }
        Condition.Situation situation = new Condition.Situation(player, platform, now() - session.lastCombat);
        return ability.conditions().stream().allMatch(condition -> condition.test(situation));
    }

    private void apply(Player player, Session session) {
        if (player.isDead()) {
            return;
        }
        List<Bonus> bonuses = new ArrayList<>();
        Map<PotionEffectType, Integer> potions = new HashMap<>();
        if (session.path != null) {
            TierTable.Rewards rewards = configuration.get().tiers().rewards(session.tier);
            bonuses.add(new Bonus(Attribute.MAX_HEALTH, key("reward/max_health"), Operation.ADD_NUMBER,
                    rewards.maxHealth()));
            bonuses.add(new Bonus(Attribute.BLOCK_BREAK_SPEED, key("reward/mining_speed"), Operation.ADD_SCALAR,
                    rewards.miningSpeed()));
            if (rewards.speed() > 0) {
                potions.put(PotionEffectType.SPEED, rewards.speed());
            }
        }
        for (Ability ability : session.active) {
            for (int i = 0; i < ability.lasting().size(); i++) {
                if (ability.lasting().get(i) instanceof Lasting.AttributeBonus bonus) {
                    bonuses.add(new Bonus(bonus.attribute(), key("ability/" + ability.id() + "/" + i),
                            bonus.operation(), bonus.amount()));
                } else if (ability.lasting().get(i) instanceof Lasting.KeptPotion potion) {
                    potions.merge(potion.type(), potion.level(), Math::max);
                }
            }
        }
        session.potions = Set.copyOf(potions.keySet());
        if (session.restored) {
            keeper.apply(player, bonuses, potions);
        } else {
            session.restored = true;
            keeper.restore(player, bonuses, potions);
        }
    }

    private static NamespacedKey key(String name) {
        return new NamespacedKey(EffectKeeper.NAMESPACE, name);
    }

    /** One task for all players: checks conditions and runs periodic abilities. */
    public void heartbeat() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Session session = sessions.get(player.getUniqueId());
            if (session == null || session.path == null || player.isDead()) {
                continue;
            }
            List<Ability> active = findActive(player, session);
            if (!active.equals(session.active)) {
                session.active = active;
                apply(player, session);
            }
            for (Ability ability : session.unlocked) {
                if (ability.type() == AbilityType.PERIODIC) {
                    runPeriodic(player, session, ability);
                }
            }
        }
        int now = now();
        cooldowns.values().forEach(entries -> entries.values().removeIf(ready -> ready <= now));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    private void runPeriodic(Player player, Session session, Ability ability) {
        int next = session.nextRun.computeIfAbsent(ability.id(), id -> now() + ability.interval());
        if (now() >= next && player.getGameMode() != GameMode.SPECTATOR && isAllowedHere(player, ability)
                && conditionsMet(player, session, ability)) {
            session.nextRun.put(ability.id(), now() + ability.interval());
            run(player, session, ability, null);
        }
    }

    private boolean isAllowedHere(Player player, Ability ability) {
        return ability.ignoresRegions() || regions.allowsAbilities(player, player.getLocation());
    }

    /** Whether it is worth calling {@link #trigger}. */
    public boolean reactsTo(Player player, Trigger trigger) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && session.unlocked.stream().anyMatch(ability -> ability.trigger() == trigger);
    }

    /** Runs the abilities that react to something, unless they are not ready. */
    public void trigger(Player player, Trigger trigger, Entity cause) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || !player.isOnline() || player.isDead()) {
            return;
        }
        Settings settings = configuration.get().settings();
        for (Ability ability : session.unlocked) {
            if (ability.trigger() != trigger
                    || cause instanceof Player && !(ability.pvp() && settings.pvpTriggers())
                    || !isAllowedHere(player, ability) || !conditionsMet(player, session, ability)) {
                continue;
            }
            int left = cooldownLeft(player.getUniqueId(), ability);
            if (left > 0) {
                showCooldown(player, session, ability, left);
            } else {
                run(player, session, ability, cause);
            }
        }
    }

    private void showCooldown(Player player, Session session, Ability ability, int left) {
        if (configuration.get().settings().cooldownMessages()
                && now() >= session.nextCooldownMessage.getOrDefault(ability.id(), 0)) {
            session.nextCooldownMessage.put(ability.id(), now() + COOLDOWN_MESSAGE_PAUSE);
            player.sendActionBar(configuration.get().messages().text("ability.cooldown", "ability", ability.name(),
                    "time", Durations.write(configuration.get().messages(), left)));
        }
    }

    private void run(Player player, Session session, Ability ability, Entity cause) {
        if (!new AbilityActivateEvent(player, ability.id()).callEvent()) {
            return;
        }
        Configuration current = configuration.get();
        // Before the actions, because they can cause events that would trigger the ability again.
        if (ability.cooldown() > 0) {
            cooldowns.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>())
                    .put(ability.id(), now() + ability.cooldown());
        }
        Action.Context context = new Action.Context(player, cause, platform, regions, current.messages(),
                current.settings().detectPlayers(), current.settings().particles(),
                ticks -> session.hiddenUntil = now() + ticks);
        boolean worked = false;
        try {
            for (Action action : ability.actions()) {
                worked |= action.run(context);
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "The ability " + ability.id() + " failed", exception);
        }
        if (!worked) {
            Map<String, Integer> waiting = cooldowns.get(player.getUniqueId());
            if (waiting != null) {
                waiting.remove(ability.id());
            }
            return;
        }
        if (ability.sound() != null && current.settings().sounds()) {
            ability.sound().play(player);
        }
        if (ability.particle() != null && current.settings().particles()) {
            player.getWorld().spawnParticle(ability.particle(), player.getLocation().add(0, 1, 0), 24, 0.6, 0.6, 0.6,
                    0.05);
        }
        if (ability.type() == AbilityType.TRIGGERED && !ability.hasOwnText()
                && current.settings().activationMessages()) {
            player.sendActionBar(current.messages().text("ability.activated", "ability",
                    net.kyori.adventure.text.Component.text(ability.name(), session.path.color())));
        }
    }

    /** Ticks until the ability is ready, 0 if it is. */
    public int cooldownLeft(UUID player, Ability ability) {
        return Math.max(0, cooldowns.getOrDefault(player, Map.of()).getOrDefault(ability.id(), 0) - now());
    }

    /** Passive and conditional effects of one kind that are on right now. */
    public <T extends Lasting> Stream<T> lasting(Player player, Class<T> kind) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? Stream.empty()
                : session.active.stream().flatMap(ability -> ability.lasting().stream()).filter(kind::isInstance)
                        .map(kind::cast);
    }

    /** What is left of damage to the player, from 0 to 1. */
    public double damageLeft(Player player, DamageSource source) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.active.isEmpty()) {
            return 1;
        }
        Settings settings = configuration.get().settings();
        Entity attacker = source.getCausingEntity();
        boolean pvp = attacker instanceof Player && !attacker.equals(player);
        double left = 1;
        for (Ability ability : session.active) {
            if (pvp && !ability.pvp()) {
                continue;
            }
            for (Lasting effect : ability.lasting()) {
                if (effect instanceof Lasting.DamageReduction reduction && matches(reduction, source)) {
                    double amount = reduction.amount() * (pvp ? settings.pvpReduction() : 1);
                    if (amount >= 1 && settings.allowImmunity()) {
                        return 0;
                    }
                    left *= 1 - Math.min(1, amount);
                }
            }
        }
        return Math.max(left, 1 - settings.maxReduction());
    }

    private static boolean matches(Lasting.DamageReduction reduction, DamageSource source) {
        Entity attacker = source.getCausingEntity();
        return (reduction.types().isEmpty() || reduction.types().contains(source.getDamageType()))
                && (reduction.attackers().isEmpty()
                || attacker != null && reduction.attackers().contains(attacker.getType()));
    }

    public void markCombat(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session != null) {
            session.lastCombat = now();
        }
    }

    public boolean isHidden(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && now() < session.hiddenUntil;
    }

    /** Brings a permanent potion effect back after something removed it, for example milk. */
    public void potionChanged(Player player, PotionEffectType type) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.repairing || !session.potions.contains(type) || keeper.isWorkingOn(player)) {
            return;
        }
        session.repairing = true;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            session.repairing = false;
            if (sessions.get(player.getUniqueId()) == session) {
                apply(player, session);
            }
        }, REPAIR_DELAY);
    }
}
