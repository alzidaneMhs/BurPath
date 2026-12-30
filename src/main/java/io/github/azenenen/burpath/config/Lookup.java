package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.util.Platform;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EntityType;
import org.bukkit.potion.PotionEffectType;

/** Finds Minecraft things by their names. Every method returns {@code null} if there is no such thing. */
public final class Lookup {

    private final Platform platform;

    public Lookup(Platform platform) {
        this.platform = platform;
    }

    private static <T extends Keyed> T find(RegistryKey<T> registry, String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : RegistryAccess.registryAccess().getRegistry(registry).get(key);
    }

    private static NamespacedKey tag(String name) {
        return name.startsWith("#") ? NamespacedKey.fromString(name.substring(1).toLowerCase(Locale.ROOT)) : null;
    }

    private static <T> Set<T> single(T value) {
        return value == null ? null : Set.of(value);
    }

    public Attribute attribute(String name) {
        return find(RegistryKey.ATTRIBUTE, name);
    }

    public PotionEffectType potion(String name) {
        return find(RegistryKey.MOB_EFFECT, name);
    }

    public EntityType entity(String name) {
        return find(RegistryKey.ENTITY_TYPE, name);
    }

    public Set<DamageType> damageTypes(String name) {
        NamespacedKey tag = tag(name);
        return tag == null ? single(find(RegistryKey.DAMAGE_TYPE, name)) : platform.damageTag(tag);
    }

    /** A color such as #FFB627, or {@code null}. Adventure would also take shorter ones and make them something else. */
    public static TextColor color(String name) {
        return name.length() == 7 ? TextColor.fromHexString(name) : null;
    }

    public Set<Biome> biomes(String name) {
        NamespacedKey tag = tag(name);
        return tag == null ? single(find(RegistryKey.BIOME, name)) : platform.biomeTag(tag);
    }

    public Set<Material> blocks(String name) {
        NamespacedKey key = tag(name);
        if (key != null) {
            Tag<Material> tag = Bukkit.getTag(Tag.REGISTRY_BLOCKS, key, Material.class);
            return tag == null ? null : tag.getValues();
        }
        Material material = Material.matchMaterial(name);
        return material == null || !material.isBlock() ? null : Set.of(material);
    }

    public Material item(String name) {
        Material material = Material.matchMaterial(name);
        return material == null || !material.isItem() && !material.isAir() ? null : material;
    }

    public NamespacedKey sound(String name) {
        return find(RegistryKey.SOUND_EVENT, name) == null ? null
                : NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
    }

    /** Only particles that need no further settings. */
    public Particle particle(String name) {
        for (Particle particle : Particle.values()) {
            if (particle.name().equalsIgnoreCase(name) && particle.getDataType() == Void.class) {
                return particle;
            }
        }
        return null;
    }
}
