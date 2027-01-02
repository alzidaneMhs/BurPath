package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.integration.RegionGuard;
import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.visual.Stage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Boss;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Warden;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

/** What abilities can do to the world around a player, who they may do it to, and everything that takes a while. */
public final class Powers {

    /** The cosine of the angle from which on somebody is out of sight. This is a bit wider than a right angle. */
    private static final double BEHIND = -0.25;

    /** Which players an ability reaches, apart from the friends of whoever uses it. */
    public enum Rivals {
        NONE,
        /** Those who fought with the player a moment ago. */
        FOES,
        ALL
    }

    /** What the Path of a player gives them all the time. */
    interface Traits {
        <T extends Lasting> Stream<T> of(Player player, Class<T> kind);
    }

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final Platform platform;
    private final Traits traits;
    private RegionGuard regions = RegionGuard.NONE;
    private final Fights fights = new Fights(this);
    private final Stage stage;
    private final Holds holds = new Holds(this);
    private final Fliers fliers = new Fliers(this);
    private final Whirls whirls = new Whirls(this);
    private final Zones zones = new Zones(this);
    private final WaysBack waysBack = new WaysBack(this);
    private final Embers embers;
    private final MagmaPath magma = new MagmaPath(this);
    private final SafeGround ground = new SafeGround(this);
    private final Outlines outlines = new Outlines(this);
    private final Packs packs = new Packs(this);
    private boolean striking;

