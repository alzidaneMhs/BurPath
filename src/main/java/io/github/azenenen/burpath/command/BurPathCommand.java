package io.github.azenenen.burpath.command;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.gui.Menus;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.progression.Experience;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** {@code /burpath}, alias {@code /bp}. */
public final class BurPathCommand implements TabExecutor {

    private static final int CONFIRM_TICKS = 30 * 20;
    private static final int SHOWN_AT_TOP = 10;
    private static final int HIGHEST_LEVEL = 1_000_000;

    private record Sub(String name, String arguments, String permission, boolean playersOnly) {
    }

    private record Reset(UUID target, int tick) {
    }

    private static final List<Sub> PLAYER = List.of(
            new Sub("choose", "", "burpath.use", true),
            new Sub("profile", "[player]", "burpath.profile", false),
            new Sub("abilities", "", "burpath.profile", true),
            new Sub("progress", "", "burpath.use", true),
            new Sub("top", "", "burpath.top", false),
            new Sub("guide", "", "burpath.use", true),
            new Sub("help", "", "burpath.use", false));
    private static final List<Sub> ADMIN = List.of(
            new Sub("setpath", "<player> <path>", "burpath.admin.setpath", false),
            new Sub("settier", "<player> <tier>", "burpath.admin.settier", false),
            new Sub("setlevel", "<player> <level>", "burpath.admin.setlevel", false),
            new Sub("setquest", "<player> <done>", "burpath.admin.setquest", false),
            new Sub("reset", "<player>", "burpath.admin.reset", false),
            new Sub("disable", "<ability>", "burpath.admin.abilities", false),
            new Sub("enable", "<ability>", "burpath.admin.abilities", false),
            new Sub("reload", "", "burpath.admin.reload", false));

    private final Server server;
    private final Supplier<Configuration> configuration;
    private final PlayerDataService data;
    private final Menus menus;
    private final AdminActions admin;
    /** Resets that wait for a confirmation, by the name of who asked. */
    private final Map<String, Reset> resets = new HashMap<>();

    public BurPathCommand(Server server, Supplier<Configuration> configuration, PlayerDataService data, Menus menus,
                          AdminActions admin) {
        this.server = server;
        this.configuration = configuration;
        this.data = data;
        this.menus = menus;
        this.admin = admin;
    }

