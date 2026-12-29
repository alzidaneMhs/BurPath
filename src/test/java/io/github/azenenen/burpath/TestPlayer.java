package io.github.azenenen.burpath;

import java.util.Map;
import net.kyori.adventure.inventory.Book;
import org.bukkit.attribute.Attribute;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** The simulated players only have a few attributes. This one has all that the abilities use, with the game's values. */
public class TestPlayer extends PlayerMock {

    private static final Map<Attribute, Double> MISSING = Map.of(
            Attribute.ARMOR, 0.0,
            Attribute.ARMOR_TOUGHNESS, 0.0,
            Attribute.KNOCKBACK_RESISTANCE, 0.0,
            Attribute.BLOCK_BREAK_SPEED, 1.0,
            Attribute.BURNING_TIME, 1.0,
            Attribute.OXYGEN_BONUS, 0.0,
            Attribute.SAFE_FALL_DISTANCE, 3.0,
            Attribute.SNEAKING_SPEED, 0.3,
            Attribute.SUBMERGED_MINING_SPEED, 0.2,
            Attribute.WATER_MOVEMENT_EFFICIENCY, 0.0);

    /** The last book that was opened, or {@code null}. */
    Book book;

    public TestPlayer(ServerMock server, String name) {
        super(server, name);
        MISSING.forEach((attribute, value) ->
                attributes.putIfAbsent(attribute, new AttributeInstanceMock(attribute, value)));
    }

    @Override
    public void openBook(Book opened) {
        book = opened;
    }
}
