package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.SoundSpec;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Reads abilities.yml. */
public final class AbilityParser {

    private static final double MAX_RADIUS = 48;

    /** How an amount is added to an attribute. */
    private enum AttributeOperation {
        ADD(Operation.ADD_NUMBER), SHARE(Operation.ADD_SCALAR);

        private final Operation operation;

        AttributeOperation(Operation operation) {
            this.operation = operation;
        }
    }

    private final Lookup lookup;

    public AbilityParser(Lookup lookup) {
        this.lookup = lookup;
    }

    /** Reads one ability. If there were problems, the result must not be used. */
    public Ability parse(String id, Node node) {
        AbilityType type = node.option("type", AbilityType.class, null);
        if (type == null && node.text("type", null) == null) {
            node.problem("type", "is missing");
        }
        type = type == null ? AbilityType.PASSIVE : type;

        List<Condition> conditions = conditions(node.child("conditions"));
        double belowHealth = node.number("below-health", 0, 0.01, 1);
        if (belowHealth > 0) {
            conditions.add(Condition.belowHealth(belowHealth));
        }
        List<Lasting> lasting = new ArrayList<>();
        List<Action> actions = new ArrayList<>();
        List<String> amounts = new ArrayList<>();
        for (Node effect : node.children("effects")) {
            if (type.isLasting()) {
                lasting(effect, lasting, amounts);
            } else {
                action(effect, actions);
                amounts.add("");
            }
            effect.reportUnknown();
        }
        if (lasting.isEmpty() && actions.isEmpty()) {
            node.problem("effects", "must have at least one effect");
        }

        Trigger trigger = node.option("trigger", Trigger.class, null);
        int interval = node.ticks("interval", 0);
        int cooldown = node.ticks("cooldown", 0);
        check(node, type == AbilityType.TRIGGERED, trigger != null, "trigger", type);
        check(node, type == AbilityType.PERIODIC, interval > 0, "interval", type);
        check(node, type == AbilityType.TRIGGERED, cooldown > 0, "cooldown", type);
        if (type == AbilityType.PERIODIC && interval > 0 && interval < 20) {
            node.problem("interval", "must be at least 1s");
        }
        if (type == AbilityType.PASSIVE && !conditions.isEmpty()) {
            node.problem("conditions", "need the type conditional");
        }
        if (type == AbilityType.CONDITIONAL && conditions.isEmpty()) {
            node.problem("conditions", "are missing");
        }

        Particle particle = node.has("particle")
                ? node.find("particle", lookup::particle, "a particle without further settings") : null;
        Ability ability = new Ability(id, node.requiredText("path"), node.whole("tier", 0, 0, TierTable.HIGHEST), type,
                node.requiredText("name"), describe(node.text("description", ""), amounts),
                Set.copyOf(node.texts("replaces")), node.text("permission", ""),
                Set.copyOf(node.texts("disabled-worlds")), node.flag("enabled", true), node.flag("pvp", true),
                node.flag("ignores-regions", false), trigger, interval, cooldown, List.copyOf(conditions),
                List.copyOf(lasting), List.copyOf(actions), SoundSpec.read(node, "sound", lookup), particle);
        node.reportUnknown();
        return ability;
    }

