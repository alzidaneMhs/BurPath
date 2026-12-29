# Abilities

How to change or write abilities in `abilities.yml`. [Paths](PATHS.md) lists the ones that BurPath comes with.

```yaml
sun-high-noon:                # The ID. Used by commands and saved in config.yml.
  path: sun
  tier: 4
  type: periodic
  name: High Noon
  description: A stronger pulse with a wider reach.
  replaces: [sun-radiant-pulse]
  interval: 16s
  effects:
    - type: aura
      radius: 14
      undead-only: true
      ignite: 3s
```

## Settings

| Setting | Meaning | If missing |
|---|---|---|
| `path` | ID from `paths.yml` | required |
| `tier` | Available from this Tier on, 0 to 5 | 0 |
| `type` | `passive`, `conditional`, `periodic` or `triggered`, see below | required |
| `name` | Shown to players | required |
| `description` | Shown in menus. `%amount%` is the amount of the first effect, `%amount-2%` of the second | empty |
| `replaces` | Weaker abilities that stop once this one is unlocked | none |
| `effects` | One or more effects, see below | required |
| `conditions` | What must be true, see below | none |
| `below-health` | Only with less than this share of the maximum health | none |
| `trigger`, `cooldown` | For `triggered` | required there |
| `interval` | For `periodic`, at least `1s` | required there |
| `sound` | Name, volume and pitch: `entity.blaze.shoot 0.7 0.5`. Only the player hears it | none |
| `particle` | A particle that needs no color or block | none |
| `permission` | Only for players with this permission | everybody |
| `disabled-worlds` | Not in these worlds | none |
| `pvp` | `false`: no damage reduction against players, and hits by players do not trigger it | `true` |
| `ignores-regions` | `true`: also works where WorldGuard denies `burpath-abilities` | `false` |
| `enabled` | `false` turns it off | `true` |

Durations are written as `10s`, `2m`, `1h` or `5t` (ticks). Shares go from 0 to 1.

## Types

| Type | When it works | Effects it can use |
|---|---|---|
| `passive` | Always | lasting |
| `conditional` | While all conditions are met. Checked once per second | lasting |
| `periodic` | Every `interval`, if all conditions are met | actions |
| `triggered` | When the trigger happens and the conditions are met. Then the cooldown starts | actions |

An action that finds nothing to do, for example an aura without creatures around, does not start the cooldown.
Cooldowns go on while a player is offline. They end when the server restarts.

## Triggers

| Trigger | When |
|---|---|
| `damaged` | The player was hurt by anything and lives |
| `attacked` | The player was hurt by a creature or player, also from a distance, and lives |
| `targeted` | A hostile creature starts to hunt the player |
| `sprint` | The player starts to sprint |

## Conditions

| Condition | Example |
|---|---|
| `in-water`, `underwater`, `sneaking`, `sprinting` | `sneaking: true` |
| `environments` | `[nether, the_end]` |
| `biomes` | `[plains, '#minecraft:is_forest']` |
| `standing-on` | `[snow, '#minecraft:ice']` |
| `below-y` | `40` |
| `min-light`, `max-light` | `12` |
| `out-of-combat` | `10s` without giving or taking damage |
| `below-health` | `0.4` |

## Lasting effects

| Type | Settings |
|---|---|
| `attribute` | `attribute`, `amount`, `operation`: `add` adds the amount, `share` adds a share of the base value. Not for `max_health`, which belongs into `tiers.yml` |
| `potion` | `effect`, `level` |
| `damage-reduction` | `amount`, and `damage-types`, `attackers` or both. Both must fit |
| `potion-resistance` | `potions`, `amount`: how much sooner they wear off |
| `pearl-cooldown` | `amount` |
| `hunger` | `amount`, at most `0.5` |
| `regeneration` | `amount`: how much more a full stomach heals |
| `stealth` | `amount`, at most `0.9`: creatures notice the player from less far away |

Several damage reductions multiply: 50% and 20% leave 40% of the damage. Together they never take away more than
`balance.max-damage-reduction` in `config.yml`. Only a single one of `1.0` is immunity, and only if
`balance.allow-immunity` is `true`.

## Actions

| Type | Settings |
|---|---|
| `potion-burst` | `effect`, `level`, `duration` |
| `heal` | `amount` in health points |
| `blink` | `distance`, 2 to 32. A safe place in sight, away from the attacker if possible |
| `aura` | `radius`, and any of `potions`, `ignite`, `freeze`, `knockback`, `undead-only` |
| `hide` | `radius`, `duration`. Hostile creatures lose the player and do not notice them |
| `sense` | `radius`, `targets`: `hostile`, `animals`, `players`, and `particles` |
| `warn` | No settings. Names the attacker, only useful with `targeted` |

An aura only affects hostile creatures: never players, pets, animals or villagers. `sense` finds players only if
`balance.detect-players` is `true`, and never those who sneak or are invisible. A radius can be at most 48.

## Names

Damage types, attributes, potion effects, creatures, blocks, biomes and sounds use the names of Minecraft, for
example `mob_attack` or `minecraft:mob_attack`. For damage types, biomes and blocks, `#` starts a tag. Quote it:
`'#minecraft:is_fire'`.
