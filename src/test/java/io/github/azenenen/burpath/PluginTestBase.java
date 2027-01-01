package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.base.Function;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.data.PlayerData;
import io.github.azenenen.burpath.data.PlayerDataService;
import io.github.azenenen.burpath.progression.Experience;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.simulate.entity.PlayerSimulation;

/** Starts the whole plugin, with its real files and a real database, on a simulated server. */
public abstract class PluginTestBase {

    protected ServerMock server;
    protected TestPlugin plugin;
    protected PlayerMock player;
    protected final List<String> warnings = new ArrayList<>();
    protected final List<String> errors = new ArrayList<>();

    @BeforeEach
    void startServer() {
        server = MockBukkit.mock();
        World world = server.addSimpleWorld("world");
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                world.loadChunk(x, z);
            }
        }
        beforeLoad();
        plugin = MockBukkit.loadWith(TestPlugin.class, new File("build/resources/main/plugin.yml"));
        // A server does this itself.
        plugin.getPluginMeta().getPermissions().forEach(permission -> {
            if (server.getPluginManager().getPermission(permission.getName()) == null) {
                server.getPluginManager().addPermission(permission);
            }
        });
        plugin.getLogger().addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel() == Level.SEVERE) {
                    errors.add(record.getMessage());
                    if (record.getThrown() != null) {
                        // The reason would be lost otherwise.
                        record.getThrown().printStackTrace();
                    }
                } else if (record.getLevel() == Level.WARNING) {
                    warnings.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        player = join("Tester");
    }

    /** Lets a test load other plugins first. */
    protected void beforeLoad() {
    }

    /** Tests that cause errors on purpose clear the list. */
    @AfterEach
    void nothingFailedSilently() {
        assertEquals(List.of(), errors);
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    protected PlayerMock join(String name) {
        PlayerMock joined = new TestPlayer(server, name);
        server.addPlayer(joined);
        settle();
        return joined;
    }

    protected void leave(PlayerMock leaving) {
        leaving.disconnect();
        settle();
    }

    protected void rejoin(PlayerMock returning) {
        returning.reconnect();
        settle();
    }

    /**
     * Waits until the storage has done everything it was asked so far, and delivers the results. The waiting itself
     * takes no game time, so that delays do not end early.
     */
    protected void settle() {
        plugin.storageReached = new CompletableFuture<>();
        plugin.data().history(UUID.randomUUID(), TestPlugin.REACH_ONLY);
        plugin.storageReached.orTimeout(10, TimeUnit.SECONDS).join();
        server.getScheduler().performOneTick();
    }

    protected void ticks(int ticks) {
        server.getScheduler().performTicks(ticks);
    }

    protected PlayerDataService service() {
        return plugin.data();
    }

    protected Configuration configuration() {
        return plugin.configuration().get();
    }

    protected PlayerData data(Player of) {
        return plugin.data().get(of.getUniqueId()).orElseThrow();
    }

    /** Sets Path and Tier like an administrator does. */
    protected void give(Player to, String path, int tier) {
        console("burpath admin setpath " + to.getName() + " " + path);
        settle();
        console("burpath admin settier " + to.getName() + " " + tier);
        settle();
        assertEquals(path, data(to).path());
        assertEquals(tier, data(to).tier());
    }

    /** Counts the green levels of Minecraft, as earlier versions did, and has no quests. */
    protected void useMinecraftLevels() throws IOException {
        configure("tiers.yml", "level-source: path", "level-source: minecraft");
        configure("tiers.yml", "quests: true", "quests: false");
    }

    protected void pathLevel(Player of, int level) {
        console("burpath admin setlevel " + of.getName() + " " + level);
        settle();
        assertEquals(level, Experience.level(data(of).points()));
    }

    /** Gives a player everything that the next Tier needs, like an administrator does. */
    protected void prepare(Player of) {
        int next = data(of).tier() + 1;
        console("burpath admin setlevel " + of.getName() + " " + configuration().tiers().tier(next).level());
        console("burpath admin setquest " + of.getName() + " 1000000");
        settle();
    }

    protected void console(String command) {
        server.dispatchCommand(server.getConsoleSender(), command);
    }

    protected String run(PlayerMock as, String command) {
        chat(as);
        as.performCommand(command);
        settle();
        return chat(as);
    }

    /** All chat messages since the last call, without colors. */
    protected static String chat(PlayerMock of) {
        List<String> lines = new ArrayList<>();
        for (Component line = of.nextComponentMessage(); line != null; line = of.nextComponentMessage()) {
            lines.add(plain(line));
        }
        return String.join("\n", lines);
    }

    /** The last text above the hotbar since the last call, or an empty one. */
    protected static String actionBar(PlayerMock of) {
        String last = "";
        for (Component text = of.nextActionBar(); text != null; text = of.nextActionBar()) {
            last = plain(text);
        }
        return last;
    }

    protected static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    protected static double maxHealth(Player of) {
        return of.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    protected static double attribute(Player of, Attribute attribute) {
        return of.getAttribute(attribute).getValue();
    }

    /** Hurts somebody and returns the damage that is left after all plugins, or -1 if it was cancelled. */
    @SuppressWarnings({"UnstableApiUsage", "deprecation", "removal"})
    protected double hurt(LivingEntity victim, DamageType type, Entity attacker, double damage) {
        DamageSource.Builder source = DamageSource.builder(type);
        if (attacker != null) {
            source.withCausingEntity(attacker).withDirectEntity(attacker);
        }
        EntityDamageEvent event = land(victim, attacker, attacker == null ? DamageCause.CUSTOM
                : DamageCause.ENTITY_ATTACK, source.build(), damage);
        return event.isCancelled() ? -1 : event.getDamage();
    }

    /** Like on a server, golden hearts take their part first, and it does not count as final damage. */
    @SuppressWarnings({"deprecation", "Guava"})
    static EntityDamageEvent land(LivingEntity victim, Entity attacker, DamageCause cause, DamageSource source,
                                  double damage) {
        Function<Double, Double> golden = left -> -Math.min(left, victim.getAbsorptionAmount());
        Map<DamageModifier, Double> parts = new EnumMap<>(Map.of(DamageModifier.BASE, damage,
                DamageModifier.ABSORPTION, golden.apply(damage)));
        Map<DamageModifier, Function<Double, Double>> rules = Map.of(DamageModifier.BASE, left -> 0.0,
                DamageModifier.ABSORPTION, golden);
        EntityDamageEvent event = attacker == null ? new EntityDamageEvent(victim, cause, source, parts, rules)
                : new EntityDamageByEntityEvent(attacker, victim, cause, source, parts, rules);
        if (event.callEvent()) {
            double taken = -event.getDamage(DamageModifier.ABSORPTION);
            if (taken > 0) {
                victim.setAbsorptionAmount(victim.getAbsorptionAmount() - taken);
            }
            victim.setHealth(Math.max(0, victim.getHealth() - event.getFinalDamage()));
        }
        return event;
    }

    /** The player has just fought with somebody, who is as healthy as before. */
    protected void fight(LivingEntity other) {
        plugin.abilities().powers().fights().note(player, other);
    }

    /** The same for a while. A fight without blows would be over soon. */
    protected void fight(LivingEntity other, int ticks) {
        for (int left = ticks; left > 0; left -= 100) {
            fight(other);
            ticks(Math.min(100, left));
        }
    }

    protected <T extends LivingEntity> T spawn(Class<T> type, double distance) {
        Location place = player.getLocation().add(distance, 0, 0);
        return player.getWorld().spawn(place, type);
    }

    protected static Inventory menu(PlayerMock of) {
        return of.getOpenInventory().getTopInventory();
    }

    protected static String title(PlayerMock of) {
        return plain(of.getOpenInventory().title());
    }

    /** Clicks the first item in the open menu whose name contains the text. */
    protected void click(PlayerMock as, String name) {
        Inventory menu = menu(as);
        for (int slot = 0; slot < menu.getSize(); slot++) {
            ItemStack item = menu.getItem(slot);
            if (item != null && item.getType() != Material.AIR && plain(item.displayName()).contains(name)) {
                simulate(as).simulateInventoryClick(slot);
                server.getScheduler().performOneTick();
                settle();
                return;
            }
        }
        throw new AssertionError("There is no \"" + name + "\" in " + title(as));
    }

    protected static PlayerSimulation simulate(PlayerMock player) {
        return new PlayerSimulation(player);
    }

    protected Path file(String name) {
        return plugin.getDataFolder().toPath().resolve(name);
    }

    protected void change(String file, String from, String to) throws IOException {
        String text = Files.readString(file(file)).replace("\r\n", "\n");
        assertTrue(text.contains(from), from + " is not in " + file);
        Files.writeString(file(file), text.replace(from, to));
    }

    /** Changes a file and loads it. */
    protected void configure(String file, String from, String to) throws IOException {
        change(file, from, to);
        warnings.clear();
        console("burpath admin reload");
        assertEquals(List.of(), warnings);
    }
}
