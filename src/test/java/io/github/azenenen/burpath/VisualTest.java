package io.github.azenenen.burpath;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityType;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.visual.Cue;
import io.github.azenenen.burpath.visual.Spot;
import io.github.azenenen.burpath.visual.Stage;
import io.papermc.paper.math.Position;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** That everything in visuals.yml can be shown, who sees it, and that nothing of it stays behind. */
class VisualTest extends PluginTestBase {

    private Stage stage() {
        return plugin.stage();
    }

    private void press() {
        player.setSneaking(true);
        new PlayerSwapHandItemsEvent(player, ItemStack.empty(), ItemStack.empty()).callEvent();
        player.setSneaking(false);
    }

    private List<BlockDisplay> displays() {
        return List.copyOf(player.getWorld().getEntitiesByClass(BlockDisplay.class));
    }

    private List<FakePlatform.Dot> dots() {
        return plugin.platform.dots;
    }

    /** Lets something be shown until it is over. */
    private void watch(String name, List<Cue> cues, Spot spot) {
        dots().clear();
        stage().play(cues, spot);
        int most = 0;
        for (int i = 0; i < 260 && !stage().isEmpty(); i++) {
            ticks(1);
            most = Math.max(most, displays().size());
        }
        assertTrue(stage().isEmpty(), name + " does not end");
        assertEquals(List.of(), displays(), name + " leaves something behind");
        assertTrue(most <= 260, name + " has " + most + " blocks at once");
        assertTrue(dots().size() <= 7000, name + " needs " + dots().size() + " packets");
        assertTrue(most > 0 || !dots().isEmpty(), name + " cannot be seen");
    }

    @Test
    void everyAbilityCanBeShown() {
        Zombie zombie = spawn(Zombie.class, 4);
        assertTrue(configuration().looks().size() > 25);
        configuration().looks().forEach((id, look) -> {
            if (!look.cast().isEmpty()) {
                watch(id, look.cast(), Spot.around(player, player.getLocation().add(8, 0, 0)));
            }
            if (!look.hit().isEmpty()) {
                watch(id + " (hit)", look.hit(), Spot.at(zombie, player));
            }
        });
    }

    @Test
    void everyPathHasItsOwnShow() {
        for (PathDefinition path : configuration().paths().values()) {
            assertEquals(1, path.look().symbol().length(), path.id());
            assertNotNull(path.look().accent());
            assertEquals(3, path.look().motes().size());
            assertEquals(path.look().symbol() + " " + path.name(), plain(path.banner()));
            watch(path.id(), path.look().advance(), Spot.around(player));
            watch(path.id() + " (final)", path.look().last(), Spot.around(player));
        }
    }

    /** What the player starts should be worth looking at. */
    @Test
    void everyActiveAbilityHasASigil() {
        for (Ability ability : configuration().abilities().values()) {
            if (ability.type() == AbilityType.ACTIVE) {
                List<Cue> cast = new ArrayList<>(configuration().looks().get(ability.id()).cast());
                // That of a tornado is where it stands.
                cast.addAll(configuration().looks().get(ability.id()).charge());
                assertTrue(cast.stream().anyMatch(cue -> cue.toString().contains("Sigil")), ability.id());
                assertTrue(cast.size() >= 8, ability.id());
            }
        }
    }

    @Test
    void itIsSeenByThoseWhoAreClose() {
        PlayerMock near = join("Near");
        PlayerMock far = join("Far");
        PlayerMock blind = join("Blind");
        near.teleport(player.getLocation().add(20, 0, 0));
        far.teleport(player.getLocation().add(70, 0, 0));
        blind.teleport(player.getLocation().add(10, 0, 0));
        blind.hidePlayer(plugin, player);
        give(player, "void", 1);
        ticks(100);
        dots().clear();
        press();
        assertFalse(dots().isEmpty());
        assertFalse(displays().isEmpty());
        for (FakePlatform.Dot dot : dots()) {
            assertEquals(List.of(player, near), dot.crowd());
        }
        displays().forEach(display -> assertEquals(List.of(player, near), plugin.platform.crowds.get(display)));
    }

    /** How often a block is moved while the player walks this far in every tick. */
    private int movements(BlockDisplay block, int ticks, double way) {
        int movements = 0;
        for (int i = 0; i < ticks; i++) {
            Location before = block.getLocation();
            player.teleport(player.getLocation().add(way, 0, 0));
            ticks(1);
            movements += block.getLocation().equals(before) ? 0 : 1;
        }
        return movements;
    }

