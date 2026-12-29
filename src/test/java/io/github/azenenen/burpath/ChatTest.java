package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.Set;
import net.kyori.adventure.chat.SignedMessage;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

class ChatTest extends PluginTestBase {

    /** Chat with the format of another plugin. */
    private String say(String message) {
        ChatRenderer other = (source, name, text, viewer) ->
                Component.text("[VIP] ").append(name).append(Component.text(": ")).append(text);
        Component text = Component.text(message);
        AsyncChatEvent event = new AsyncChatEvent(false, player, Set.of(player), other, text, text,
                SignedMessage.system(message, text));
        event.callEvent();
        return plain(event.renderer().render(player, player.displayName(), event.message(), player));
    }

    @Test
    void theTitleComesFirstAndTheRestStays() throws Exception {
        assertEquals("[VIP] Tester: hello", say("hello"));
        give(player, "sun", 4);
        assertEquals("[Solar Beyonder] [VIP] Tester: hello", say("hello"));
        give(player, "sun", 5);
        assertEquals("[Eternal Beyonder] [VIP] Tester: hello", say("hello"));
        configure("config.yml", "chat-style: short", "chat-style: full");
        assertEquals("[Eternal Solar Beyonder] [VIP] Tester: hello", say("hello"));
        configure("config.yml", "chat-prefix: true", "chat-prefix: false");
        assertEquals("[VIP] Tester: hello", say("hello"));
    }

    @Test
    void playersCannotUseTagsInChat() {
        give(player, "sun", 1);
        assertEquals("[Sun Initiate] [VIP] Tester: <red>hello", say("<red>hello"));
    }
}
