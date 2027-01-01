package io.github.azenenen.burpath;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.inventory.Book;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.entity.LivingEntityMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.potion.ActivePotionEffect;

/** The simulated players only have a few attributes. This one has all that the abilities use, with the game's values. */
public class TestPlayer extends PlayerMock {

    private static final Map<Attribute, Double> MISSING = Map.ofEntries(
            Map.entry(Attribute.ATTACK_SPEED, 4.0),
            Map.entry(Attribute.ARMOR, 0.0),
            Map.entry(Attribute.ARMOR_TOUGHNESS, 0.0),
            Map.entry(Attribute.KNOCKBACK_RESISTANCE, 0.0),
            Map.entry(Attribute.BLOCK_BREAK_SPEED, 1.0),
            Map.entry(Attribute.BURNING_TIME, 1.0),
            Map.entry(Attribute.JUMP_STRENGTH, 0.42),
            Map.entry(Attribute.MAX_ABSORPTION, 0.0),
            Map.entry(Attribute.OXYGEN_BONUS, 0.0),
            Map.entry(Attribute.SAFE_FALL_DISTANCE, 3.0),
            Map.entry(Attribute.SNEAKING_SPEED, 0.3),
            Map.entry(Attribute.SUBMERGED_MINING_SPEED, 0.2),
            Map.entry(Attribute.WATER_MOVEMENT_EFFICIENCY, 0.0));

    /** Particles that only this player sees. */
    final List<Particle> particles = new ArrayList<>();
    /** The last book that was opened, or {@code null}. */
    Book book;
    private double lastDamage;

    public TestPlayer(ServerMock server, String name) {
        this(server, name, UUID.randomUUID());
    }

    TestPlayer(ServerMock server, String name, UUID id) {
        super(server, name, id);
        MISSING.forEach((attribute, value) ->
                attributes.putIfAbsent(attribute, new AttributeInstanceMock(attribute, value)));
    }

    @Override
    public void spawnParticle(Particle particle, Location location, int count, double x, double y, double z,
                              double extra) {
        particles.add(particle);
    }

    @Override
    public void heal(double amount, EntityRegainHealthEvent.RegainReason reason) {
        setHealth(Math.min(getHealth() + amount, getAttribute(Attribute.MAX_HEALTH).getValue()));
    }

    /**
     * Like the game, the simulation keeps a weaker effect that lasts longer below a stronger one, but it does not tell
     * about it.
     */
    @Override
    public PotionEffect getPotionEffect(PotionEffectType type) {
        if (super.getPotionEffect(type) == null) {
            return null;
        }
        List<PotionEffect> visible = new ArrayList<>();
        kept(type).stream().sorted(Comparator.comparingInt(PotionEffect::getAmplifier).reversed()).forEach(effect -> {
            if (visible.isEmpty() || effect.isInfinite() && !visible.getLast().isInfinite()
                    || !visible.getLast().isInfinite() && effect.getDuration() > visible.getLast().getDuration()) {
                visible.add(effect);
            }
        });
        PotionEffect hidden = null;
        for (PotionEffect effect : visible.reversed()) {
            hidden = new PotionEffect(type, effect.getDuration(), effect.getAmplifier(), effect.isAmbient(),
                    effect.hasParticles(), effect.hasIcon(), hidden);
        }
        return hidden;
    }

    private List<PotionEffect> kept(PotionEffectType type) {
        try {
            Field field = LivingEntityMock.class.getDeclaredField("activeEffects");
            field.setAccessible(true);
            Collection<?> all = (Collection<?>) ((Map<?, ?>) field.get(this)).get(type);
            return all.stream().map(ActivePotionEffect.class::cast).filter(effect -> !effect.hasExpired())
                    .map(effect -> effect.getPotionEffect().withDuration(effect.getDuration())).toList();
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    @Override
    public double getLastDamage() {
        return lastDamage;
    }

    @Override
    public void setLastDamage(double damage) {
        lastDamage = damage;
    }

    @Override
    public void openBook(Book opened) {
        book = opened;
    }
}
