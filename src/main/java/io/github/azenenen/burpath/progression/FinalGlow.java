package io.github.azenenen.burpath.progression;

import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Settings;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.visual.Brush;
import io.github.azenenen.burpath.visual.Canvas;
import io.github.azenenen.burpath.visual.Stage;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/** Lights that circle around players at the last Tier. Whoever hides does not have them. */
public final class FinalGlow implements Runnable {

    /** In ticks. */
    public static final int INTERVAL = 5;
    private static final double WIDTH = 0.85;
    /** Below the eyes, so that it never gets in the way of the player. */
    private static final double MIDDLE = 0.75;
    private static final double SWING = 0.5;
    /** How far it turns in a tick. */
    private static final double SPEED = 0.11;

    private final Server server;
    private final Supplier<Configuration> configuration;
    private final ProgressionService progression;
    private final AbilityService abilities;
    private final Stage stage;

    public FinalGlow(Server server, Supplier<Configuration> configuration, ProgressionService progression,
                     AbilityService abilities) {
        this.server = server;
        this.configuration = configuration;
        this.progression = progression;
        this.abilities = abilities;
        this.stage = abilities.powers().stage();
    }

    @Override
    public void run() {
        Settings settings = configuration.get().settings();
        if (!settings.finalGlow() || !stage.isOn()) {
            return;
        }
        int last = configuration.get().tiers().maxTier();
        for (Player player : server.getOnlinePlayers()) {
            if (progression.tier(player) >= last && !isHiding(player) && progression.isOn(player)) {
                progression.path(player).map(FinalGlow::motes).filter(motes -> !motes.isEmpty())
                        .ifPresent(motes -> glow(player, motes));
            }
        }
    }

    private static List<Brush> motes(PathDefinition path) {
        return !path.look().motes().isEmpty() || path.particle() == null ? path.look().motes()
                : List.of(Brush.of(path.particle()));
    }

    private boolean isHiding(Player player) {
        return player.isDead() || player.isSneaking() || player.isInvisible() || abilities.isHidden(player)
                || player.getGameMode() == GameMode.SPECTATOR;
    }

    private void glow(Player player, List<Brush> motes) {
        Location center = player.getLocation();
        Canvas canvas = stage.canvas(center, player);
        double turn = server.getCurrentTick() * SPEED;
        for (int i = 0; i < motes.size(); i++) {
            double angle = turn + 2 * Math.PI * i / motes.size();
            canvas.dot(motes.get(i), center.getX() + Math.cos(angle) * WIDTH,
                    center.getY() + MIDDLE + Math.sin(angle * 2.3) * SWING, center.getZ() + Math.sin(angle) * WIDTH);
        }
    }
}
