package io.github.azenenen.burpath.listener;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.ability.EffectKeeper;
import io.github.azenenen.burpath.ability.Lasting;
import io.github.azenenen.burpath.ability.Powers;
import io.github.azenenen.burpath.ability.Trigger;
import io.papermc.paper.event.player.PlayerItemCooldownEvent;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

/** Turns what happens on the server into abilities. */
public final class AbilityListener implements Listener {

    /** The cooldown of ender pearls in Minecraft. Longer ones come from other plugins, for example in combat. */
    private static final int PEARL_COOLDOWN = 20;

    private final JavaPlugin plugin;
    private final AbilityService abilities;

    public AbilityListener(JavaPlugin plugin, AbilityService abilities) {
        this.plugin = plugin;
        this.abilities = abilities;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getDamageSource().getCausingEntity() instanceof Player attacker
                && !attacker.equals(event.getEntity())) {
            double dealt = abilities.damageDealt(attacker, event.getEntity());
            if (dealt != 1) {
                event.setDamage(event.getDamage() * dealt);
            }
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        double left = abilities.damageLeft(player, event.getDamageSource());
        if (left <= 0 || event.getDamageSource().getDamageType() == DamageType.OUT_OF_WORLD
                && abilities.trigger(player, Trigger.VOID, null)) {
            event.setCancelled(true);
        } else if (left < 1) {
            event.setDamage(event.getDamage() * left);
        }
    }