    /** Everybody around has to be told about every movement. */
    @Test
    void blocksMoveOnlyAsOftenAsSomebodyNotices() {
        List<Cue> orbit = configuration().looks().get("nether-purgatory").cast().stream()
                .filter(cue -> cue.toString().contains("Orbit")).toList();
        assertEquals(1, orbit.size());
        stage().play(orbit, Spot.around(player));
        BlockDisplay block = displays().getFirst();
        int still = movements(block, 40, 0);
        assertTrue(still >= 2 && still <= 3, "It still turns, but slowly: " + still);
        int walking = movements(block, 30, 0.2);
        assertTrue(walking >= 9, "It goes with the player: " + walking);
        assertTrue(block.getLocation().distance(player.getLocation()) < 1);
        ticks(4);
        assertEquals(player.getLocation().toVector(), block.getLocation().toVector());
        ticks(200);
        assertTrue(stage().isEmpty());

        // In a large fight they are moved less often.
        List<Cue> sigil = configuration().looks().get("nether-purgatory").cast().stream()
                .filter(cue -> cue.toString().contains("Sigil")).toList();
        stage().play(orbit, Spot.around(player));
        block = displays().getFirst();
        while (displays().size() < 450) {
            stage().play(sigil, Spot.around(player));
        }
        int crowded = movements(block, 30, 0.2);
        assertTrue(crowded >= 4 && crowded <= walking / 2 + 1, walking + " and " + crowded);
    }

    /** From bottom to top, and only for as long as it stays. */
    @Test
    void theTornadoIsSeenWhereItStands() {
        give(player, "storm", 1);
        Location foot = player.getLocation();
        press();
        player.teleport(foot.clone().add(12, 0, 0));
        plugin.platform.dots.clear();
        ticks(40);
        List<Location> wind = plugin.platform.dots.stream().filter(dot -> dot.particle() == Particle.CLOUD)
                .map(FakePlatform.Dot::place).filter(place -> place.getY() > foot.getY() + 2).toList();
        assertTrue(wind.stream().allMatch(place -> Math.hypot(place.getX() - foot.getX(),
                place.getZ() - foot.getZ()) < 6));
        for (int floor = 2; floor < 20; floor += 3) {
            int low = floor;
            assertTrue(wind.stream().anyMatch(place -> place.getY() >= foot.getY() + low
                    && place.getY() < foot.getY() + low + 3), "Nothing at " + floor);
        }
        ticks(30);
        plugin.platform.dots.clear();
        ticks(10);
        assertTrue(plugin.platform.dots.stream().noneMatch(dot -> dot.place().getY() > foot.getY() + 2));
    }

    @Test
    void itCanBeTurnedOff() throws Exception {
        give(player, "frost", 5);
        ticks(200);
        configure("config.yml", "particles: true", "particles: false");
        dots().clear();
        press();
        ticks(20);
        assertEquals(List.of(), dots());
        assertEquals(List.of(), displays());
        assertTrue(stage().isEmpty());
    }

    @Test
    void theAmountCanBeChanged() throws Exception {
        List<Cue> cues = configuration().looks().get("frost-frost-nova").cast();
        stage().play(cues, Spot.around(player));
        int usual = dots().size();
        configure("config.yml", "particle-amount: 1.0", "particle-amount: 0.3");
        ticks(200);
        dots().clear();
        stage().play(cues, Spot.around(player));
        assertTrue(dots().size() < usual * 0.4, dots().size() + " instead of " + usual);
    }

    @Test
    void manyAtOnceAreThinnedOut() {
        List<Cue> cues = configuration().looks().get("tide-breaker").cast();
        stage().play(cues, Spot.around(player));
        int usual = dots().size();
        for (int i = 0; i < 40; i++) {
            stage().play(cues, Spot.around(player));
        }
        dots().clear();
        stage().play(cues, Spot.around(player));
        assertTrue(dots().size() < usual * 0.6, dots().size() + " instead of " + usual);
        ticks(200);
        dots().clear();
        stage().play(cues, Spot.around(player));
        assertEquals(usual, dots().size(), usual * 0.2, "As before when it is over");
    }

    @Test
    void nothingStaysWhenThePluginStops() {
        give(player, "void", 1);
        spawn(Zombie.class, 3);
        press();
        ticks(5);
        assertFalse(displays().isEmpty());
        server.getPluginManager().disablePlugin(plugin);
        assertEquals(List.of(), displays());
        assertTrue(stage().isEmpty());
    }

    @Test
    void whatFollowsAPlayerEndsWithThem() {
        PlayerMock other = join("Other");
        stage().play(configuration().looks().get("nether-purgatory").cast(), Spot.around(other));
        ticks(10);
        assertFalse(displays().isEmpty());
        Map<BlockDisplay, Location> before = new HashMap<>();
        displays().forEach(display -> before.put(display, display.getLocation()));
        other.teleport(other.getLocation().add(3, 0, 0));
        ticks(6);
        before.forEach((display, place) -> {
            // The spikes have come out of the ground and stay there.
            boolean spike = Set.of(Material.BLACKSTONE, Material.CRYING_OBSIDIAN)
                    .contains(display.getBlock().getMaterial());
            assertEquals(place.getX() + (spike ? 0 : 3), display.getLocation().getX(), 0.01);
        });
        leave(other);
        ticks(2);
        assertEquals(List.of(), displays());
    }

    /** Too many players at once must not make the game slow. */
    @Test
    void thereIsALimit() {
        List<Cue> cues = configuration().looks().get("frost-frost-nova").cast();
        for (int i = 0; i < 20; i++) {
            stage().play(cues, Spot.around(player));
        }
        ticks(5);
        assertTrue(displays().size() <= 600, displays().size() + " blocks");
        ticks(200);
        assertEquals(List.of(), displays());
    }

