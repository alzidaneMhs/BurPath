package io.github.azenenen.burpath.config;

import java.util.Set;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * config.yml.
 *
 * @param pvpReduction   multiplied with damage reductions against players
 * @param pvpMelee       multiplied with the melee bonus against players
 * @param pvpTriggers    whether hits by players can trigger abilities
 * @param chargedMelee   whether the melee bonus depends on how far the swing was charged
 * @param meleeCauses    further damage causes that get the melee bonus
 * @param fullChatTitles whether chat shows the long titles
 */
public record Settings(boolean openOnJoin, int openDelay, Set<String> disabledWorlds, boolean activationMessages, boolean cooldownMessages, int combatTicks, boolean allowImmunity,
                       double maxReduction, boolean detectPlayers, double pvpReduction, double pvpMelee,
                       boolean pvpTriggers, boolean chargedMelee, Set<DamageCause> meleeCauses, boolean chatPrefix,
                       boolean fullChatTitles, boolean sounds, boolean particles, SoundSpec selectionSound,
                       SoundSpec advancementSound, SoundSpec finalSound, SoundSpec availableSound,
                       boolean announceFinalTier, boolean progressionLog) {

    private enum ChatStyle {
        SHORT, FULL
    }

    static Settings read(Node root, Lookup lookup) {
        Node selection = root.child("selection");
        Node abilities = root.child("abilities");
        Node balance = root.child("balance");
        Node pvp = balance.child("pvp");
        Node melee = root.child("melee-damage");
        Node titles = root.child("titles");
        Node presentation = root.child("presentation");
        Node logging = root.child("logging");
        // Kept apart from the settings, because it can change without a reload.
        abilities.has("disabled");
        Settings settings = new Settings(
                selection.flag("open-on-join", true),
                selection.ticks("delay", 40),
                Set.copyOf(root.texts("disabled-worlds")),
                abilities.flag("activation-messages", true),
                abilities.flag("cooldown-messages", true),
                abilities.ticks("combat-time", 200),
                balance.flag("allow-immunity", true),
                balance.number("max-damage-reduction", 0.8, 0, 1),
                balance.flag("detect-players", false),
                pvp.number("damage-reduction-multiplier", 0.5, 0, 1),
                pvp.number("melee-damage-multiplier", 1, 0, 10),
                pvp.flag("triggered-abilities", true),
                melee.flag("scale-with-charge", true),
                melee.options("additional-causes", DamageCause.class),
                titles.flag("chat-prefix", true),
                titles.option("chat-style", ChatStyle.class, ChatStyle.SHORT) == ChatStyle.FULL,
                presentation.flag("sounds", true),
                presentation.flag("particles", true),
                SoundSpec.read(presentation, "selection-sound", lookup),
                SoundSpec.read(presentation, "advancement-sound", lookup),
                SoundSpec.read(presentation, "final-sound", lookup),
                SoundSpec.read(presentation, "available-sound", lookup),
                presentation.flag("announce-final-tier", true),
                logging.flag("progression", true));
        for (Node node : new Node[] {root, selection, abilities, balance, pvp, melee, titles, presentation, logging}) {
            node.reportUnknown();
        }
        return settings;
    }
}
