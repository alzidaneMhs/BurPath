package io.github.azenenen.burpath.integration;

import io.github.azenenen.burcore.api.BurCoreApi;
import io.github.azenenen.burcore.api.BurKeys;
import io.github.azenenen.burcore.api.damage.DamageContext;
import io.github.azenenen.burcore.api.damage.DamageContributor;
import io.github.azenenen.burcore.api.damage.DamageDetails;
import io.github.azenenen.burcore.api.damage.DamageModifier;
import io.github.azenenen.burcore.api.damage.DamageScene;
import io.github.azenenen.burcore.api.damage.DamageStage;
import io.github.azenenen.burcore.api.version.ApiVersion;
import io.github.azenenen.burpath.api.BurPathApi;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.ObjIntConsumer;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * Tells other plugins through BurCore which Paths take part in a hit. BurPath itself changes the damage as it does without
 * BurCore. Only load this class while BurCore runs.
 */
final class BurCoreHook implements DamageContributor {

    /** The version of the package {@code api}. Raise it when something is added there. */
    private static final ApiVersion API_VERSION = ApiVersion.parse("1.0.0");

    private final ProgressionService progression;

    private BurCoreHook(ProgressionService progression) {
        this.progression = progression;
    }

    /**
     * Connects the plugins. {@link BurPathApi} has to be registered already.
     *
     * @return {@code false} if the installed BurCore does not fit
     */
    static boolean connect(Plugin plugin, ProgressionService progression) {
        BurCoreApi core = plugin.getServer().getServicesManager().load(BurCoreApi.class);
        ApiVersion builtAgainst = ApiVersion.parse(BurCoreApi.API_VERSION);
        if (core == null || !core.version().supports(builtAgainst)) {
            return false;
        }
        core.integrations().announce(plugin, BurPathApi.class, API_VERSION, builtAgainst);
        core.damage().register(plugin, new BurCoreHook(progression));
        return true;
    }

    @Override
    public DamageStage stage() {
        return DamageStage.PLAYER;
    }

    @Override
    public void describe(DamageScene scene, DamageDetails details) {
        name(scene.attacker(), details::path);
        name(Optional.of(scene.victim()), details::victimPath);
    }

    /** Leaves out Paths that do nothing at the moment, for example in a disabled world. */
    private void name(Optional<Entity> who, ObjIntConsumer<NamespacedKey> as) {
        if (who.orElse(null) instanceof Player player && progression.isOn(player)) {
            progression.path(player).ifPresent(path ->
                    as.accept(BurKeys.of("burpath", path.id()), progression.tier(player)));
        }
    }

    @Override
    public Collection<DamageModifier> modifiers(DamageScene scene, DamageContext context) {
        return List.of();
    }
}