    private static void check(Node node, boolean needed, boolean present, String key, AbilityType type) {
        if (needed && !present && !node.has(key)) {
            node.problem(key, "is missing");
        } else if (!needed && present) {
            node.problem(key, "does not fit to the type " + type.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static String describe(String description, List<String> amounts) {
        String text = description;
        for (int i = 0; i < amounts.size(); i++) {
            text = text.replace(i == 0 ? "%amount%" : "%amount-" + (i + 1) + "%", amounts.get(i));
        }
        return text;
    }

    private List<Condition> conditions(Node node) {
        List<Condition> conditions = new ArrayList<>();
        for (String key : node.keys()) {
            switch (key) {
                case "in-water" -> conditions.add(Condition.inWater(node.flag(key, true)));
                case "underwater" -> conditions.add(Condition.underWater(node.flag(key, true)));
                case "sneaking" -> conditions.add(Condition.sneaking(node.flag(key, true)));
                case "sprinting" -> conditions.add(Condition.sprinting(node.flag(key, true)));
                case "environments" -> conditions.add(Condition.environment(
                        node.options(key, World.Environment.class)));
                case "biomes" -> conditions.add(Condition.biome(node.eachGroup(key, lookup::biomes, "a biome")));
                case "below-y" -> conditions.add(Condition.belowY(node.number(key, 0, -2048, 2048)));
                case "min-light" -> conditions.add(Condition.light(node.whole(key, 0, 0, 15), 15));
                case "max-light" -> conditions.add(Condition.light(0, node.whole(key, 15, 0, 15)));
                case "standing-on" -> conditions.add(Condition.standingOn(
                        node.eachGroup(key, lookup::blocks, "a block")));
                case "out-of-combat" -> conditions.add(Condition.outOfCombat(node.ticks(key, 200)));
                case "below-health" -> conditions.add(Condition.belowHealth(node.number(key, 1, 0.01, 1)));
                default -> node.problem(key, "is not a known condition");
            }
        }
        return conditions;
    }

    private void lasting(Node node, List<Lasting> effects, List<String> amounts) {
        String type = node.requiredText("type");
        String shown = "";
        switch (type) {
            case "attribute" -> {
                Attribute attribute = node.find("attribute", lookup::attribute, "an attribute");
                AttributeOperation operation = node.option("operation", AttributeOperation.class,
                        AttributeOperation.ADD);
                double amount = node.requiredNumber("amount", -1024, 1024);
                if (attribute == Attribute.MAX_HEALTH) {
                    // Health has to be the same after every login, whatever the conditions are.
                    node.problem("attribute", "cannot be max_health, use tiers.yml for that");
                }
                shown = operation == AttributeOperation.SHARE ? Text.percent(Math.abs(amount))
                        : Text.number(Math.abs(amount));
                effects.add(new Lasting.AttributeBonus(attribute, operation.operation, amount));
            }
            case "potion" -> effects.add(new Lasting.KeptPotion(potion(node), node.whole("level", 1, 1, 10)));
            case "damage-reduction" -> {
                double amount = share(node);
                shown = Text.percent(amount);
                var types = node.eachGroup("damage-types", lookup::damageTypes, "a damage type");
                var attackers = node.each("attackers", lookup::entity, "an entity");
                if (!node.has("damage-types") && !node.has("attackers")) {
                    node.problem("damage-types", "or attackers must be set");
                }
                effects.add(new Lasting.DamageReduction(types, attackers, amount));
            }
            case "potion-resistance" -> {
                double amount = share(node);
                shown = Text.percent(amount);
                Set<PotionEffectType> types = node.each("potions", lookup::potion, "a potion effect");
                if (!node.has("potions")) {
                    node.problem("potions", "is missing");
                }
                effects.add(new Lasting.PotionResistance(types, amount));
            }
            case "pearl-cooldown" -> {
                double amount = share(node);
                shown = Text.percent(amount);
                effects.add(new Lasting.PearlCooldown(amount));
            }
            case "hunger" -> {
                // More than this would come close to unlimited food.
                double amount = node.requiredNumber("amount", 0, 0.5);
                shown = Text.percent(amount);
                effects.add(new Lasting.HungerReduction(amount));
            }
            case "regeneration" -> {
                double amount = node.requiredNumber("amount", 0, 2);
                shown = Text.percent(amount);
                effects.add(new Lasting.Regeneration(amount));
            }
            case "stealth" -> {
                double amount = node.requiredNumber("amount", 0, 0.9);
                shown = Text.percent(amount);
                effects.add(new Lasting.Stealth(amount));
            }
            default -> unknownType(node, type, "attribute, potion, damage-reduction, potion-resistance, "
                    + "pearl-cooldown, hunger, regeneration, stealth", "passive and conditional");
        }
        amounts.add(shown);
    }

    private void action(Node node, List<Action> actions) {
        String type = node.requiredText("type");
        switch (type) {
            case "potion-burst" -> actions.add(new Actions.PotionBurst(burst(node)));
            case "heal" -> actions.add(new Actions.Heal(node.requiredNumber("amount", 0, 100)));
            case "blink" -> actions.add(new Actions.Blink(node.requiredNumber("distance", 2, 32)));
            case "aura" -> {
                List<PotionEffect> potions = new ArrayList<>();
                for (Node potion : node.children("potions")) {
                    potions.add(burst(potion));
                    potion.reportUnknown();
                }
                actions.add(new Actions.Aura(radius(node), node.flag("undead-only", false),
                        List.copyOf(potions), node.ticks("ignite", 0), node.ticks("freeze", 0),
                        node.number("knockback", 0, 0, 5)));
            }
            case "hide" -> actions.add(new Actions.Hide(radius(node), node.ticks("duration", 80)));
            case "sense" -> {
                Set<Actions.SenseTarget> targets = node.options("targets", Actions.SenseTarget.class);
                if (targets.isEmpty()) {
                    node.problem("targets", "must have at least one entry");
                }
                actions.add(new Actions.Sense(radius(node), targets, node.flag("particles", true)));
            }
            case "warn" -> actions.add(new Actions.Warn());
            default -> unknownType(node, type, "potion-burst, heal, blink, aura, hide, sense, warn",
                    "periodic and triggered");
        }
    }

    private static void unknownType(Node node, String type, String known, String kind) {
        if (!type.isBlank()) {
            node.problem("type", "\"" + type + "\" is not an effect for " + kind + " abilities. Those are: " + known);
        }
    }

    private static double share(Node node) {
        return node.requiredNumber("amount", 0, 1);
    }

    private static double radius(Node node) {
        return node.requiredNumber("radius", 1, MAX_RADIUS);
    }

    private PotionEffectType potion(Node node) {
        PotionEffectType type = node.find("effect", lookup::potion, "a potion effect");
        return type == null ? PotionEffectType.LUCK : type;
    }

    private PotionEffect burst(Node node) {
        if (!node.has("duration")) {
            node.problem("duration", "is missing");
        }
        return new PotionEffect(potion(node), Math.max(1, node.ticks("duration", 20)),
                node.whole("level", 1, 1, 10) - 1, true, false, true);
    }
}
