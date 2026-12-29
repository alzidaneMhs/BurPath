package io.github.azenenen.burpath.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Location;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ActionsTest {

    /** Yaw 0 looks to the south (z grows), 90 to the west (x shrinks). */
    @ParameterizedTest
    @CsvSource({
        "0, 0, 0, 5, front", "0, 0, 0, -5, behind", "0, -5, 0, 0, right", "0, 5, 0, 0, left",
        "90, -5, 0, 0, front", "90, 0, 0, -5, right", "90, 5, 0, 0, behind",
        "-90, 5, 0, 0, front", "180, 0, 0, -5, front", "-180, 0, 0, -5, front", "359, 0, 0, 5, front",
        "0, 1, 8, 1, above", "0, 1, -8, 1, below", "0, 0, 1, 1, front"
    })
    void directionsAreSeenFromThePlayer(float yaw, double x, double y, double z, String direction) {
        Location from = new Location(null, 100, 64, -30, yaw, 0);
        assertEquals(direction, Actions.direction(from, from.clone().add(x, y, z)));
    }
}
