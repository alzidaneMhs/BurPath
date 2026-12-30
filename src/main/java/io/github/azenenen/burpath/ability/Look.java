package io.github.azenenen.burpath.ability;

import org.bukkit.Material;

/** How it looks when somebody cannot move. */
public enum Look {
    /** Nothing can be seen. The victim is as good as frozen in time. */
    NONE(null, null, null),
    /** In a block of ice. */
    ICE("block.glass.place", "block.glass.break", Material.ICE),
    /** Between thorns that grow out of the ground. */
    THORNS("block.pointed_dripstone.place", "block.pointed_dripstone.break", Material.DRIPSTONE_BLOCK),
    /** With the feet in rock. */
    ROCK("block.stone.place", "block.stone.break", Material.STONE),
    /** In a cage of water. */
    WATER("ambient.underwater.enter", "ambient.underwater.exit", null);

    private final String startSound;
    private final String endSound;
    private final Material debris;

    Look(String startSound, String endSound, Material debris) {
        this.startSound = startSound;
        this.endSound = endSound;
        this.debris = debris;
    }

    /** Or {@code null}. */
    String startSound() {
        return startSound;
    }

    /** Or {@code null}. */
    String endSound() {
        return endSound;
    }

    /** What flies apart when it ends, or {@code null}. */
    Material debris() {
        return debris;
    }

    /** Whether victims cannot even hit. Thorns, rock and water only hold them. */
    boolean stopsBlows() {
        return this == NONE || this == ICE;
    }
}