    @Test
    void theSeaShowsItsKingOnlyNowAndThen() {
        give(player, "tide", 5);
        ticks(120);
        plugin.platform.crowds.clear();
        for (int i = 0; i < 3; i++) {
            player.setInWater(true);
            ticks(40);
            player.setInWater(false);
            ticks(40);
        }
        assertEquals(16 + 4, plugin.platform.crowds.size(), "A wave and what circles, once");
        ticks(200);
        player.setInWater(true);
        ticks(40);
        assertEquals(2 * 20, plugin.platform.crowds.size());
    }

    @Test
    void withoutVisualsTheOldEffectsStay() throws Exception {
        configure("visuals.yml", "  frost-frost-nova:\n", "  frost-winterborn:\n");
        give(player, "frost", 1);
        ticks(150);
        spawn(Zombie.class, 3);
        dots().clear();
        press();
        assertTrue(dots().stream().anyMatch(dot -> dot.particle() == Particle.SNOWFLAKE && dot.count() == 24));
        assertTrue(displays().stream().allMatch(display -> plugin.platform.crowds.get(display) == null));
    }

    @Test
    void theExampleOfTheDocumentationWorks() throws Exception {
        String looks = Files.readString(Path.of("docs/CONFIGURATION.md")).replace("\r\n", "\n").split("\n## Looks\n")[1];
        String example = looks.split("```yaml\n")[1].split("```")[0];
        Files.writeString(file("visuals.yml"), example);
        warnings.clear();
        console("burpath admin reload");
        assertEquals(List.of(), warnings);
        assertEquals(Set.of("frost-frost-nova"), configuration().looks().keySet());
        assertEquals(2, configuration().looks().get("frost-frost-nova").cast().size());
    }

    @Test
    void mistakesInTheFileAreReported() throws Exception {
        change("visuals.yml", "  sun-radiant-pulse:\n    cast:\n", """
                  sun-radiant-puls:
                    cast: []
                  sun-radiant-pulse:
                    cast:
                      - {shape: star, paint: FLAME}
                      - {shape: ring, paint: FIRE}
                      - {shape: ring, paint: '#FFFFFF #12', radius: 4}
                      - {shape: ring}
                      - {shape: sigil, blocks: [apple]}
                      - {shape: burst, paint: FLAME, points: 100000}
                      - {shape: puff, paint: FLAME, amount: 5}
                """.indent(0));
        console("burpath admin reload");
        String all = String.join("\n", warnings);
        for (String part : List.of("sun-radiant-puls is not an ability", "\"star\" is not a shape",
                "\"FIRE\" is not a particle", "\"#FFFFFF #12\" is not", "paint is missing", "\"apple\" is not a block",
                "points must be a whole number from 1 to 300", "amount is not a known setting")) {
            assertTrue(all.replace(": ", " ").contains(part), part + " in\n" + all);
        }
    }

    // What is shown of the world

    /** Remembers which blocks a player believes to be there. */
    private static final class Watcher extends TestPlayer {
        private final Map<Position, BlockData> believed = new HashMap<>();
        private final List<Integer> sent = new ArrayList<>();

        private Watcher(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public void sendMultiBlockChange(Map<? extends Position, BlockData> changes) {
            sent.add(changes.size());
            changes.forEach((position, block) -> {
                if (block.equals(getWorld().getBlockAt(position.blockX(), position.blockY(), position.blockZ())
                        .getBlockData())) {
                    believed.remove(position);
                } else {
                    believed.put(position, block);
                }
            });
        }
    }

    @Test
    void nobodyKeepsSeeingBlocksThatAreNotThere() {
        Watcher leaves = new Watcher(server, "Leaves");
        Watcher comes = new Watcher(server, "Comes");
        server.addPlayer(leaves);
        server.addPlayer(comes);
        settle();
        give(player, "void", 1);
        Location far = player.getLocation().add(300, 0, 0);
        leaves.teleport(player.getLocation().add(15, 0, 0));
        comes.teleport(far);
        press();
        assertFalse(leaves.believed.isEmpty());
        assertTrue(comes.believed.isEmpty());

        leaves.teleport(far);
        comes.teleport(player.getLocation().add(15, 0, 0));
        ticks(30);
        assertEquals(leaves.believed, comes.believed, "Whoever comes later sees it as well");
        assertEquals(1, comes.sent.size(), "Once is enough");
        ticks(10 * 20);
        assertEquals(Map.of(), leaves.believed);
        assertEquals(Map.of(), comes.believed);
    }

    @Test
    void nobodyRidesAwayWhileTheyAreHeld() {
        give(player, "frost", 1);
        PlayerMock rival = join("Rival");
        rival.teleport(player.getLocation().add(3, 0, 0));
        Horse horse = spawn(Horse.class, 3);
        assertTrue(new EntityMountEvent(rival, horse).callEvent());
        press();
        assertFalse(new EntityMountEvent(rival, horse).callEvent());
        ticks(5 * 20 + 1);
        assertTrue(new EntityMountEvent(rival, horse).callEvent());
    }
}
