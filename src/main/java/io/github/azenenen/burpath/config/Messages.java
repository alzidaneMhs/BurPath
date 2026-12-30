package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.util.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

/** messages.yml. Texts that are missing in the file of the server come from the one in the plugin. */
public final class Messages {

    /** Texts that have no use any more. Files that still have them are fine. */
    private static final Set<String> OLD_TEXTS = Set.of("menu.select.later-abilities", "menu.path.cooldown",
            "menu.path.interval", "menu.path.ready-in");

    private final Map<String, List<String>> texts;
    private final TagResolver prefix;

    private Messages(Map<String, List<String>> texts) {
        this.texts = texts;
        this.prefix = Placeholder.component("prefix",
                Text.MINI.deserialize(String.join("", texts.getOrDefault("prefix", List.of("")))));
    }

    static Messages read(ConfigurationSection file, ConfigurationSection included, List<Problem> problems) {
        Map<String, List<String>> texts = new HashMap<>();
        for (String key : included.getKeys(true)) {
            if (!(included.get(key) instanceof ConfigurationSection)) {
                texts.put(key, lines(included.get(key)));
            }
        }
        for (String key : file.getKeys(true)) {
            Object value = file.get(key);
            if (value instanceof ConfigurationSection || OLD_TEXTS.contains(key)) {
                continue;
            }
            if (!texts.containsKey(key)) {
                problems.add(new Problem("messages.yml", key, "is not a known text"));
            } else {
                texts.put(key, lines(value));
            }
        }
        return new Messages(texts);
    }

    private static List<String> lines(Object value) {
        return value instanceof List<?> list ? list.stream().map(String::valueOf).toList()
                : List.of(value == null ? "" : String.valueOf(value));
    }

    private List<String> raw(String key) {
        List<String> lines = texts.get(key);
        if (lines == null) {
            throw new IllegalArgumentException("There is no text " + key);
        }
        return lines;
    }

    /**
     * Fills in a text.
     *
     * @param values names and values in turn. Components are inserted as they are, everything else as plain text
     */
    public Component text(String key, Object... values) {
        return Text.MINI.deserialize(String.join("\n", raw(key)), resolver(values));
    }

    /** Like {@link #text}, with a component for every line. */
    public List<Component> lines(String key, Object... values) {
        TagResolver resolver = resolver(values);
        List<Component> lines = new ArrayList<>();
        for (String line : raw(key)) {
            lines.add(Text.MINI.deserialize(line, resolver));
        }
        return lines;
    }

    public String plain(String key) {
        return Text.plain(text(key));
    }

    public void send(CommandSender receiver, String key, Object... values) {
        // An empty text turns a message off.
        if (raw(key).stream().anyMatch(line -> !line.isBlank())) {
            lines(key, values).forEach(receiver::sendMessage);
        }
    }

    private TagResolver resolver(Object... values) {
        TagResolver.Builder resolver = TagResolver.builder().resolver(prefix);
        for (int i = 0; i < values.length; i += 2) {
            String name = (String) values[i];
            resolver.resolver(values[i + 1] instanceof ComponentLike component
                    ? Placeholder.component(name, component)
                    : Placeholder.unparsed(name, String.valueOf(values[i + 1])));
        }
        return resolver.build();
    }
}
