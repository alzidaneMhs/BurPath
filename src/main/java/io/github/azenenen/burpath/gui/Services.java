package io.github.azenenen.burpath.gui;

import io.github.azenenen.burpath.ability.AbilityService;
import io.github.azenenen.burpath.command.AdminActions;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.integration.Integrations;
import io.github.azenenen.burpath.progression.ProgressionService;
import java.util.function.Supplier;
import org.bukkit.Server;

/** Everything the menus need. */
public record Services(Server server, Supplier<Configuration> configuration, PlayerDataService data,
                       ProgressionService progression, AbilityService abilities, Integrations integrations,
                       AdminActions admin) {
}
