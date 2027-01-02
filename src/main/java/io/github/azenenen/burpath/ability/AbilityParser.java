package io.github.azenenen.burpath.ability;

import io.github.azenenen.burpath.config.Lookup;
import io.github.azenenen.burpath.config.Node;
import io.github.azenenen.burpath.config.SoundSpec;
import io.github.azenenen.burpath.progression.TierTable;
import io.github.azenenen.burpath.util.Text;
import io.github.azenenen.burpath.visual.Brushes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.damage.DamageType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Reads abilities.yml. */
public final class AbilityParser {

    private static final double MAX_RADIUS = 48;
    /** Looking through more blocks than this would be felt by everybody. */
    private static final double MAX_ORE_RADIUS = 16;

    /** Of a tornado, in blocks. */
    private static final double MAX_HEIGHT = 64;
    private static final int MOST_WOLVES = 8;
    private static final int MOST_BLOWS = 20;

    /** How an amount is added to an attribute. */
    private enum AttributeOperation {
        ADD(Operation.ADD_NUMBER), SHARE(Operation.ADD_SCALAR);

        private final Operation operation;

        AttributeOperation(Operation operation) {
            this.operation = operation;
        }
    }

    /**
     * The kinds of damage that abilities can deal. Minecraft tells other plugins that all the others are attacks by
     * hand, and enchantments would answer them.
     */
    private enum Harmful {
        MAGIC(DamageType.MAGIC), SONIC_BOOM(DamageType.SONIC_BOOM), LIGHTNING(DamageType.LIGHTNING_BOLT),
        THORNS(DamageType.THORNS), DRAGON_BREATH(DamageType.DRAGON_BREATH);

        private final DamageType type;

        Harmful(DamageType type) {
            this.type = type;
        }
    }

    private enum Place {
        HERE, START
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
        List<Ability.Kept> lasting = new ArrayList<>();
        List<Action> actions = new ArrayList<>();
        List<String> amounts = new ArrayList<>();
        if (type.isLasting()) {
            for (Node effect : node.children("effects")) {
                lasting(effect, lasting, amounts);
                effect.reportUnknown();
            }
        } else {
            actions.addAll(actions(node));
        }
        if (lasting.isEmpty() && actions.isEmpty()) {
            node.problem("effects", "must have at least one effect");
        }