    /** Late, when it is clear how much it hurts, but before Minecraft looks for a Totem of Undying. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLastChance(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        DamageType type = event.getDamageSource().getDamageType();
        Entity attacker = event.getDamageSource().getCausingEntity();
        Entity direct = event.getDamageSource().getDirectEntity();
        boolean blow = !abilities.powers().isStriking() && attacker instanceof LivingEntity
                && !attacker.equals(player);
        if (blow && (abilities.reactsTo(player, Trigger.BLOW) || abilities.reactsTo(player, Trigger.FATAL))) {
            // The Path has to be awake before it can answer, and nobody hears of a blow that does not land.
            abilities.powers().fights().note((LivingEntity) attacker, player);
        }
        if (blow && loss(event) > 0 && (attacker.equals(direct) || direct instanceof Projectile)
                && !abilities.powers().holds().isHeld(player) && abilities.reactsTo(player, Trigger.BLOW)
                && abilities.trigger(player, Trigger.BLOW, attacker)) {
            event.setCancelled(true);
            return;
        }
        // What golden hearts take is not part of the final damage any more.
        if (event.getFinalDamage() >= player.getHealth()
                && type != DamageType.OUT_OF_WORLD && type != DamageType.GENERIC_KILL
                && abilities.reactsTo(player, Trigger.FATAL)
                && abilities.trigger(player, Trigger.FATAL, attacker)) {
            event.setCancelled(true);
        }
    }

    /** What a player loses from it, golden hearts as well. A blow that a shield stops costs nothing. */
    @SuppressWarnings("deprecation")
    private static double loss(EntityDamageEvent event) {
        return event.getFinalDamage() - (event.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION)
                ? event.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION) : 0);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterDamage(EntityDamageEvent event) {
        Entity attacker = event.getDamageSource().getCausingEntity();
        // Abilities that work on their own must not keep a fight going that is over.
        boolean blow = !abilities.powers().isStriking();
        if (blow && attacker instanceof LivingEntity one && event.getEntity() instanceof LivingEntity other) {
            abilities.powers().fights().note(one, other);
        }
        if (blow && attacker instanceof Player player && !attacker.equals(event.getEntity())
                && (event.getEntity() instanceof Mob || event.getEntity() instanceof Player)) {
            LivingEntity victim = (LivingEntity) event.getEntity();
            abilities.drain(player, Math.min(event.getFinalDamage(), victim.getHealth()));
            // They turn around when they feel it, so it has to be known now who looks where.
            boolean unseen = abilities.reactsTo(player, Trigger.BACKSTAB) && Powers.isBehind(player, victim);
            if (unseen || abilities.reactsTo(player, Trigger.HIT)) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    abilities.trigger(player, Trigger.HIT, victim);
                    if (unseen) {
                        abilities.trigger(player, Trigger.BACKSTAB, victim);
                    }
                });
            }
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        abilities.markCombat(player);
        boolean attacked = attacker instanceof LivingEntity && !attacker.equals(player);
        if (attacker instanceof LivingEntity hitter && attacked && blow
                && attacker.equals(event.getDamageSource().getDirectEntity())) {
            plugin.getServer().getScheduler().runTask(plugin, () -> abilities.powers().strikeBack(player, hitter));
        }
        if (abilities.reactsTo(player, Trigger.DAMAGED) || attacked && abilities.reactsTo(player, Trigger.ATTACKED)) {
            // The health changes only after this event. Whoever dies from the hit is not saved by an ability.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                abilities.trigger(player, Trigger.DAMAGED, attacker);
                if (attacked) {
                    abilities.trigger(player, Trigger.ATTACKED, attacker);
                }
            });
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onNotice(EntityTargetLivingEntityEvent event) {
        // Only creatures that notice somebody on their own. One that was hit knows who did it.
        if (event.getReason() != TargetReason.CLOSEST_PLAYER || !(event.getTarget() instanceof Player player)
                || !(event.getEntity() instanceof LivingEntity creature)) {
            return;
        }
        double stealth = abilities.lasting(player, Lasting.Stealth.class).mapToDouble(Lasting.Stealth::amount).max()
                .orElse(0);
        AttributeInstance range = creature.getAttribute(Attribute.FOLLOW_RANGE);
        double noticed = range == null ? Double.MAX_VALUE : range.getValue() * (1 - stealth);
        if (abilities.isHidden(player)
                || stealth > 0 && creature.getLocation().distance(player.getLocation()) > noticed) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterNotice(EntityTargetLivingEntityEvent event) {
        // A cow that follows somebody with wheat in their hand does not hunt them.
        if (event.getTarget() instanceof Player player && event.getEntity() instanceof Mob mob
                && event.getReason() != TargetReason.TEMPT && !player.equals(mob.getTarget())
                && abilities.reactsTo(player, Trigger.TARGETED)) {
            abilities.trigger(player, Trigger.TARGETED, event.getEntity());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSprint(PlayerToggleSprintEvent event) {
        if (event.isSprinting() && abilities.reactsTo(event.getPlayer(), Trigger.SPRINT)) {
            abilities.trigger(event.getPlayer(), Trigger.SPRINT, null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onKey(PlayerSwapHandItemsEvent event) {
        if (event.getPlayer().isSneaking() && abilities.activate(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        // Effects given by plugins, among them the shortened one from here, are what somebody wanted them to be.
        if (!(event.getEntity() instanceof Player player) || effect == null || effect.isInfinite()
                || event.getCause() == EntityPotionEffectEvent.Cause.PLUGIN
                || event.getCause() == EntityPotionEffectEvent.Cause.COMMAND) {
            return;
        }
        double resistance = abilities.lasting(player, Lasting.PotionResistance.class)
                .filter(entry -> entry.types().contains(effect.getType()))
                .mapToDouble(Lasting.PotionResistance::amount).max().orElse(0);
        if (resistance > 0) {
            event.setCancelled(true);
            int duration = (int) (effect.getDuration() * (1 - resistance));
            if (duration > 0) {
                player.addPotionEffect(effect.withDuration(duration));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void afterPotion(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player) {
            abilities.potionChanged(player, event.getModifiedType());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExhaustion(EntityExhaustionEvent event) {
        if (event.getEntity() instanceof Player player) {
            double saved = abilities.lasting(player, Lasting.HungerReduction.class)
                    .mapToDouble(Lasting.HungerReduction::amount).max().orElse(0);
            if (saved > 0) {
                event.setExhaustion((float) (event.getExhaustion() * (1 - saved)));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHeal(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && event.getRegainReason() == RegainReason.SATIATED) {
            double more = abilities.lasting(player, Lasting.Regeneration.class)
                    .mapToDouble(Lasting.Regeneration::amount).max().orElse(0);
            if (more > 0) {
                event.setAmount(event.getAmount() * (1 + more));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPearl(PlayerItemCooldownEvent event) {
        if (event.getType() == Material.ENDER_PEARL && event.getCooldown() <= PEARL_COOLDOWN) {
            double saved = abilities.lasting(event.getPlayer(), Lasting.PearlCooldown.class)
                    .mapToDouble(Lasting.PearlCooldown::amount).max().orElse(0);
            if (saved > 0) {
                event.setCooldown((int) Math.round(event.getCooldown() * (1 - saved)));
            }
        }
    }

    /** An ability that teleports is an ender pearl for the server, so that other plugins can forbid it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getCause() == TeleportCause.ENDER_PEARL || event.getCause() == TeleportCause.CONSUMABLE_EFFECT) {
            abilities.teleported(event.getPlayer());
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        // None of them means anything in another world.
        abilities.powers().fliers().forget(event.getPlayer());
        abilities.powers().whirls().forget(event.getPlayer());
        abilities.powers().waysBack().forget(event.getPlayer());
        abilities.refresh(event.getPlayer());
    }

    /** Minecraft gives a new body without our effects, both after dying and after leaving the End. */
    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        abilities.refresh(player);
        if (event.getRespawnReason() == RespawnReason.DEATH && !player.isDead()) {
            // Respawning with full health is normal, and full includes the bonus.
            player.setHealth(EffectKeeper.maxHealth(player));
        }
    }
}