    private void send(CommandSender sender, String message, Object... values) {
        configuration.get().messages().send(sender, message, values);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                if (allowed(sender, "burpath.use")) {
                    menus.main(player);
                }
            } else {
                help(sender, label);
            }
            return true;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (name.equals("admin")) {
            admin(sender, label, args);
            return true;
        }
        Sub sub = find(PLAYER, name);
        if (sub == null) {
            send(sender, "command.unknown", "label", label);
        } else if (allowed(sender, sub.permission())) {
            if (sub.playersOnly() && !(sender instanceof Player)) {
                send(sender, "command.players-only");
                return true;
            }
            switch (sub.name()) {
                case "choose" -> menus.select((Player) sender);
                case "abilities" -> menus.abilities((Player) sender);
                case "progress" -> menus.progress((Player) sender);
                case "top" -> top(sender);
                case "guide" -> menus.guide((Player) sender);
                case "profile" -> profile(sender, label, sub, args);
                default -> help(sender, label);
            }
        }
        return true;
    }

    private static Sub find(List<Sub> subs, String name) {
        return subs.stream().filter(sub -> sub.name().equals(name)).findFirst().orElse(null);
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        send(sender, "command.no-permission");
        return false;
    }

    private static String usage(String label, boolean admin, Sub sub) {
        return "/" + label + (admin ? " admin " : " ") + sub.name()
                + (sub.arguments().isEmpty() ? "" : " " + sub.arguments());
    }

    private void help(CommandSender sender, String label) {
        send(sender, "command.help-header");
        if (sender.hasPermission("burpath.use")) {
            helpEntry(sender, "/" + label, "menu");
        }
        PLAYER.stream().filter(sub -> sender.hasPermission(sub.permission()))
                .forEach(sub -> helpEntry(sender, usage(label, false, sub), sub.name()));
        if (sender.hasPermission("burpath.admin")) {
            helpEntry(sender, "/" + label + " admin", "admin");
        }
        ADMIN.stream().filter(sub -> sender.hasPermission(sub.permission()))
                .forEach(sub -> helpEntry(sender, usage(label, true, sub), sub.name()));
    }

    private void helpEntry(CommandSender sender, String usage, String name) {
        send(sender, "command.help-entry", "usage", usage, "description",
                configuration.get().messages().text("command.help." + name));
    }

    /** Finds somebody who has been on the server, without asking Mojang. */
    private void withTarget(CommandSender sender, String name, Consumer<OfflinePlayer> action) {
        Player online = server.getPlayerExact(name);
        OfflinePlayer target = online != null ? online : server.getOfflinePlayerIfCached(name);
        if (target == null) {
            send(sender, "command.unknown-player", "player", name);
        } else {
            action.accept(target);
        }
    }

    private static String name(OfflinePlayer player) {
        return player.getName() == null ? player.getUniqueId().toString() : player.getName();
    }

    private void profile(CommandSender sender, String label, Sub sub, String[] args) {
        if (args.length > 2 || args.length == 1 && !(sender instanceof Player)) {
            send(sender, "command.usage", "usage", usage(label, false, sub));
        } else if (args.length == 1 || args[1].equalsIgnoreCase(sender.getName())) {
            menus.main((Player) sender);
        } else if (allowed(sender, "burpath.profile.others")) {
            withTarget(sender, args[1], target -> data.load(target.getUniqueId()).whenComplete((saved, error) -> {
                if (error != null) {
                    send(sender, "result.not-loaded");
                } else {
                    show(sender, target, saved);
                }
            }));
        }
    }

    private void show(CommandSender sender, OfflinePlayer target, PlayerData saved) {
        if (!saved.hasPath()) {
            send(sender, "command.profile-none", "player", name(target));
            return;
        }
        if (sender instanceof Player player) {
            menus.profile(player, target, name(target), saved);
            return;
        }
        PathDefinition path = configuration.get().paths().get(saved.path());
        send(sender, "command.profile", "player", name(target), "tier", saved.tier(), "path",
                path == null ? Component.text(saved.path()) : path.displayName(), "title", path == null ? "-"
                        : path.title(configuration.get().tiers().effective(saved.tier())).full());
    }

    /** Lists who got furthest. */
    private void top(CommandSender sender) {
        data.top(SHOWN_AT_TOP).whenComplete((players, error) -> {
            if (error != null) {
                send(sender, "result.not-loaded");
                return;
            }
            send(sender, players.isEmpty() ? "command.top-none" : "command.top-header");
            for (int i = 0; i < players.size(); i++) {
                sender.sendMessage(topEntry(i + 1, players.get(i)));
            }
        });
    }

    private Component topEntry(int rank, PlayerData saved) {
        Configuration current = configuration.get();
        PathDefinition path = current.paths().get(saved.path());
        int tier = current.tiers().effective(saved.tier());
        String name = name(server.getOfflinePlayer(saved.id()));
        return current.messages().text("command.top-entry", "rank", rank, "player", name, "path",
                path == null ? Component.text(saved.path()) : path.displayName(), "tier", tier)
                .hoverEvent(current.messages().text("command.top-details", "level", Experience.level(saved.points()),
                        "title", path == null ? "-" : path.title(tier).full()))
                .clickEvent(ClickEvent.runCommand("/burpath profile " + name));
    }

    private void admin(CommandSender sender, String label, String[] args) {
        if (args.length == 1) {
            if (!allowed(sender, "burpath.admin")) {
                return;
            }
            if (sender instanceof Player player) {
                menus.admin(player);
            } else {
                help(sender, label);
            }
            return;
        }
        Sub sub = find(ADMIN, args[1].toLowerCase(Locale.ROOT));
        if (sub == null) {
            send(sender, "command.unknown", "label", label);
            return;
        }
        if (!allowed(sender, sub.permission())) {
            return;
        }
        String[] rest = Arrays.copyOfRange(args, 2, args.length);
        int needed = sub.arguments().isEmpty() ? 0 : sub.arguments().split(" ").length;
        boolean confirmed = sub.name().equals("reset") && rest.length == 2 && rest[1].equalsIgnoreCase("confirm");
        if (rest.length != needed && !confirmed) {
            send(sender, "command.usage", "usage", usage(label, true, sub));
            return;
        }
        switch (sub.name()) {
            case "setpath" -> setPath(sender, rest[0], rest[1]);
            case "settier" -> number(sender, rest[1], configuration.get().tiers().maxTier(), "command.invalid-tier")
                    .ifPresent(tier -> withTarget(sender, rest[0], target -> admin.setTier(sender,
                            target.getUniqueId(), name(target), tier)));
            case "setlevel" -> number(sender, rest[1], HIGHEST_LEVEL, "command.invalid-number")
                    .ifPresent(level -> withTarget(sender, rest[0], target -> admin.setLevel(sender,
                            target.getUniqueId(), name(target), level)));
            case "setquest" -> number(sender, rest[1], HIGHEST_LEVEL, "command.invalid-number")
                    .ifPresent(done -> withTarget(sender, rest[0], target -> admin.setQuest(sender,
                            target.getUniqueId(), name(target), done)));
            case "reset" -> withTarget(sender, rest[0], target -> reset(sender, label, target, confirmed));
            case "disable" -> setAbility(sender, rest[0], false);
            case "enable" -> setAbility(sender, rest[0], true);
            default -> admin.reload(sender);
        }
    }

    private void setPath(CommandSender sender, String player, String id) {
        PathDefinition path = configuration.get().paths().get(id.toLowerCase(Locale.ROOT));
        if (path == null) {
            send(sender, "command.unknown-path", "path", id, "paths",
                    String.join(", ", configuration.get().paths().keySet()));
        } else {
            withTarget(sender, player, target -> admin.setPath(sender, target.getUniqueId(), name(target), path));
        }
    }

    /** A number from 0 to a highest one. For anything else the sender is told what is possible. */
    private OptionalInt number(CommandSender sender, String text, int max, String message) {
        try {
            int number = Integer.parseInt(text);
            if (number >= 0 && number <= max) {
                return OptionalInt.of(number);
            }
        } catch (NumberFormatException exception) {
            // Explained below.
        }
        send(sender, message, "max", max);
        return OptionalInt.empty();
    }

    private void reset(CommandSender sender, String label, OfflinePlayer target, boolean confirmed) {
        Reset asked = resets.remove(sender.getName());
        int now = server.getCurrentTick();
        if (confirmed && asked != null && asked.target().equals(target.getUniqueId())
                && now - asked.tick() <= CONFIRM_TICKS) {
            admin.reset(sender, target.getUniqueId(), name(target));
        } else {
            resets.put(sender.getName(), new Reset(target.getUniqueId(), now));
            String command = "/" + label + " admin reset " + name(target) + " confirm";
            send(sender, "admin.reset-confirm", "player", name(target), "command", command);
        }
    }

    private void setAbility(CommandSender sender, String id, boolean on) {
        Ability ability = configuration.get().abilities().get(id.toLowerCase(Locale.ROOT));
        if (ability == null) {
            send(sender, "command.unknown-ability", "ability", id);
        } else {
            admin.setAbility(sender, ability, on);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions(sender, args).filter(text -> text.toLowerCase(Locale.ROOT).startsWith(typed)).sorted()
                .toList();
    }

    private Stream<String> suggestions(CommandSender sender, String[] args) {
        if (args.length == 1) {
            boolean anyAdmin = sender.hasPermission("burpath.admin")
                    || ADMIN.stream().anyMatch(sub -> sender.hasPermission(sub.permission()));
            return Stream.concat(names(sender, PLAYER), anyAdmin ? Stream.of("admin") : Stream.empty());
        }
        if (args[0].equalsIgnoreCase("profile") && args.length == 2
                && sender.hasPermission("burpath.profile.others")) {
            return players(sender);
        }
        if (!args[0].equalsIgnoreCase("admin")) {
            return Stream.empty();
        }
        if (args.length == 2) {
            return names(sender, ADMIN);
        }
        Sub sub = find(ADMIN, args[1].toLowerCase(Locale.ROOT));
        if (sub == null || !sender.hasPermission(sub.permission())) {
            return Stream.empty();
        }
        Configuration current = configuration.get();
        return switch (sub.name() + args.length) {
            case "setpath3", "settier3", "setlevel3", "setquest3", "reset3" -> players(sender);
            case "setpath4" -> current.paths().keySet().stream();
            case "settier4" -> IntStream.rangeClosed(0, current.tiers().maxTier()).mapToObj(String::valueOf);
            case "disable3" -> current.abilities().values().stream().filter(current::isOn).map(Ability::id);
            case "enable3" -> current.abilities().values().stream().filter(ability -> !current.isOn(ability))
                    .map(Ability::id);
            default -> Stream.empty();
        };
    }

    private static Stream<String> names(CommandSender sender, List<Sub> subs) {
        return subs.stream().filter(sub -> sender.hasPermission(sub.permission())).map(Sub::name);
    }

    private Stream<String> players(CommandSender sender) {
        return server.getOnlinePlayers().stream()
                .filter(online -> !(sender instanceof Player player) || player.canSee(online)).map(Player::getName);
    }
}
