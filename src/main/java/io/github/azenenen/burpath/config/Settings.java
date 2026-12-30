package io.github.azenenen.burpath.config;

import io.github.azenenen.burpath.ability.Creatures;
import java.util.Set;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * config.yml.
 *
 * @param fightMessages  whether players are told that a fight begins or is over
 * @param onlyInFights   whether what abilities do to others on their own waits for a fight
 * @param creatures      the most creatures that any ability may reach
 * @param sparePets      whether abilities leave the pets and the mount of the player alone
 * @param detectPlayers  whether abilities can find players through walls
 * @param pvpReduction   multiplied with damage reductions against players
 * @param pvpMelee       multiplied with the melee bonus against players
 * @param pvpTriggers    whether hits by players can trigger abilities
 * @param pvpAreas       whether abilities can reach other players
 * @param spareBystanders whether a fight with a creature leaves other players alone
 * @param spareTeams     whether players of the same team are safe from each other's abilities
 * @param chargedMelee   whether the melee bonus depends on how far the swing was charged
 * @param meleeCauses    further damage causes that get the melee bonus
 * @param particleAmount numbers of particles are multiplied with it
 * @param finalGlow      whether particles surround players at the last Tier
 * @param fullChatTitles whether chat shows the long titles
 */
public record Settings(boolean openOnJoin, int openDelay, Set<String> disabledWorlds, boolean activationMessages,
                       boolean cooldownMessages, boolean fightMessages, int combatTicks, boolean onlyInFights,
                       boolean allowImmunity, double maxReduction, Creatures creatures, boolean sparePets,
                       boolean detectPlayers, double pvpReduction, double pvpMelee, boolean pvpTriggers,
                       boolean pvpAreas, boolean spareBystanders, boolean spareTeams, boolean chargedMelee,
                       Set<DamageCause> meleeCauses, boolean chatPrefix,
                       boolean fullChatTitles, boolean sounds, boolean particles, double particleAmount,
                       SoundSpec selectionSound, SoundSpec advancementSound, SoundSpec finalSound,
                       SoundSpec availableSound, SoundSpec questSound, boolean finalGlow, boolean announceFinalTier,
                       boolean progressionLog) {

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
                abilities.flag("fight-messages", true),
                abilities.ticks("combat-time", 200),
                balance.flag("only-in-fights", true),
                balance.flag("allow-immunity", true),
                balance.number("max-damage-reduction", 0.8, 0, 1),
                balance.option("creatures", Creatures.class, Creatures.ALL),
                balance.flag("spare-pets", true),
                balance.flag("detect-players", true),
                pvp.number("damage-reduction-multiplier", 0.5, 0, 1),
                pvp.number("melee-damage-multiplier", 1, 0, 10),
                pvp.flag("triggered-abilities", true),
                pvp.flag("area-abilities", true),
                pvp.flag("spare-bystanders", true),
                pvp.flag("spare-teams", true),
                melee.flag("scale-with-charge", true),
                melee.options("additional-causes", DamageCause.class),
                titles.flag("chat-prefix", true),
                titles.option("chat-style", ChatStyle.class, ChatStyle.SHORT) == ChatStyle.FULL,
                presentation.flag("sounds", true),
                presentation.flag("particles", true),
                presentation.number("particle-amount", 1, 0.1, 3),
                SoundSpec.read(presentation, "selection-sound", lookup),
                SoundSpec.read(presentation, "advancement-sound", lookup),
                SoundSpec.read(presentation, "final-sound", lookup),
                SoundSpec.read(presentation, "available-sound", lookup),
                SoundSpec.read(presentation, "quest-sound", lookup),
                presentation.flag("final-tier-glow", true),
                presentation.flag("announce-final-tier", true),
                logging.flag("progression", true));
        for (Node node : new Node[] {root, selection, abilities, balance, pvp, melee, titles, presentation, logging}) {
            node.reportUnknown();
        }
        return settings;
    }
}
