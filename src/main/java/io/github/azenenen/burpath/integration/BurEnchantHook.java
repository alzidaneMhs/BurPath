package io.github.azenenen.burpath.integration;

import io.github.azenenen.burenchant.api.BurEnchantApi;
import java.util.function.BooleanSupplier;
import org.bukkit.Server;

/** Only load this class while BurEnchant runs. */
final class BurEnchantHook {

    private BurEnchantHook() {
    }

    /**
     * Finds out whether an enchantment is causing what happens right now, so that its damage does not count as a
     * hit of the player.
     *
     * @return {@code null} if the installed BurEnchant is too old or did not start
     */
    static BooleanSupplier connect(Server server) {
        BurEnchantApi api = server.getServicesManager().load(BurEnchantApi.class);
        if (api == null) {
            return null;
        }
        try {
            BurEnchantApi.class.getMethod("isActivating");
        } catch (NoSuchMethodException exception) {
            return null;
        }
        return api::isActivating;
    }
}