        Trigger trigger = node.option("trigger", Trigger.class, null);
        int every = node.whole("every", 1, 1, MOST_BLOWS);
        int interval = node.ticks("interval", 0);
        int cooldown = node.ticks("cooldown", 0);
        check(node, type == AbilityType.TRIGGERED, trigger != null, "trigger", type);
        if (every > 1 && type != AbilityType.TRIGGERED) {
            check(node, false, true, "every", type);
        }
        check(node, type == AbilityType.PERIODIC, interval > 0, "interval", type);
        check(node, type.needsRest(), cooldown > 0, "cooldown", type);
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
                node.flag("ignores-regions", false), trigger, every, interval, cooldown, List.copyOf(conditions),
                List.copyOf(lasting), List.copyOf(actions), SoundSpec.read(node, "sound", lookup), particle);
        node.reportUnknown();
        return ability;
    }

    private static void check(Node node, boolean needed, boolean present, String key, AbilityType type) {
        if (needed && !present && !node.has(key)) {
            node.problem(key, "is missing");
        } else if (!needed && present) {
            node.problem(key, "does not fit to the type " + type.name().toLowerCase(Locale.ROOT));
        }
    }

    private static String describe(String description, List<String> amounts) {
        String text = description;
        for (int i = 0; i < amounts.size(); i++) {
            text = text.replace(i == 0 ? "%amount%" : "%amount-" + (i + 1) + "%", amounts.get(i));
        }
        return text;
    }

    public List<Condition> conditions(Node node) {
        List<Condition> conditions = new ArrayList<>();
        for (String key : node.keys()) {
            switch (key) {
                case "in-water" -> conditions.add(Condition.inWater(node.flag(key, true)));
                case "underwater" -> conditions.add(Condition.underWater(node.flag(key, true)));
                case "wet" -> conditions.add(Condition.wet(node.flag(key, true)));
                case "gliding" -> conditions.add(Condition.gliding(node.flag(key, true)));
                case "sneaking" -> conditions.add(Condition.sneaking(node.flag(key, true)));
                case "sprinting" -> conditions.add(Condition.sprinting(node.flag(key, true)));
                case "environments" -> conditions.add(Condition.environment(
                        node.options(key, World.Environment.class)));
                case "biomes" -> conditions.add(Condition.biome(node.eachGroup(key, lookup::biomes, "a biome")));
                case "below-y" -> conditions.add(Condition.belowY(node.number(key, 0, -2048, 2048)));
                case "above-y" -> conditions.add(Condition.aboveY(node.number(key, 0, -2048, 2048)));
                case "min-light" -> conditions.add(Condition.light(node.whole(key, 0, 0, 15), 15));
                case "max-light" -> conditions.add(Condition.light(0, node.whole(key, 15, 0, 15)));
                case "standing-on" -> conditions.add(Condition.standingOn(
                        node.eachGroup(key, lookup::blocks, "a block")));
                case "fighting" -> conditions.add(Condition.fighting(node.flag(key, true)));
                case "out-of-combat" -> conditions.add(Condition.outOfCombat(node.ticks(key, 200)));
                case "below-health" -> conditions.add(Condition.belowHealth(node.number(key, 1, 0.01, 1)));
                case "any-of" -> conditions.add(Condition.any(conditions(node.child(key))));
                default -> node.problem(key, "is not a known condition");
            }
        }
        return conditions;
    }

    private void lasting(Node node, List<Ability.Kept> kept, List<String> amounts) {
        String type = node.requiredText("type");
        List<Lasting> effects = new ArrayList<>();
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
            case "hold-resistance" -> {
                double amount = share(node);
                shown = Text.percent(amount);
                effects.add(new Lasting.HoldResistance(node.options("holds", Look.class), amount));
            }
            case "life-steal" -> {
                double amount = share(node);
                shown = Text.percent(amount);
                effects.add(new Lasting.LifeSteal(amount));
            }
            case "damage-bonus" -> {
                double amount = node.requiredNumber("amount", 0, 10);
                shown = Text.percent(amount);
                effects.add(new Lasting.DamageBonus(node.each("targets", lookup::entity, "an entity"),
                        node.each("if-target-has", lookup::potion, "a potion effect"),
                        node.ticks("after-teleport", 0), amount));
            }
            case "mining-bonus" -> {
                double amount = node.requiredNumber("amount", 0, 10);
                shown = Text.percent(amount);
                effects.add(new Lasting.MiningBonus(blocks(node), amount));
            }
            case "golden-hearts" -> {
                double amount = node.requiredNumber("amount", 0, 100);
                shown = Text.number(amount / 2);
                effects.add(new Lasting.GoldenHearts(amount, Math.max(20, node.ticks("refill", 600))));
            }
            case "lava-walk" -> effects.add(new Lasting.LavaWalk());
            default -> unknownType(node, type, "attribute, potion, damage-reduction, potion-resistance, "
                    + "hold-resistance, life-steal, pearl-cooldown, hunger, regeneration, stealth, damage-bonus, "
                    + "mining-bonus, golden-hearts, lava-walk", "passive and conditional");
        }
        amounts.add(shown);
        List<Condition> conditions = List.copyOf(conditions(node.child("conditions")));
        effects.forEach(effect -> kept.add(new Ability.Kept(conditions, effect)));
    }

    private Set<Material> blocks(Node node) {
        Set<Material> blocks = node.eachGroup("blocks", lookup::blocks, "a block");
        if (blocks.isEmpty()) {
            node.problem("blocks", "must have at least one entry");
        }
        return blocks;
    }

    /** The effects of an ability, or of something in it that has effects of its own. */
    private List<Action> actions(Node node) {
        List<Action> all = new ArrayList<>();
        for (Node effect : node.children("effects")) {
            List<Condition> conditions = List.copyOf(conditions(effect.child("conditions")));
            List<Action> actions = new ArrayList<>();
            action(effect, conditions, actions);
            effect.reportUnknown();
            // What happens later is also decided later.
            actions.forEach(action -> all.add(conditions.isEmpty() || action instanceof Actions.Later ? action
                    : new Actions.When(conditions, action)));
        }
        return List.copyOf(all);
    }

    private List<Action> requiredActions(Node node) {
        List<Action> actions = actions(node);
        if (actions.isEmpty()) {
            node.problem("effects", "must have at least one effect");
        }
        return actions;
    }

    private void action(Node node, List<Condition> conditions, List<Action> actions) {
        String type = node.requiredText("type");
        switch (type) {
            case "potion-burst" -> actions.add(new Actions.PotionBurst(burst(node)));
            case "heal" -> actions.add(new Actions.Heal(node.requiredNumber("amount", 0, 100)));
            case "blink" -> actions.add(new Actions.Blink(node.requiredNumber("distance", 2, 32),
                    node.flag("ahead", false), node.flag("out-of-sight", false)));
            case "way-back" -> actions.add(new Actions.WayBack(Math.max(20, node.ticks("duration", 100))));
            case "step-behind" -> actions.add(new Actions.StepBehind(node.number("distance", 2, 1, 8),
                    node.number("reach", 16, 2, 64)));
            case "leap" -> actions.add(new Actions.Leap(node.requiredNumber("strength", 0.1, 4),
                    node.flag("flat", false), node.flag("up", false), node.flag("soft", false)));
            case "break-free" -> actions.add(new Actions.BreakFree());
            case "pack" -> {
                double damage = node.number("damage", 4, 0, 100);
                actions.add(new Actions.Pack(node.whole("count", 2, 1, MOST_WOLVES),
                        Math.max(20, node.ticks("duration", 300)), damage,
                        node.number("damage-players", damage, 0, 100), node.number("health", 20, 1, 1024)));
            }
            case "extinguish" -> actions.add(new Actions.Extinguish());
            case "aura" -> actions.add(aura(node));
            case "zone" -> actions.add(zone(node));
            case "later" -> actions.add(new Actions.Later(Math.max(1, node.ticks("delay", 20)), conditions,
                    requiredActions(node)));
            case "mend" -> actions.add(new Actions.Mend(radius(node), node.number("below-health", 1, 0.01, 1),
                    potions(node)));
            case "taunt" -> actions.add(new Actions.Taunt(radius(node)));
            case "endure" -> actions.add(new Actions.Endure(node.requiredNumber("health", 1, 1024)));
            case "rescue" -> actions.add(new Actions.Rescue());
            case "ores" -> actions.add(new Actions.Ores(node.requiredNumber("radius", 1, MAX_ORE_RADIUS),
                    blocks(node), Math.max(20, node.ticks("duration", 100))));
            case "hide" -> actions.add(new Actions.Hide(radius(node), node.ticks("duration", 80)));
            case "sense" -> {
                Set<Actions.SenseTarget> targets = node.options("targets", Actions.SenseTarget.class);
                if (targets.isEmpty()) {
                    node.problem("targets", "must have at least one entry");
                }
                actions.add(new Actions.Sense(radius(node), targets, node.flag("particles", true),
                        node.ticks("glow", 0)));
            }
            case "warn" -> actions.add(new Actions.Warn());
            default -> unknownType(node, type, "potion-burst, heal, blink, way-back, step-behind, leap, extinguish, "
                    + "break-free, aura, zone, later, mend, pack, taunt, endure, rescue, ores, hide, sense, warn",
                    "periodic, triggered and active");
        }
    }

    private Aura aura(Node node) {
        Aura.Who who = node.option("who", Aura.Who.class, Aura.Who.AROUND);
        boolean around = who.isAround();
        double damage = node.number("damage", 0, 0, 10_000);
        Aura.Harm harm = new Aura.Harm(damage, node.number("damage-players", damage, 0, 10_000),
                node.number("damage-bosses", damage, 0, 10_000),
                node.option("damage-type", Harmful.class, Harmful.MAGIC).type, potions(node),
                node.ticks("ignite", 0), node.flag("until-water", false), node.ticks("freeze", 0),
                node.number("knockback", 0, 0, 5), node.ticks("hold", 0),
                node.option("hold-look", Look.class, Look.NONE), node.number("drowning", 0, 0, 100),
                new Aura.Air(around ? node.number("radius-fliers", 0, 1, MAX_RADIUS) : 0, node.ticks("grounded", 0),
                        node.number("pull", 0, 0, 2), node.number("lift", 0, 0, 2),
                        node.number("more-in-the-air", 0, 0, 2)));
        return new Aura(around ? radius(node) : node.number("radius", 1, 1, MAX_RADIUS), who,
                node.option("creatures", Creatures.class, Creatures.ALL),
                node.option("players", Powers.Rivals.class, Powers.Rivals.ALL), node.flag("undead-only", false),
                node.flag("in-peace", false), node.option("at", Place.class, Place.HERE) == Place.START, harm,
                Brushes.read(node, "wave", lookup),
                node.option("bolt", Aura.Bolt.class, null));
    }

    private Zone zone(Node node) {
        Node ground = node.child("ground");
        Zone.Ground look = null;
        if (node.has("ground")) {
            Material block = ground.find("block", name -> Material.matchMaterial(name), "a block");
            if (block != null && !block.isBlock()) {
                ground.problem("block", "must be a block");
            } else if (block != null) {
                look = new Zone.Ground(block.createBlockData(), ground.flag("on-top", false),
                        ground.number("share", 1, 0, 1));
            }
            ground.reportUnknown();
        }
        Node tornado = node.child("tornado");
        Whirls.Whirl whirl = null;
        if (node.has("tornado")) {
            whirl = new Whirls.Whirl(tornado.requiredNumber("height", 2, MAX_HEIGHT),
                    tornado.number("fall-damage-players", 4, 0, 10_000));
            tornado.reportUnknown();
            if (!node.has("effects")) {
                node.problem("effects", "is missing, and nothing else tells the tornado whom to carry");
            }
        }
        int duration = node.ticks("duration", 0);
        if (duration <= 0) {
            node.problem("duration", "is missing");
        }
        int interval = node.ticks("interval", 20);
        if (interval < 10) {
            node.problem("interval", "must be at least 0.5s");
        }
        return new Zone(radius(node), duration, interval, node.flag("follows", false),
                node.flag("only-if-needed", false), node.flag("stops-projectiles", false),
                node.number("damage-reduction", 0, 0, 1), node.each("against", lookup::entity, "an entity"),
                node.number("damage-reduction-others", 0, 0, 1),
                node.number("strikes-back", 0, 0, 100), actions(node), Brushes.read(node, "edge", lookup),
                Brushes.read(node, "mist", lookup), look, whirl);
    }

    private List<PotionEffect> potions(Node node) {
        List<PotionEffect> potions = new ArrayList<>();
        for (Node potion : node.children("potions")) {
            potions.add(burst(potion));
            potion.reportUnknown();
        }
        return List.copyOf(potions);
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
