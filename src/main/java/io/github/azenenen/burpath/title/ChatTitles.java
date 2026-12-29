package io.github.azenenen.burpath.title;

import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.path.PathDefinition;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Puts the title in front of whatever the chat format of the server is. Chat runs on other threads. */
public final class ChatTitles implements Listener {

    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;

    public ChatTitles(Supplier<Configuration> configuration, PlayerDataService data) {
        this.configuration = configuration;
        this.data = data;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Configuration current = configuration.get();
        PlayerData saved = data.get(event.getPlayer().getUniqueId()).orElse(null);
        PathDefinition path = saved == null || !saved.hasPath() ? null : current.paths().get(saved.path());
        if (path == null || !current.settings().chatPrefix()) {
            return;
        }
        PathDefinition.Title title = path.title(current.tiers().effective(saved.tier()));
        Component prefix = current.messages().text("chat-prefix", "title",
                current.settings().fullChatTitles() ? title.full() : title.brief());
        ChatRenderer format = event.renderer();
        event.renderer((source, name, message, viewer) ->
                Component.empty().append(prefix).append(format.render(source, name, message, viewer)));
    }
}
