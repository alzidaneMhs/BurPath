package io.github.azenenen.burpath.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

/**
 * One section of a configuration file. Reading a wrong value notes a problem with its exact place and returns
 * the default, so that all mistakes are found at once.
 */
public final class Node {

    private static final Pattern DURATION = Pattern.compile("(\\d+(?:\\.\\d+)?)(t|s|m|h)");

    private final ConfigurationSection section;
    private final String file;
    private final String path;
    private final List<Problem> problems;
    private final Set<String> read = new HashSet<>();

    Node(ConfigurationSection section, String file, String path, List<Problem> problems) {
        this.section = section;
        this.file = file;
        this.path = path;
        this.problems = problems;
    }

    public void problem(String key, String message) {
        problems.add(new Problem(file, join(key), message));
    }

    private String join(String key) {
        return path.isEmpty() || key.isEmpty() ? path + key : path + "." + key;
    }

    private Object raw(String key) {
        read.add(key);
        return section.get(key);
    }

    public boolean has(String key) {
        return raw(key) != null;
    }

    /** The names in this section, without those that only exist in the defaults. */
    public Set<String> keys() {
        return section.getKeys(false);
    }

    /** The section below this one. It is empty if it does not exist. */
    public Node child(String key) {
        Object value = raw(key);
        ConfigurationSection below = value instanceof ConfigurationSection ? section.getConfigurationSection(key) : null;
        if (value != null && below == null) {
            problem(key, "must be a section with settings below it");
        }
        return new Node(below == null ? new MemoryConfiguration() : below, file, join(key), problems);
    }

    /** The sections in a list. */
    public List<Node> children(String key) {
        Object value = raw(key);
        List<Node> nodes = new ArrayList<>();
        if (value == null) {
            return nodes;
        }
        if (!(value instanceof List<?> list)) {
            problem(key, "must be a list");
            return nodes;
        }
        for (int i = 0; i < list.size(); i++) {
            String name = key + "[" + (i + 1) + "]";
            if (list.get(i) instanceof Map<?, ?> map) {
                nodes.add(new Node(new MemoryConfiguration().createSection("entry", map), file, join(name), problems));
            } else {
                problem(name, "must have settings such as \"type: ...\"");
            }
        }
        return nodes;
    }

    public String text(String key, String fallback) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof ConfigurationSection || value instanceof List<?>) {
            problem(key, "must be a text");
            return fallback;
        }
        return value.toString();
    }

    public String requiredText(String key) {
        String value = text(key, "");
        if (value.isBlank()) {
            problem(key, "is missing");
        }
        return value;
    }

    public List<String> texts(String key) {
        Object value = raw(key);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        problem(key, "must be a list, for example [a, b]");
        return List.of();
    }

    public boolean flag(String key, boolean fallback) {
        Object value = raw(key);
        if (value == null || value instanceof Boolean) {
            return value == null ? fallback : (Boolean) value;
        }
        problem(key, "must be true or false");
        return fallback;
    }

    public double number(String key, double fallback, double min, double max) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Number number && number.doubleValue() >= min && number.doubleValue() <= max) {
            return number.doubleValue();
        }
        problem(key, "must be a number from " + trim(min) + " to " + trim(max));
        return fallback;
    }

    public double requiredNumber(String key, double min, double max) {
        if (!has(key)) {
            problem(key, "is missing");
        }
        return number(key, Math.clamp(0, min, max), min, max);
    }

    public int whole(String key, int fallback, int min, int max) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        if (value instanceof Integer number && number >= min && number <= max) {
            return number;
        }
        problem(key, "must be a whole number from " + min + " to " + max);
        return fallback;
    }

    private static String trim(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    /** A duration such as 10s in ticks. */
    public int ticks(String key, int fallback) {
        Object value = raw(key);
        if (value == null) {
            return fallback;
        }
        Matcher matcher = DURATION.matcher(value.toString().toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            problem(key, "must be a duration such as 10s, 2m or 1h");
            return fallback;
        }
        int unit = switch (matcher.group(2)) {
            case "t" -> 1;
            case "s" -> 20;
            case "m" -> 20 * 60;
            default -> 20 * 60 * 60;
        };
        return (int) Math.min(Integer.MAX_VALUE, Math.round(Double.parseDouble(matcher.group(1)) * unit));
    }

    /** One of the values of an enum, written in small letters with hyphens or as in Java. */
    public <E extends Enum<E>> E option(String key, Class<E> type, E fallback) {
        String value = text(key, null);
        if (value == null) {
            return fallback;
        }
        E found = option(type, value);
        if (found == null) {
            problem(key, "must be one of " + options(type));
            return fallback;
        }
        return found;
    }

    /** Every entry of a list as value of an enum. */
    public <E extends Enum<E>> Set<E> options(String key, Class<E> type) {
        return each(key, value -> option(type, value), "one of " + options(type));
    }

    private static <E extends Enum<E>> E option(Class<E> type, String value) {
        String name = value.replace('-', '_').toUpperCase(Locale.ROOT);
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(name)) {
                return constant;
            }
        }
        return null;
    }

    private static <E extends Enum<E>> String options(Class<E> type) {
        List<String> names = new ArrayList<>();
        for (E constant : type.getEnumConstants()) {
            names.add(constant.name().toLowerCase(Locale.ROOT).replace('_', '-'));
        }
        return String.join(", ", names);
    }

    /**
     * Looks up a text.
     *
     * @param search returns {@code null} if there is no such thing
     * @param kind   what it should have been, for example "an item"
     */
    public <T> T find(String key, Function<String, T> search, String kind) {
        String value = requiredText(key);
        T found = value.isBlank() ? null : search.apply(value);
        if (found == null && !value.isBlank()) {
            problem(key, "\"" + value + "\" is not " + kind);
        }
        return found;
    }

    /** Looks up every entry of a list. */
    public <T> Set<T> each(String key, Function<String, T> search, String kind) {
        return eachGroup(key, value -> {
            T found = search.apply(value);
            return found == null ? null : Set.of(found);
        }, kind);
    }

    /** Looks up every entry of a list, where one entry can stand for several things. */
    public <T> Set<T> eachGroup(String key, Function<String, Set<T>> search, String kind) {
        Set<T> all = new HashSet<>();
        for (String value : texts(key)) {
            Set<T> found = search.apply(value);
            if (found == null) {
                problem(key, "\"" + value + "\" is not " + kind);
            } else {
                all.addAll(found);
            }
        }
        return Set.copyOf(all);
    }

    /** Reports settings that nothing has asked for, which are mostly typing mistakes. */
    public void reportUnknown() {
        for (String key : keys()) {
            if (!read.contains(key)) {
                problem(key, "is not a known setting");
            }
        }
    }
}
