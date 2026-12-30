package io.github.azenenen.burpath.visual;

import io.github.azenenen.burpath.util.Platform;
import io.github.azenenen.burpath.util.Prop;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Blocks that are drawn at any place, size and angle around one point. They are not part of the world and never saved
 * with it. The game of every player moves them smoothly on its own, so a few packets are enough for a long movement.
 */
public final class Group implements Prop {

    /** The longest that Minecraft allows for moving a whole block. */
    private static final int SLOWEST = 59;
    /** A block that is always as bright as in the sun. */
    private static final Display.Brightness BRIGHT = new Display.Brightness(15, 15);

    private final Platform platform;
    private final Location place;
    private final List<Player> crowd;
    private final int planned;
    private final Consumer<Group> whenRemoved;
    private final List<BlockDisplay> parts = new ArrayList<>();

    /**
     * Has no blocks yet.
     *
     * @param crowd   who sees it, or {@code null} for everybody
     * @param planned how many blocks it is going to have
     */
    Group(Platform platform, Location place, List<Player> crowd, int planned, Consumer<Group> whenRemoved) {
        this.platform = platform;
        this.place = place.clone();
        this.place.setYaw(0);
        this.place.setPitch(0);
        this.crowd = crowd;
        this.planned = planned;
        this.whenRemoved = whenRemoved;
    }

    int size() {
        return parts.size();
    }

    int planned() {
        return planned;
    }

    /** Whether it is gone. */
    public boolean isEmpty() {
        return parts.isEmpty();
    }

    /**
     * Adds a block.
     *
     * @param bright whether it glows in the dark
     */
    public void add(BlockData block, Transformation shape, boolean bright) {
        parts.add(platform.display(place, crowd, display -> {
            display.setBlock(block);
            display.setTransformation(shape);
            if (bright) {
                display.setBrightness(BRIGHT);
            }
        }));
    }

    /** Lets a block take on another shape. Not in the same tick in which it was added. */
    public void morph(int index, Transformation shape, int ticks) {
        BlockDisplay part = parts.get(index);
        part.setInterpolationDelay(0);
        part.setInterpolationDuration(ticks);
        part.setTransformation(shape);
    }

    /**
     * Moves and turns all of it.
     *
     * @param turn in degrees. Less than half a turn at a time, because it takes the shorter way
     */
    void move(Location to, float turn, int ticks) {
        place.setX(to.getX());
        place.setY(to.getY());
        place.setZ(to.getZ());
        place.setYaw((place.getYaw() + turn) % 360);
        Location goal = place.clone();
        for (BlockDisplay part : parts) {
            part.setTeleportDuration(Math.min(SLOWEST, ticks));
            part.teleport(goal);
        }
    }

    @Override
    public void moveTo(Location to) {
        move(to, 0, 2);
    }

    @Override
    public void remove() {
        parts.forEach(BlockDisplay::remove);
        parts.clear();
        whenRemoved.accept(this);
    }

    // Shapes. A block is drawn from its corner, which has to be where the block then is in the right place.

    /** A block that turns around its middle. */
    public static Transformation centered(Vector3f middle, Quaternionf turn, Vector3f size) {
        return new Transformation(turn.transform(new Vector3f(size).mul(-0.5f)).add(middle), turn, size,
                new Quaternionf());
    }

    /** A block that stands on a point and leans from there. */
    public static Transformation standing(Vector3f foot, Quaternionf lean, Vector3f size) {
        return new Transformation(lean.transform(new Vector3f(-size.x / 2, 0, -size.z / 2)).add(foot), lean, size,
                new Quaternionf());
    }

    /** A bar that lies flat between two points. */
    public static Transformation bar(Vector3f from, Vector3f to, float thickness) {
        Vector3f way = new Vector3f(to).sub(from);
        float length = way.length() + thickness;
        return centered(new Vector3f(from).add(to).mul(0.5f),
                new Quaternionf().rotationY((float) Math.atan2(-way.z, way.x)),
                new Vector3f(length, thickness, thickness));
    }

    /** Leans away from the middle in the direction of an angle around it. Negative values lean towards it. */
    public static Quaternionf lean(double angle, double by) {
        return new Quaternionf().rotationAxis((float) by, (float) Math.sin(angle), 0, (float) -Math.cos(angle));
    }
}
