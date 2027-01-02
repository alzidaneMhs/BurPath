package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.ability.EffectKeeper.Bonus;
import io.github.azenenen.burpath.api.AbilityActivateEvent;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.integration.RegionGuard;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Durations;
import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.Brush;
import io.github.azenenen.burpath.visual.Cue;
import io.github.azenenen.burpath.visual.Spot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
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
    /** Nobody wants to read about a rest that is over before they have read it. */
    private static final int SHORT_REST = 3 * 20;
    private static final int SHOW_PAUSE = 15 * 20;

    /** @param index of the effect within the ability */
    private record Active(Ability ability, int index, Lasting effect) {
    }

    private static final class Session {
        private boolean restored;
        /** The tick of every second in which the player is looked at. */
        private int turn;
        /** {@code null} while BurPath does nothing for the player. */
        private PathDefinition path;
        private int tier;
        private List<Ability> unlocked = List.of();
        /** Effects of passive and conditional abilities that are on right now. */
        private List<Active> active = List.of();
        private Set<PotionEffectType> potions = Set.of();
        private final Map<String, Integer> nextRun = new HashMap<>();
        private final Map<String, Integer> nextCooldownMessage = new HashMap<>();
        private final Map<String, Integer> nextShow = new HashMap<>();
        /** How often the triggers of abilities have happened that need more than one time. Only within a fight. */
        private final Map<String, Integer> charges = new HashMap<>();
        /** What the abilities of the player react to. */
        private Set<Trigger> triggers = Set.of();
        /** The kind of block that the player broke or tried to break last. */
        private Material digging = Material.AIR;
        private int lastCombat;
        private int hiddenUntil;
        /** When the player has teleported the last time, by an ability or an ender pearl. */
        private int teleported = Integer.MIN_VALUE / 2;
        private boolean repairing;
    }

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;
    private final EffectKeeper keeper;
    private final Platform platform;
    private final Powers powers;
    private RegionGuard regions = RegionGuard.NONE;
    private final Map<UUID, Session> sessions = new HashMap<>();
    /** The tick from which on an ability is ready. Kept when a player leaves, so that rejoining does not help. */
    private final Map<UUID, Map<String, Integer>> cooldowns = new HashMap<>();
    private int nextTurn;

    public AbilityService(JavaPlugin plugin, Supplier<Configuration> configuration, PlayerDataService data,
                          EffectKeeper keeper, Platform platform) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.data = data;
        this.keeper = keeper;
        this.platform = platform;
        this.powers = new Powers(plugin, configuration, platform, this::lasting);
        powers.fights().onChange(this::showFight);
    }

    public void regions(RegionGuard guard) {
        regions = guard;
        powers.regions(guard);
    }

    public Powers powers() {
        return powers;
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
            created.turn = nextTurn++ % HEARTBEAT;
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
        session.triggers = session.unlocked.stream().map(Ability::trigger).filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        session.nextRun.keySet().retainAll(session.unlocked.stream().map(Ability::id).toList());
        session.active = findActive(player, session);
        apply(player, session);
    }

    public void refreshAll() {
        plugin.getServer().getOnlinePlayers().forEach(this::refresh);
    }

    /** Takes everything back before a player leaves or the plugin stops. */
    public void leave(Player player) {
        powers.holds().forget(player);
        powers.fliers().forget(player);
        powers.whirls().forget(player);
        powers.waysBack().forget(player);
        powers.ground().forget(player);
        powers.fights().forget(player);
        powers.packs().dismiss(player);
        if (sessions.remove(player.getUniqueId()) != null) {
            keeper.remove(player);
        }
    }

    private List<Active> findActive(Player player, Session session) {
        boolean regionAllows = session.path == null || regions.allowsAbilities(player, player.getLocation());
        List<Active> active = new ArrayList<>();
        for (Ability ability : session.unlocked) {
            if (ability.type().isLasting() && (regionAllows || ability.ignoresRegions())
                    && allMet(player, ability.conditions())) {
                for (int i = 0; i < ability.lasting().size(); i++) {
                    Ability.Kept kept = ability.lasting().get(i);
                    if (allMet(player, kept.conditions())) {
                        active.add(new Active(ability, i, kept.effect()));
                    }
                }
            }
        }
        return List.copyOf(active);
    }

    private boolean allMet(Player player, List<Condition> conditions) {
        return conditions.isEmpty() || Condition.all(conditions, situation(player));
    }

    /** For testing conditions. */
    public Condition.Situation situation(Player player) {
        Session session = sessions.get(player.getUniqueId());
        Fights fights = powers.fights();
        return new Condition.Situation(player, platform, session == null ? Long.MAX_VALUE
                : Math.min(now() - session.lastCombat, fights.since(player)), fights.isFighting(player));
    }

    /** Tells a player that their Path has woken up or rests again. */
    private void showFight(Player player, boolean fighting) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        session.charges.clear();
        if (session.path == null || !player.isOnline() || player.isDead()) {
            return;
        }
        Configuration current = configuration.get();
        if (current.settings().fightMessages()) {
            player.sendActionBar(current.messages().text(fighting ? "ability.fight-begins" : "ability.fight-ends",
                    "path", session.path.displayName()));
        }
        if (fighting) {
            powers.stage().play(session.path.look().fight(), Spot.around(player));
        }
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
        for (Active active : session.active) {
            NamespacedKey key = key("ability/" + active.ability().id() + "/" + active.index());
            switch (active.effect()) {
                case Lasting.AttributeBonus bonus -> bonuses.add(new Bonus(bonus.attribute(), key, bonus.operation(),
                        bonus.amount()));
                case Lasting.KeptPotion potion -> potions.merge(potion.type(), potion.level(), Math::max);
                case Lasting.GoldenHearts hearts -> bonuses.add(new Bonus(Attribute.MAX_ABSORPTION, key,
                        Operation.ADD_NUMBER, hearts.amount()));
                case Lasting.MiningBonus mining when mining.blocks().contains(session.digging) ->
                        bonuses.add(new Bonus(Attribute.BLOCK_BREAK_SPEED, key, Operation.ADD_SCALAR,
                                mining.amount()));
                default -> {
                    // Asked for when it matters.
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

    /**
     * One task for all players: checks conditions and runs periodic abilities. Called every tick, but every player has
     * their turn only once per second. If all of them had it at the same time, a large fight could be felt.
     */
    public void heartbeat() {
        int turn = Math.floorMod(now(), HEARTBEAT);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Session session = sessions.get(player.getUniqueId());
            if (session == null || session.path == null || session.turn != turn || player.isDead()) {
                continue;
            }
            List<Active> active = findActive(player, session);
            if (!active.equals(session.active)) {
                showNew(player, session, active);
                session.active = active;
                apply(player, session);
            }
            active.forEach(each -> gild(player, each));
            for (Ability ability : session.unlocked) {
                if (ability.type() == AbilityType.PERIODIC) {
                    runPeriodic(player, session, ability);
                }
            }
            if (reactsTo(player, Trigger.VOID)) {
                powers.ground().note(player);
            }
        }
        if (turn != 0) {
            return;
        }
        powers.fights().expire();
        int now = now();
        cooldowns.values().forEach(entries -> entries.values().removeIf(ready -> ready <= now));
        cooldowns.values().removeIf(Map::isEmpty);
    }

    /** Shows that an ability with conditions has begun to work, but not every time somebody jumps out of the water. */
    private void showNew(Player player, Session session, List<Active> active) {
        Set<Ability> before = new HashSet<>();
        session.active.forEach(each -> before.add(each.ability()));
        for (Active each : active) {
            Ability ability = each.ability();
            List<Cue> show = powers.stage().look(ability.id()).cast();
            if (ability.type() == AbilityType.CONDITIONAL && !show.isEmpty() && before.add(ability)
                    && now() >= session.nextShow.getOrDefault(ability.id(), 0)) {
                session.nextShow.put(ability.id(), now() + SHOW_PAUSE);
                powers.stage().play(show, Spot.around(player));
            }
        }
    }

    /** Gives golden hearts back some time after they were lost. The time also runs while the player is away. */
    private void gild(Player player, Active active) {
        if (active.effect() instanceof Lasting.GoldenHearts hearts) {
            if (player.getAbsorptionAmount() < hearts.amount()) {
                if (cooldownLeft(player.getUniqueId(), active.ability()) > 0) {
                    return;
                }
                player.setAbsorptionAmount(hearts.amount());
            }
            // Also right after they came back, because they may be lost again before the next look at them.
            rest(player, active.ability(), hearts.refill());
        }
    }

    /** Whoever breaks another kind of block may be faster or slower at it. */
    public void dig(Player player, Material block) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || block == session.digging) {
            return;
        }
        Material before = session.digging;
        session.digging = block;
        if (lasting(player, Lasting.MiningBonus.class)
                .anyMatch(bonus -> bonus.blocks().contains(before) != bonus.blocks().contains(block))) {
            apply(player, session);
        }
    }

    private void runPeriodic(Player player, Session session, Ability ability) {
        int next = session.nextRun.computeIfAbsent(ability.id(), id -> now() + ability.interval());
        // Without anything to do it stays ready, and starts as soon as somebody comes close enough.
        if (now() >= next && player.getGameMode() != GameMode.SPECTATOR && !isAsleep(player, ability)
                && isAllowedHere(player, ability)
                && allMet(player, ability.conditions()) && run(player, session, ability, null)) {
            session.nextRun.put(ability.id(), now() + ability.interval());
        }
    }

    /** Most players are in peace most of the time, so nobody is asked about what only happens in a fight. */
    private boolean isAsleep(Player player, Ability ability) {
        return ability.needsFight() && configuration.get().settings().onlyInFights()
                && !powers.fights().isFighting(player);
    }

    private boolean isAllowedHere(Player player, Ability ability) {
        return ability.ignoresRegions() || regions.allowsAbilities(player, player.getLocation());
    }

    /** Whether it is worth calling {@link #trigger}. */
    public boolean reactsTo(Player player, Trigger trigger) {
        Session session = sessions.get(player.getUniqueId());
        return session != null && session.triggers.contains(trigger);
    }

    /**
     * Runs the abilities that react to something, unless they are not ready.
     *
     * @param cause who did it, or {@code null}
     * @return whether anything happened
     */
    public boolean trigger(Player player, Trigger trigger, Entity cause) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || !session.triggers.contains(trigger) || !player.isOnline() || player.isDead()) {
            return false;
        }
        // Players who hurt themself, for example with their own TNT, are no enemy to answer.
        Entity other = player.equals(cause) ? null : cause;
        boolean worked = false;
        Settings settings = configuration.get().settings();
        for (Ability ability : session.unlocked) {
            if (ability.trigger() != trigger) {
                continue;
            }
            int left = cooldownLeft(player.getUniqueId(), ability);
            boolean tells = left > 0 && settings.cooldownMessages() && ability.cooldown() > SHORT_REST
                    && now() >= session.nextCooldownMessage.getOrDefault(ability.id(), 0);
            // Regions and conditions take the longest to look at, so they come last.
            if (left > 0 && !tells || other instanceof Player && !(ability.pvp() && settings.pvpTriggers())
                    || !isAllowedHere(player, ability) || !allMet(player, ability.conditions())) {
                continue;
            }
            if (left == 0) {
                if (isCharged(player, session, ability) && run(player, session, ability, other)) {
                    session.charges.remove(ability.id());
                    worked = true;
                }
            } else {
                session.nextCooldownMessage.put(ability.id(), now() + COOLDOWN_MESSAGE_PAUSE);
                showCooldown(player, ability, left);
            }
        }
        return worked;
    }

    /** Counts the trigger, and returns whether it has happened often enough. */
    private boolean isCharged(Player player, Session session, Ability ability) {
        if (ability.every() == 1 || session.charges.merge(ability.id(), 1, Integer::sum) >= ability.every()) {
            return true;
        }
        powers.stage().play(powers.stage().look(ability.id()).charge(), Spot.around(player));
        return false;
    }

    /**
     * Runs what a player starts with a key, if it is ready.
     *
     * @return whether there is such an ability here. The key then does nothing else
     */
    public boolean activate(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        boolean found = false;
        for (Ability ability : session.unlocked) {
            if (ability.type() != AbilityType.ACTIVE || !isAllowedHere(player, ability)) {
                continue;
            }
            found = true;
            if (powers.waysBack().isReady(player, ability)) {
                goBack(player, session, ability);
                continue;
            }
            int left = cooldownLeft(player.getUniqueId(), ability);
            // Whoever presses a key gets an answer every time.
            if (left > 0) {
                showCooldown(player, ability, left);
            } else if (powers.holds().isFrozen(player) && !ability.breaksFree() || !allMet(player, ability.conditions())
                    || !run(player, session, ability, null)) {
                player.sendActionBar(whyNot(player, ability));
            }
        }
        return found;
    }

    /** The second half of an ability that has already begun, so it does not have to be ready. */
    private void goBack(Player player, Session session, Ability ability) {
        Location here = player.getLocation();
        if (powers.holds().isFrozen(player) || !new AbilityActivateEvent(player, ability.id()).callEvent()
                || !powers.waysBack().take(player)) {
            player.sendActionBar(configuration.get().messages().text("ability.no-effect", "ability", ability.name()));
            return;
        }
        // Two steps, and then a whole break.
        rest(player, ability, ability.cooldown());
        show(player, session, ability, here);
    }

    /** Tells apart that nobody is there from everything else, because only the player can do something about that. */
    private Component whyNot(Player player, Ability ability) {
        Messages messages = configuration.get().messages();
        double reach = ability.reach();
        boolean alone = reach > 0 && Powers.around(player, player.getLocation(), reach,
                other -> powers.isEnemy(player, other, Creatures.ALL, Powers.Rivals.ALL)).isEmpty();
        return alone ? messages.text("ability.no-target", "ability", ability.name(), "radius", Text.number(reach))
                : messages.text("ability.no-effect", "ability", ability.name());
    }

    private void showCooldown(Player player, Ability ability, int left) {
        player.sendActionBar(configuration.get().messages().text("ability.cooldown", "ability", ability.name(),
                "time", Durations.write(configuration.get().messages(), left)));
    }

    private void rest(Player player, Ability ability, int ticks) {
        cooldowns.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>()).put(ability.id(), now() + ticks);
    }

    /** Returns whether anything happened. */
    private boolean run(Player player, Session session, Ability ability, Entity cause) {
        if (!new AbilityActivateEvent(player, ability.id()).callEvent()) {
            return false;
        }
        // Before the actions, because they can cause events that would trigger the ability again.
        if (ability.cooldown() > 0) {
            rest(player, ability, ability.cooldown());
        }
        Location start = player.getLocation();
        Action.Context context = new Action.Context(powers, ability, player, cause, player::getLocation, start,
                new HashSet<>(), () -> situation(player), ticks -> session.hiddenUntil = now() + ticks);
        boolean worked = false;
        try {
            worked = Action.runAll(ability.actions(), context);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(Level.SEVERE, "The ability " + ability.id() + " failed", exception);
        }
        if (!worked) {
            Map<String, Integer> waiting = cooldowns.get(player.getUniqueId());
            if (waiting != null) {
                waiting.remove(ability.id());
            }
            return false;
        }
        show(player, session, ability, start);
        return true;
    }

    /** Lets everybody see and hear that an ability has worked. */
    private void show(Player player, Session session, Ability ability, Location start) {
        Configuration current = configuration.get();
        if (ability.sound() != null && current.settings().sounds()) {
            if (ability.type() == AbilityType.ACTIVE) {
                // Everybody around should notice that something is coming.
                powers.stage().sound(start, ability.sound().sound());
            } else {
                ability.sound().play(player);
            }
        }
        if (ability.particle() != null && current.settings().particles()) {
            Location here = player.getLocation();
            powers.stage().canvas(here, player).puff(Brush.of(ability.particle()), here.getX(), here.getY() + 1,
                    here.getZ(), 24, 0.6, 0.05);
        }
        powers.stage().play(powers.stage().look(ability.id()).cast(), Spot.around(player, start));
        if (ability.type().needsRest() && !ability.hasOwnText() && current.settings().activationMessages()) {
            Component name = Component.text(ability.name(), session.path.color());
            int wayBack = powers.waysBack().ticksLeft(player, ability);
            player.sendActionBar(wayBack == 0 ? current.messages().text("ability.activated", "ability", name)
                    : current.messages().text("ability.way-back", "ability", name, "time",
                            Durations.write(current.messages(), wayBack)));
        }
    }

    /** Ticks until the ability is ready, 0 if it is. */
    public int cooldownLeft(UUID player, Ability ability) {
        return Math.max(0, cooldowns.getOrDefault(player, Map.of()).getOrDefault(ability.id(), 0) - now());
    }

    /** Heals a player by a share of what their blow has done. */
    public void drain(Player player, double damage) {
        double share = lasting(player, Lasting.LifeSteal.class).mapToDouble(Lasting.LifeSteal::amount).sum();
        if (share > 0 && damage > 0 && !player.isDead() && player.getHealth() < EffectKeeper.maxHealth(player)) {
            player.heal(share * damage);
        }
    }

    /** Passive and conditional effects of one kind that are on right now. */
    public <T extends Lasting> Stream<T> lasting(Player player, Class<T> kind) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? Stream.empty()
                : session.active.stream().map(Active::effect).filter(kind::isInstance).map(kind::cast);
    }

    /** What damage by the player is multiplied with. */
    public double damageDealt(Player player, Entity target) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? 1 : 1 + lasting(player, Lasting.DamageBonus.class)
                .filter(bonus -> bonus.isFor(target))
                .filter(bonus -> bonus.after() == 0 || now() - session.teleported <= bonus.after())
                .mapToDouble(Lasting.DamageBonus::amount).sum();
    }

    /** Notes that a player has folded space, and is somewhere else than others expect. */
    public void teleported(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session != null) {
            session.teleported = now();
        }
    }

    /** What is left of damage to the player, from 0 to 1. */
    public double damageLeft(Player player, DamageSource source) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return 1;
        }
        Settings settings = configuration.get().settings();
        Entity attacker = source.getCausingEntity();
        boolean pvp = attacker instanceof Player && !attacker.equals(player);
        // Zones only last for seconds, so they protect from players as much as from everything else.
        double left = powers.zones().damageLeft(player, source);
        for (Active active : session.active) {
            if (active.effect() instanceof Lasting.DamageReduction reduction && matches(reduction, source)
                    && (!pvp || active.ability().pvp())) {
                double amount = reduction.amount() * (pvp ? settings.pvpReduction() : 1);
                if (amount >= 1 && settings.allowImmunity()) {
                    return 0;
                }
                left *= 1 - Math.min(1, amount);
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
