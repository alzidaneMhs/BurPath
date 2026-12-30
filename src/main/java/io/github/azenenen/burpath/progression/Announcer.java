package io.github.azenenen.burpath.progression;

import io.github.azenenen.burpath.ability.Ability;
import io.github.azenenen.burpath.ability.AbilityType;
import io.github.azenenen.burpath.config.Configuration;
import io.github.azenenen.burpath.config.Messages;
import io.github.azenenen.burpath.config.SoundSpec;
import io.github.azenenen.burpath.path.PathDefinition;
import io.github.azenenen.burpath.quest.Quest;
import io.github.azenenen.burpath.visual.Brush;
import io.github.azenenen.burpath.visual.Cue;
import io.github.azenenen.burpath.visual.Spot;
import io.github.azenenen.burpath.visual.Stage;
import java.util.List;
import java.util.function.Supplier;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Texts, sounds and particles when a player chooses a Path or advances. */
public final class Announcer {

    /** How often the progress of a quest is shown at most. */
    private static final long QUEST_STEPS = 50;

    private final JavaPlugin plugin;
    private final Supplier<Configuration> configuration;
    private final Stage stage;

    public Announcer(JavaPlugin plugin, Supplier<Configuration> configuration, Stage stage) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.stage = stage;
    }

    private void play(Player player, SoundSpec sound) {
        if (sound != null && configuration.get().settings().sounds()) {
            sound.play(player);
        }
    }

    void chosen(Player player, PathDefinition path) {
        Messages messages = configuration.get().messages();
        List<Ability> first = configuration.get().unlocked(path.id(), 0);
        if (first.isEmpty()) {
            messages.send(player, "chosen-without-ability", "path", path.displayName());
        } else {
            messages.send(player, "chosen", "path", path.displayName(), "ability", first.getFirst().name());
        }
        configuration.get().quest(path.id(), 1).ifPresent(quest -> messages.send(player, "next-quest", "tier", 1,
                "quest", quest.text()));
        messages.send(player, "next-steps", "tier", 1, "level", configuration.get().tiers().tier(1).level(), "kind",
                configuration.get().levelName());
        player.showTitle(Title.title(messages.text("chosen-title", "path", path.banner()),
                messages.text("chosen-subtitle", "path", path.displayName())));
        play(player, configuration.get().settings().selectionSound());
        celebrate(player, path, false);
    }

    /** @param price levels that were taken, or 0 */
    void advanced(Player player, PathDefinition path, int tier, int price) {
        Configuration current = configuration.get();
        Messages messages = current.messages();
        boolean last = tier == current.tiers().maxTier();
        var title = path.title(tier).full();
        messages.send(player, "advanced", "tier", tier, "title", title);
        for (Ability ability : current.addedAt(path.id(), tier)) {
            messages.send(player, "advanced-ability", "ability", ability.name());
            if (ability.type() == AbilityType.ACTIVE) {
                messages.send(player, "advanced-active", "ability", ability.name());
            }
        }
        if (price > 0) {
            messages.send(player, "levels-taken", "levels", price);
        }
        player.showTitle(Title.title(messages.text("advanced-title", "title", title, "tier", tier),
                messages.text("advanced-subtitle", "title", title, "tier", tier)));
        play(player, last ? current.settings().finalSound() : current.settings().advancementSound());
        celebrate(player, path, last);
        if (last && current.settings().announceFinalTier()) {
            plugin.getServer().getOnlinePlayers().forEach(receiver -> messages.send(receiver, "final-announcement",
                    "player", player.getName(), "path", path.displayName(), "title", title));
        }
    }

    void levelsReturned(Player player, int levels) {
        configuration.get().messages().send(player, "levels-returned", "levels", levels);
    }

    /** Shows progress above the hotbar, but not every single block of a long way. */
    void quest(Player player, Quest quest, int before, int now) {
        Messages messages = configuration.get().messages();
        if (now >= quest.amount()) {
            messages.send(player, "quest-done", "quest", quest.text());
            play(player, configuration.get().settings().questSound());
        } else if (quest.amount() <= QUEST_STEPS
                || now * QUEST_STEPS / quest.amount() > before * QUEST_STEPS / quest.amount()) {
            player.sendActionBar(messages.text("quest-progress", "quest", quest.text(), "done", now, "amount",
                    quest.amount()));
        }
    }

    /** Tells a player that the next Tier can be reached. */
    public void available(Player player, int tier) {
        configuration.get().messages().send(player, "available", "tier", tier);
        play(player, configuration.get().settings().availableSound());
    }

    /** Light around the player, in the way of the Path. */
    private void celebrate(Player player, PathDefinition path, boolean last) {
        List<Cue> show = last ? path.look().last() : path.look().advance();
        if (!show.isEmpty()) {
            stage.play(show, Spot.around(player));
        } else if (path.particle() != null) {
            stage.rise(player, Brush.of(path.particle()), last ? 60 : 30, last ? 8 : 4);
        }
    }
}
