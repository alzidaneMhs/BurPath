package io.github.azenenen.burpath.listener;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.ability.Fliers;
import io.github.azenenen.burpath.ability.Holds;
import io.github.azenenen.burpath.ability.Lasting;
import io.github.azenenen.burpath.ability.MagmaPath;
import io.github.azenenen.burpath.ability.Packs;
import io.github.azenenen.burpath.ability.Whirls;
import io.papermc.paper.event.entity.TameableDeathMessageEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

/** Keeps the rules of what abilities have done to the world: held players, stopped projectiles and hardened lava. */
public final class PowerListener implements Listener {

    /** Blocks per tick. Whoever falls can move a little to the side, even without moving forward. */
    private static final double DRIFT = 0.25;

    private final AbilityService abilities;
    private final Holds holds;
    private final Fliers fliers;
    private final Whirls whirls;
    private final MagmaPath magma;
    private final Packs packs;

    public PowerListener(AbilityService abilities) {
        this.abilities = abilities;
        this.holds = abilities.powers().holds();
        this.fliers = abilities.powers().fliers();
        this.whirls = abilities.powers().whirls();
        this.magma = abilities.powers().magma();
        this.packs = abilities.powers().packs();
    }

    /** Whoever is held can look around and fall, but not walk or rise. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHeldMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition() || !holds.isHeld(event.getPlayer())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (fliers.isSinking(event.getPlayer()) && to.getY() <= from.getY()
                && Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ()) < DRIFT) {
            // Putting them back every time would stop their fall, and they would hang in the air.
            return;
        }
        if (to.getX() != from.getX() || to.getZ() != from.getZ() || to.getY() > from.getY()) {
            event.setTo(new Location(from.getWorld(), from.getX(), Math.min(from.getY(), to.getY()), from.getZ(),
                    to.getYaw(), to.getPitch()));
        }
    }

    /** Nobody can ride away. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (holds.isHeld(event.getEntity()) || fliers.isSinking(event.getEntity())
                || whirls.isCarried(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    // Whoever was brought down from the air cannot fly again at once, and nobody can fly in a tornado.

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent event) {
        if (event.isGliding() && mustNotFly(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFly(PlayerToggleFlightEvent event) {
        if (event.isFlying() && mustNotFly(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRiptide(PlayerRiptideEvent event) {
        if (mustNotFly(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean mustNotFly(Entity entity) {
        return fliers.refuses(entity) || whirls.isCarried(entity);
    }

    /** They did not choose to fall. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onLanding(EntityDamageEvent event) {
        if ((event.getCause() == DamageCause.FALL || event.getCause() == DamageCause.FLY_INTO_WALL)
                && fliers.isSinking(event.getEntity())) {
            event.setCancelled(true);
        } else if (event.getCause() == DamageCause.FALL) {
            double hardest = whirls.hardestFall(event.getEntity());
            if (hardest == 0) {
                event.setCancelled(true);
            } else if (event.getDamage() > hardest) {
                event.setDamage(hardest);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (event.hasChangedBlock() && !player.isFlying() && !player.isGliding()
                && abilities.lasting(player, Lasting.LavaWalk.class).findAny().isPresent()) {
            magma.walk(player, event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSwing(PrePlayerAttackEntityEvent event) {
        if (holds.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    /** Neither with a bow, nor with an ender pearl, nor by breaking blocks. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (holds.isFrozen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectile(ProjectileHitEvent event) {
        if (event.getHitEntity() instanceof Player player
                && abilities.powers().zones().stops(event.getEntity(), player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onLoad(EntityAddToWorldEvent event) {
        holds.afterLoading(event.getEntity());
    }

    /** Also called for players. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        holds.forget(event.getEntity());
        fliers.forget(event.getEntity());
        whirls.forget(event.getEntity());
        abilities.powers().waysBack().forget(event.getEntity());
        abilities.powers().embers().forget(event.getEntity());
        abilities.powers().fights().forget(event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHelperDeath(EntityDeathEvent event) {
        if (packs.isHelper(event.getEntity())) {
            event.setDroppedExp(0);
            event.getDrops().clear();
        }
    }

    /** Minecraft would tell the player about it in the chat, as for a pet of many years. */
    @EventHandler(ignoreCancelled = true)
    public void onHelperObituary(TameableDeathMessageEvent event) {
        if (packs.isHelper(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** Minecraft sends the wolves after everybody whom the player hits. */
    @EventHandler(ignoreCancelled = true)
    public void onHelperTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && !packs.mayAttack(event.getEntity(), event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHelperBite(EntityDamageByEntityEvent event) {
        if (!packs.isHelper(event.getDamager())) {
            return;
        }
        if (!packs.mayAttack(event.getDamager(), event.getEntity())) {
            event.setCancelled(true);
        } else if (event.getEntity() instanceof Player) {
            event.setDamage(packs.bite(event.getDamager()));
        }
    }

    /** Whoever put armor or a lead on such a wolf would lose it. */
    @EventHandler(ignoreCancelled = true)
    public void onTouch(PlayerInteractEntityEvent event) {
        if (packs.isHelper(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDig(BlockDamageEvent event) {
        abilities.dig(event.getPlayer(), event.getBlock().getType());
    }

    // The magma is still lava, so nobody may take it or move it away.

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (magma.isStep(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(magma::isStep);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(magma::isStep);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        event.setCancelled(hasStep(event.getBlocks()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent event) {
        event.setCancelled(hasStep(event.getBlocks()));
    }

    private boolean hasStep(List<Block> blocks) {
        return blocks.stream().anyMatch(magma::isStep);
    }
}
