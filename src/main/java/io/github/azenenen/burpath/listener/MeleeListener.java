package io.github.azenenen.burpath.listener;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.ProgressionService;
import io.github.azenenen.burpath.util.Platform;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.bukkit.Server;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Adds the melee damage of the Tiers to what Minecraft and other plugins calculate. Damage that a plugin deals in
 * the name of a player looks just like a hit, so real swings are noted when they start, and each one counts once.
 */
public final class MeleeListener implements Listener {

    private record Swing(UUID target, int tick, float charge) {
    }

    private final Server server;
    private final Supplier<Configuration> configuration;
    private final ProgressionService progression;
    private final Platform platform;
    private final BooleanSupplier enchantmentRunning;
    private final Map<UUID, Swing> swings = new HashMap<>();

    /** @param enchantmentRunning whether BurEnchant is causing what happens right now */
    public MeleeListener(Server server, Supplier<Configuration> configuration, ProgressionService progression,
                         Platform platform, BooleanSupplier enchantmentRunning) {
        this.server = server;
        this.configuration = configuration;
        this.progression = progression;
        this.platform = platform;
        this.enchantmentRunning = enchantmentRunning;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PrePlayerAttackEntityEvent event) {
        if (event.willAttack()) {
            Player player = event.getPlayer();
            swings.put(player.getUniqueId(), new Swing(event.getAttacked().getUniqueId(), server.getCurrentTick(),
                    platform.attackCharge(player)));
        }
    }

    /** Early, so that the swing is used up before other plugins deal further damage because of it. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamageSource().getCausingEntity() instanceof Player player)
                || player.equals(event.getEntity()) || enchantmentRunning.getAsBoolean()) {
            return;
        }
        float charge = charge(event, player);
        double bonus = charge < 0 ? 0 : bonus(player, event.getEntity() instanceof Player, charge);
        if (bonus > 0) {
            event.setDamage(event.getDamage() + bonus);
        }
    }

    /** How far the hit was charged, or -1 if it gets no bonus. */
    private float charge(EntityDamageByEntityEvent event, Player player) {
        if (configuration.get().settings().meleeCauses().contains(event.getCause())
                && event.getCause() != DamageCause.ENTITY_ATTACK) {
            return 1;
        }
        if (!player.equals(event.getDamager())) {
            return -1;
        }
        if (event.getDamageSource().getDamageType() == DamageType.SPEAR) {
            // Spears hit in their own way, without the event for swings. Plugins do not use this type by accident.
            return platform.attackCharge(player);
        }
        Swing swing = swings.get(player.getUniqueId());
        if (event.getCause() != DamageCause.ENTITY_ATTACK || swing == null || swing.tick() != server.getCurrentTick()
                || !swing.target().equals(event.getEntity().getUniqueId())) {
            return -1;
        }
        swings.remove(player.getUniqueId());
        return swing.charge();
    }

    private double bonus(Player player, boolean pvp, float charge) {
        Configuration current = configuration.get();
        Settings settings = current.settings();
        PathDefinition path = progression.path(player).orElse(null);
        if (path == null || !player.hasPermission("burpath.use")
                || settings.disabledWorlds().contains(player.getWorld().getName())) {
            return 0;
        }
        // The same curve as the damage of weapons in Minecraft.
        double strength = settings.chargedMelee() ? 0.2 + 0.8 * charge * charge : 1;
        return current.tiers().rewards(progression.tier(player)).meleeDamage() * path.meleeMultiplier() * strength
                * (pvp ? settings.pvpMelee() : 1);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        swings.remove(event.getPlayer().getUniqueId());
    }
}
