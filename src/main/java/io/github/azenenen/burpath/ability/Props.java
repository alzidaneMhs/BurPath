package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.util.Prop;
import io.github.azenenen.burpath.visual.Group;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Builds what is seen around somebody who cannot move. */
final class Props {

    private static final int THORNS = 7;
    private static final int FEW_THORNS = 3;
    private static final float THORN_SIZE = 0.75f;
    private static final double THORN_LEAN = -0.45;
    private static final float ROCK_SIZE = 0.5f;
    private static final int CRYSTALS = 6;
    private static final double CRYSTAL_LEAN = 0.5;
    /** How long it takes to come out of the ground. */
    private static final int GROWING = 6;
    private static final float HIDDEN = 0.02f;

    private Props() {
    }

    /**
     * Returns {@code null} if there is nothing to see.
     *
     * @param rich whether it may have more blocks than it needs to be understood
     */
    static Prop around(LivingEntity target, Look look, boolean rich, Powers powers) {
        return switch (look) {
            case NONE -> null;
            case ICE -> ice(target, rich ? CRYSTALS : 0, powers);
            case THORNS -> crown(target, Material.POINTED_DRIPSTONE, THORN_SIZE, rich ? THORNS : FEW_THORNS, powers);
            case ROCK -> crown(target, Material.COBBLED_DEEPSLATE, ROCK_SIZE, rich ? THORNS : FEW_THORNS, powers);
            case WATER -> water(target, powers);
        };
    }

    /** A block of ice, with crystals around its foot. */
    private static Prop ice(LivingEntity target, int amount, Powers powers) {
        float width = (float) target.getWidth() + 0.5f;
        float height = (float) target.getHeight() + 0.25f;
        Group group = powers.stage().prop(target.getLocation());
        group.add(Material.ICE.createBlockData(), Group.standing(new Vector3f(), new Quaternionf(),
                new Vector3f(width, height, width)), false);
        BlockData[] crystals = {Material.PACKED_ICE.createBlockData(), Material.BLUE_ICE.createBlockData()};
        for (int i = 0; i < amount; i++) {
            group.add(crystals[i % crystals.length], crystal(i, width, height, HIDDEN), false);
        }
        grow(group, powers, () -> {
            for (int i = 0; i < amount; i++) {
                group.morph(i + 1, crystal(i, width, height, 1), GROWING);
            }
        });
        return group;
    }

    private static Transformation crystal(int index, float width, float height, float share) {
        double angle = 2 * Math.PI * (index + 0.5) / CRYSTALS;
        double distance = width * 0.55;
        // Not all of them are equally high.
        float size = Math.min(1.6f, height * (index % 2 == 0 ? 0.55f : 0.35f)) * share;
        float thickness = width * (index % 2 == 0 ? 0.24f : 0.18f);
        return Group.standing(new Vector3f((float) (Math.cos(angle) * distance), -0.05f,
                        (float) (Math.sin(angle) * distance)), Group.lean(angle, CRYSTAL_LEAN),
                new Vector3f(thickness, size, thickness));
    }

    /** Thorns or rocks that come out of the ground around the feet. */
    private static Prop crown(LivingEntity target, Material block, float size, int amount, Powers powers) {
        Group group = powers.stage().prop(target.getLocation());
        double distance = target.getWidth() / 2 + (size < THORN_SIZE ? 0.1 : 0.35);
        BlockData look = block.createBlockData();
        for (int i = 0; i < amount; i++) {
            group.add(look, thorn(i, amount, distance, -size - 0.1f, size), false);
        }
        grow(group, powers, () -> {
            for (int i = 0; i < amount; i++) {
                group.morph(i, thorn(i, amount, distance, 0, size), GROWING);
            }
        });
        return group;
    }

    private static Transformation thorn(int index, int amount, double distance, float y, float size) {
        double angle = 2 * Math.PI * index / amount;
        // The tips lean towards the victim.
        return Group.standing(new Vector3f((float) (Math.cos(angle) * distance), y,
                (float) (Math.sin(angle) * distance)), Group.lean(angle, THORN_LEAN), new Vector3f(size));
    }

    /** Blocks can only change after the game of the players knows them. */
    private static void grow(Group group, Powers powers, Runnable work) {
        powers.later(2, () -> {
            if (!group.isEmpty()) {
                work.run();
            }
        });
    }

    private static Prop water(LivingEntity target, Powers powers) {
        Map<Block, BlockData> wanted = new HashMap<>();
        BlockData water = Material.WATER.createBlockData();
        Location place = target.getLocation();
        Block feet = place.getBlock();
        int side = (int) Math.ceil(target.getWidth() / 2);
        for (int x = -side; x <= side; x++) {
            for (int z = -side; z <= side; z++) {
                for (int y = 0; y <= Math.ceil(target.getHeight()); y++) {
                    Block block = feet.getRelative(x, y, z);
                    if (powers.platform().isPassable(block)) {
                        wanted.put(block, water);
                    }
                }
            }
        }
        Mirage mirage = new Mirage(place);
        mirage.show(place, wanted);
        return mirage;
    }
}