    Powers(JavaPlugin plugin, Supplier<Configuration> configuration, Platform platform, Traits traits) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.platform = platform;
        this.traits = traits;
        this.stage = new Stage(plugin, configuration, platform);
        this.embers = new Embers(plugin.getServer());
    }

    void regions(RegionGuard guard) {
        regions = guard;
    }

    RegionGuard regions() {
        return regions;
    }

    Platform platform() {
        return platform;
    }

    Configuration configuration() {
        return configuration.get();
    }

    Settings settings() {
        return configuration.get().settings();
    }

    /** Everything that can be seen and heard. */
    public Stage stage() {
        return stage;
    }

    public Fights fights() {
        return fights;
    }

    public Holds holds() {
        return holds;
    }

    public Fliers fliers() {
        return fliers;
    }

    public Whirls whirls() {
        return whirls;
    }

    public Zones zones() {
        return zones;
    }

    public WaysBack waysBack() {
        return waysBack;
    }

    public Embers embers() {
        return embers;
    }

    public MagmaPath magma() {
        return magma;
    }

    SafeGround ground() {
        return ground;
    }

    Outlines outlines() {
        return outlines;
    }

    public Packs packs() {
        return packs;
    }

    int now() {
        return plugin.getServer().getCurrentTick();
    }

    void later(int ticks, Runnable work) {
        plugin.getServer().getScheduler().runTaskLater(plugin, work, ticks);
    }

    /** Every tick. Costs nothing while nothing is going on. */
    public void tick() {
        fliers.tick();
        holds.tick();
        zones.tick();
        whirls.tick();
        embers.tick();
        magma.tick();
        outlines.tick();
        packs.tick();
        stage.tick();
    }

    /** Leaves nothing behind when the plugin stops. */
    public void clear() {
        zones.closeAll();
        holds.releaseAll();
        fliers.clear();
        whirls.clear();
        waysBack.clear();
        magma.restoreAll();
        outlines.clear();
        packs.dismissAll();
        stage.close();
    }

    /** Whether the damage that happens right now comes from an ability. */
    public boolean isStriking() {
        return striking;
    }

    /** Hurts somebody in the name of a player. Returns whether it worked, which other plugins can prevent. */
    boolean strike(Player player, LivingEntity target, double damage, DamageType type) {
        boolean before = striking;
        striking = true;
        try {
            return platform.strike(target, player, damage, type);
        } finally {
            striking = before;
        }
    }

    /**
     * Sets somebody on fire in the name of a player. Other plugins are asked first, because fire would kill animals
     * that nobody but their owner may hurt. Returns whether they burn.
     */
    boolean ignite(Player player, LivingEntity target, int ticks) {
        if (target.getFireTicks() >= ticks) {
            return true;
        }
        EntityCombustByEntityEvent event = new EntityCombustByEntityEvent(player, target, ticks / 20f);
        if (!event.callEvent()) {
            return false;
        }
        target.setFireTicks(Math.max(target.getFireTicks(), Math.round(event.getDuration() * 20)));
        return true;
    }

    /** Lets somebody who hit a player with their hands feel the zone around that player. */
    public void strikeBack(Player player, LivingEntity hitter) {
        double damage = zones.strikesBack(player);
        if (damage > 0 && !hitter.isDead() && !(hitter instanceof Player rival && !canFight(player, rival))) {
            strike(player, hitter, damage, DamageType.THORNS);
            stage.sound(hitter.getLocation(), "enchant.thorns.hit", 1, 0.8f);
        }
    }

    /** How much of the time somebody stays held, from 0 to 1. The Path of a player can make it shorter. */
    double holdLeft(LivingEntity target, Look look) {
        return !(target instanceof Player player) ? 1 : 1 - traits.of(player, Lasting.HoldResistance.class)
                .filter(resistance -> resistance.looks().isEmpty() || resistance.looks().contains(look))
                .mapToDouble(Lasting.HoldResistance::amount).max().orElse(0);
    }

    /** Gives somebody a bad potion effect, for less time if their Path protects them from it. */
    void afflict(LivingEntity target, PotionEffect effect) {
        double resistance = !(target instanceof Player player) ? 0 : traits.of(player, Lasting.PotionResistance.class)
                .filter(entry -> entry.types().contains(effect.getType()))
                .mapToDouble(Lasting.PotionResistance::amount).max().orElse(0);
        int duration = (int) (effect.getDuration() * (1 - resistance));
        if (duration > 0) {
            target.addPotionEffect(effect.withDuration(duration));
        }
    }

    /** Too strong to be held or to die from a single blow. */
    static boolean isBoss(LivingEntity target) {
        return target instanceof Boss || target instanceof Warden || target instanceof ElderGuardian;
    }

    /** Whether somebody stands where the other one, who may look up or down, cannot see them. */
    public static boolean isBehind(Entity one, LivingEntity other) {
        Location view = other.getLocation();
        view.setPitch(0);
        Vector way = one.getLocation().toVector().subtract(view.toVector()).setY(0);
        return way.lengthSquared() > 0.01 && way.normalize().dot(view.getDirection()) < BEHIND;
    }

    /** What is left of what an ability wants to reach after config.yml has had its say. */
    Creatures allowed(Creatures wanted) {
        return wanted.atMost(settings().creatures());
    }

    /**
     * Whether a blow would bring all others of its kind against the player. Abilities that only reach what is hostile
     * leave such creatures alone.
     */
    boolean isCalm(LivingEntity target, Creatures wanted) {
        return allowed(wanted) != Creatures.ALL && (target instanceof PigZombie || target instanceof Enderman)
                && ((Mob) target).getTarget() == null;
    }

    /** Whether an ability of the player reaches somebody, as far as it wants to. */
    boolean isEnemy(Player player, LivingEntity other, Creatures creatures, Rivals rivals) {
        if (other instanceof Player rival) {
            return rivals != Rivals.NONE && (rivals == Rivals.ALL || fights.areFoes(player, rival))
                    && canFight(player, rival);
        }
        // Not everything that lives in the game is a creature, for example an armor stand.
        if (!(other instanceof Mob mob) || other.isInvulnerable()) {
            return false;
        }
        return switch (allowed(creatures)) {
            case NONE -> false;
            case HOSTILE -> isHostile(player, mob);
            case ALL -> player.equals(mob.getTarget()) || !isCompanion(player, mob)
                    && (mob instanceof Enemy || regions.canHarm(player, mob));
        };
    }

    static boolean isHostile(Player player, Mob mob) {
        // Whoever is becoming a villager again is nobody's enemy any more.
        return !(mob instanceof ZombieVillager villager && villager.isConverting())
                && (mob instanceof Enemy || player.equals(mob.getTarget()));
    }

    /** Pets of the player and of their team, and what the player rides. */
    boolean isCompanion(Player player, LivingEntity other) {
        if (packs.isLedBy(player, other)) {
            return true;
        }
        if (!settings().sparePets()) {
            return false;
        }
        if (other.equals(player.getVehicle())) {
            return true;
        }
        UUID id = owner(other);
        if (id == null || id.equals(player.getUniqueId())) {
            return id != null;
        }
        Player owner = plugin.getServer().getPlayer(id);
        return owner != null && areTeam(player, owner);
    }

    private static UUID owner(LivingEntity other) {
        return other instanceof Tameable pet && pet.isTamed() ? pet.getOwnerUniqueId() : null;
    }

    boolean canFight(Player player, Player rival) {
        return settings().pvpAreas() && Boolean.TRUE.equals(player.getWorld().getGameRuleValue(GameRules.PVP))
                && player.canSee(rival)
                && (rival.getGameMode() == GameMode.SURVIVAL || rival.getGameMode() == GameMode.ADVENTURE)
                && !areTeam(player, rival) && regions.canHarm(player, rival);
    }

    /** Whom the player helps: players who are not against them, their pets, and all creatures that are harmless. */
    boolean isFriend(Player player, LivingEntity other) {
        if (other instanceof Player friend) {
            return player.canSee(friend) && friend.getGameMode() != GameMode.SPECTATOR
                    && (areTeam(player, friend) || !fights.areFoes(player, friend));
        }
        return player.getUniqueId().equals(owner(other))
                || other instanceof Mob mob && allowed(Creatures.ALL) == Creatures.ALL && !(mob instanceof Enemy)
                && !player.equals(mob.getTarget());
    }

    /** Teams are those of the command /team. */
    private boolean areTeam(Player player, Player other) {
        if (!settings().spareTeams()) {
            return false;
        }
        Scoreboard board = plugin.getServer().getScoreboardManager().getMainScoreboard();
        Team team = board.getEntryTeam(player.getName());
        return team != null && team.equals(board.getEntryTeam(other.getName()));
    }

    /** Living entities in a sphere, nearest first. */
    static List<LivingEntity> around(Player player, Location center, double radius, Predicate<LivingEntity> filter) {
        List<Near> found = new ArrayList<>();
        for (LivingEntity entity : center.getWorld().getNearbyLivingEntities(center, radius)) {
            // Measured only once, because a farm can have hundreds of them.
            double distance = entity.getLocation().distanceSquared(center);
            if (distance <= radius * radius && !entity.equals(player) && !entity.isDead()
                    && !entity.hasMetadata("NPC") && filter.test(entity)) {
                found.add(new Near(entity, distance));
            }
        }
        found.sort(Comparator.comparingDouble(Near::distance));
        return found.stream().map(Near::entity).toList();
    }

    private record Near(LivingEntity entity, double distance) {
    }
}
