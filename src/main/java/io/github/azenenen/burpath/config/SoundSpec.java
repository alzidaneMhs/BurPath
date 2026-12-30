package io.github.azenenen.burpath.config;

import net.kyori.adventure.sound.Sound;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

/** A sound as written in the files: name, volume and pitch. */
public record SoundSpec(NamespacedKey key, float volume, float pitch) {

    /** Reads a sound, or returns {@code null} if none is set. */
    public static SoundSpec read(Node node, String key, Lookup lookup) {
        String text = node.text(key, "");
        if (text.isBlank()) {
            return null;
        }
        String[] parts = text.trim().split("\\s+");
        NamespacedKey sound = lookup.sound(parts[0]);
        if (sound == null) {
            node.problem(key, "\"" + parts[0] + "\" is not a sound");
            return null;
        }
        try {
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1;
            if (parts.length <= 3 && volume >= 0 && volume <= 10 && pitch >= 0.5 && pitch <= 2) {
                return new SoundSpec(sound, volume, pitch);
            }
        } catch (NumberFormatException exception) {
            // Reported below.
        }
        node.problem(key, "must be a name, a volume from 0 to 10 and a pitch from 0.5 to 2");
        return null;
    }

    /** Only the player hears it. */
    public void play(Player player) {
        player.playSound(sound());
    }

    public Sound sound() {
        return Sound.sound(key, Sound.Source.PLAYER, volume, pitch);
    }
}
