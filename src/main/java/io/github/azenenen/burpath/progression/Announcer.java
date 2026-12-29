package io.github.azenenen.burpath.progression;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.config.SoundSpec;
import io.github.azenenen.burpath.path.PathDefinition;
import java.util.List;
import java.util.function.Supplier;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

/** Texts, sounds and particles when a player chooses a Path or advances. */
public final class Announcer {

    private static final int RING_POINTS = 4;

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;

    public Announcer(JavaPlugin plugin, Supplier<Configuration> configuration) {
        this.plugin = plugin;
        this.configuration = configuration;
    }

    private void play(Player player, SoundSpec sound) {
        if (sound != null && configuration.get().settings().sounds()) {
            sound.play(player);
        }
    }

    void chosen(Player player, PathDefinition path) {
        Messages messages = configuration.get().messages();
        List<Ability> first = configuration.get().unlocked(path.id(), 0);
        if (first.isEmpty()) {
            messages.send(player, "chosen-without-ability", "path", path.displayName());
        } else {
            messages.send(player, "chosen", "path", path.displayName(), "ability", first.getFirst().name());
        }
        messages.send(player, "next-steps", "tier", 1, "level", configuration.get().tiers().tier(1).level());
        player.showTitle(Title.title(messages.text("chosen-title", "path", path.displayName()),
                messages.text("chosen-subtitle", "path", path.displayName())));
        play(player, configuration.get().settings().selectionSound());
        rise(player, path.particle(), 20, 1);
    }

    /** @param price levels that were taken, or 0 */
    void advanced(Player player, PathDefinition path, int tier, int price) {
        Configuration current = configuration.get();
        Messages messages = current.messages();
        boolean last = tier == current.tiers().maxTier();
        var title = path.title(tier).full();
        messages.send(player, "advanced", "tier", tier, "title", title);
        for (Ability ability : current.addedAt(path.id(), tier)) {
            messages.send(player, "advanced-ability", "ability", ability.name());
        }
        if (price > 0) {
            messages.send(player, "levels-taken", "levels", price);
        }
        player.showTitle(Title.title(messages.text("advanced-title", "title", title, "tier", tier),
                messages.text("advanced-subtitle", "title", title, "tier", tier)));
        play(player, last ? current.settings().finalSound() : current.settings().advancementSound());
        rise(player, path.particle(), last ? 60 : 30, last ? 2 : 1);
        if (last && current.settings().announceFinalTier()) {
            plugin.getServer().getOnlinePlayers().forEach(receiver -> messages.send(receiver, "final-announcement",
                    "player", player.getName(), "path", path.displayName(), "title", title));
        }
    }

    void levelsReturned(Player player, int levels) {
        configuration.get().messages().send(player, "levels-returned", "levels", levels);
    }

    /** Tells a player that the next Tier can be reached. */
    public void available(Player player, int tier) {
        configuration.get().messages().send(player, "available", "tier", tier);
        play(player, configuration.get().settings().availableSound());
    }

    /** Rings of particles that turn and rise around the player. */
    private void rise(Player player, Particle particle, int ticks, int rings) {
        if (particle == null || !configuration.get().settings().particles()) {
            return;
        }
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (tick >= ticks || !player.isOnline() || player.isDead()) {
                    cancel();
                    return;
                }
                double share = (double) tick / ticks;
                for (int ring = 0; ring < rings; ring++) {
                    double angle = 2 * Math.PI * (2 * share + (double) ring / rings);
                    for (int point = 0; point < RING_POINTS; point++) {
                        double turn = angle + 2 * Math.PI * point / RING_POINTS;
                        Location spot = player.getLocation().add(Math.cos(turn), 2.2 * share, Math.sin(turn));
                        player.getWorld().spawnParticle(particle, spot, 1, 0, 0, 0, 0);
                    }
                }
                tick += 2;
            }
        }.runTaskTimer(plugin, 0, 2);
    }
}
