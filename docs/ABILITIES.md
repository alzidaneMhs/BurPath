# Abilities

How to change or write abilities in `abilities.yml`. [Paths](PATHS.md) lists the ones that BurPath comes with, and
[Looks](CONFIGURATION.md#looks) explains `visuals.yml`, which makes them look the way they do.

```yaml
sun-high-noon:                # The ID. Used by commands and saved in config.yml.
  path: sun
  tier: 4
  type: periodic
  name: High Noon
  description: While you fight, light burns everybody around you.
  replaces: [sun-radiant-pulse]
  interval: 10s
  effects:
    - type: aura
      radius: 14
      damage: 3
      ignite: 4s
```

## Settings

| Setting | Meaning | If missing |
|---|---|---|
| `path` | ID from `paths.yml` | required |
| `tier` | Available from this Tier on, 0 to 5 | 0 |
| `type` | `passive`, `conditional`, `periodic`, `triggered` or `active`, see below | required |
| `name` | Shown to players | required |
| `description` | Shown in menus. Keep it below 75 letters, which are two lines: Minecraft cuts off what does not fit on the screen. `%amount%` is the amount of the first effect, `%amount-2%` of the second | empty |
| `replaces` | Weaker abilities that stop once this one is unlocked | none |
| `effects` | One or more effects, see below | required |
| `conditions` | What must be true, see below | none |
| `below-health` | Only with less than this share of the maximum health | none |
| `trigger` | For `triggered` | required there |
| `every` | For `triggered`: how often the trigger has to happen until it works, at most 20. `every: 3` with the trigger `hit` is every third blow. It only counts while the ability is ready, and begins again after a fight | 1 |
| `cooldown` | For `triggered` and `active` | required there |
| `interval` | For `periodic`, at least `1s` | required there |
| `sound` | Name, volume and pitch: `entity.blaze.shoot 0.7 0.5`. Only the player hears it, except for `active` abilities, which everybody around hears | none |
| `particle` | A particle that needs no color or block | none |
| `permission` | Only for players with this permission | everybody |
| `disabled-worlds` | Not in these worlds | none |
| `pvp` | `false`: it never reaches other players, reduces no damage by them, and their hits do not trigger it | `true` |
| `ignores-regions` | `true`: also works where WorldGuard denies `burpath-abilities` | `false` |
| `enabled` | `false` turns it off | `true` |

Durations are written as `10s`, `2m`, `1h` or `5t` (ticks). Shares go from 0 to 1.

## Types

| Type | When it works | Effects it can use |
|---|---|---|
| `passive` | Always | lasting |
| `conditional` | While all conditions are met. Checked once per second | lasting |
| `periodic` | Every `interval`, if all conditions are met. If it finds nothing to do, it tries again every second | actions |
| `triggered` | When the trigger happens and the conditions are met. Then the cooldown starts | actions |
| `active` | When the player sneaks and presses the key that swaps the hands, F by default | actions |

If no action finds anything to do, for example an aura without anybody around, the cooldown does not start. After a
key press, the player is told so, and how close somebody has to be. Where the player looks only matters for `blink` and
`leap`.

If a player has several active abilities, one key press starts all that are ready. While a player sneaks and has an
active ability, the key does not swap the hands. Without sneaking it does what it always does.

Cooldowns go on while a player is offline. They end when the server restarts.

## Fights

What an ability does to others on its own waits for a fight. That keeps players from hurting each other by accident. Only
the ability types `periodic`, `triggered` and what they do with an `aura` are meant: an `active` ability always works, and
healing, sensing and lasting effects do not wait either.

| A fight begins, or goes on, when | |
|---|---|
| the player hits a creature or player | also from a distance |
| a creature or player hits the player | also from a distance |
| an active ability reaches somebody | for whoever started it, and for every player it reaches |

It is over 10 seconds after the last of these, see `abilities.combat-time` in `config.yml`. Falling, burning and starving
are no fight. Neither is what abilities do on their own, because otherwise two Paths could keep each other awake forever.

In a fight with creatures, what works on its own leaves players alone, except for those who fought with the player a moment
ago. In a fight with a player it reaches everybody around. `balance.only-in-fights` and `balance.pvp.spare-bystanders`
in `config.yml` change this for all abilities, and `in-peace: true` for a single aura.

## Triggers

| Trigger | When |
|---|---|
| `damaged` | The player was hurt by anything and lives |
| `attacked` | The player was hurt by a creature or player, also from a distance, and lives |
| `hit` | The player has hit a creature or player, also from a distance |
| `backstab` | The same as `hit`, but whoever it was did not look at the player |
| `blow` | A creature or player is about to hit the player. If an action works, the blow misses. Not while somebody holds the player |
| `targeted` | A creature starts to hunt the player, also a golem or a wolf |
| `sprint` | The player starts to sprint |
| `fatal` | The player would die from what hurts them. If an action works, they do not. Not for the void and `/kill` |
| `void` | The player falls out of the world. If an action works, that does not hurt them |

## Conditions

| Condition | Example |
|---|---|
| `in-water`, `underwater`, `sneaking`, `sprinting`, `gliding` | `sneaking: true` |
| `wet` | `true`: in water or in the rain |
| `environments` | `[nether, the_end]` |
| `biomes` | `[plains, '#minecraft:is_forest']` |
| `standing-on` | `[snow, '#minecraft:ice']` |
| `below-y`, `above-y` | `40` |
| `min-light`, `max-light` | `12` |
| `out-of-combat` | `10s` without giving or taking damage |
| `fighting` | `true`: only in a [fight](#fights). `false`: only without one |
| `below-health` | `0.4` |
| `any-of` | Other conditions, of which one is enough: `{biomes: [snowy_plains], standing-on: [snow]}` |

Every single effect can have `conditions` as well. The others of the same ability then still work without them.

Quests use the same conditions, see `quests.yml`.

## Lasting effects

| Type | Settings |
|---|---|
| `attribute` | `attribute`, `amount`, `operation`: `add` adds the amount, `share` adds a share of the base value. Not for `max_health`, which belongs into `tiers.yml` |
| `potion` | `effect`, `level` |
| `damage-reduction` | `amount`, and `damage-types`, `attackers` or both. Both must fit |
| `potion-resistance` | `potions`, `amount`: how much sooner they wear off |
| `hold-resistance` | `amount`: how much sooner the player is free when somebody holds them. `holds`: only from these, `ice`, `thorns`, `rock`, `water` or `none`. With `ice`, freezing is shorter, too. `1.0` is immunity |
| `life-steal` | `amount`: the player is healed by this share of the damage that their blows and arrows do to creatures and players |
| `pearl-cooldown` | `amount` |
| `hunger` | `amount`, at most `0.5` |
| `regeneration` | `amount`: how much more a full stomach heals |
| `stealth` | `amount`, at most `0.9`: creatures notice the player from less far away |
| `damage-bonus` | `amount`: `0.25` is 25% more damage by the player, also from a distance and with abilities. `targets`: only to these creatures. `if-target-has`: only while they have one of these potion effects, for example `[darkness, blindness]`. `after-teleport: 3s`: only for so long after a teleport of an ability, an ender pearl or chorus fruit |
| `mining-bonus` | `blocks`, `amount`: breaks these blocks faster |
| `golden-hearts` | `amount` in health points, `refill`: how long they take to come back after some were lost |
| `lava-walk` | No settings. Lava below the player is magma, 3 blocks wide, and turns back a few seconds after they have left |

Several damage reductions multiply: 50% and 20% leave 40% of the damage. Together they never take away more than
`balance.max-damage-reduction` in `config.yml`. Only a single one of `1.0` is immunity, and only if
`balance.allow-immunity` is `true`.

## Actions

| Type | Settings |
|---|---|
| `potion-burst` | `effect`, `level`, `duration` |
| `heal` | `amount` in health points |
| `blink` | `distance`, 2 to 32. A safe place in sight, away from the attacker if possible. With `ahead: true` it goes where the player looks. With `out-of-sight: true` it turns around a corner, if there is one, to where the attacker cannot see the player, and creatures within 40 blocks lose the player |
| `way-back` | `duration`, at least a second. Only after a teleport of the same `active` ability that has worked: until then, the same keys bring the player back to where it began, and the cooldown begins again. Not while they are held or ride, if the place is no longer safe, or from more than 64 blocks away |
| `step-behind` | Only for `attacked` and other triggers with somebody behind them. A safe place in sight, `distance` blocks behind them, 1 to 8, or beside them if there is no room. They can be up to `reach` blocks away, 2 to 64. Not while the player is held, rides or glides. An `aura` with `who: reached` after it is for them, but only if the step has worked |
| `leap` | `strength`, 0.1 to 4. Throws the player to where they look, always a little upwards. With `flat: true` it goes straight ahead, however high the player looks, and with `up: true` straight up. With `soft: true` the fall after it does not hurt, however long it is |
| `break-free` | No settings. Nobody holds the player any longer. An active ability with it can be used while the player is frozen |
| `extinguish` | No settings. The player stops burning |
| `aura` | Does something to everybody around, see [below](#auras) |
| `zone` | An area that stays for a while, see [below](#zones) |
| `later` | `delay` and `effects` of its own, which run after the delay. Its `conditions` are checked then, not before |
| `mend` | `radius`, `below-health`, `potions`. For everybody with less than this share of their health who is not against the player, and for the player if they are hurt at all. That is players who do not fight with the player, pets, and creatures that are not hostile |
| `pack` | `count`, at most 8, `duration`, `damage`, `damage-players`, `health`. Wolves that fight for the player like tamed ones, first against whoever set off the ability. Nobody can breed, lead or keep them, and they are gone when the time is over or the player dies or leaves |
| `taunt` | `radius`. Every creature goes for the player. Those that never fight, such as cows, only stay calm |
| `ores` | `radius`, at most 16, `blocks`, `duration`. The player sees the outline of these blocks through walls, at most 32 |
| `endure` | `health`. Leaves the player with this much health, for the trigger `fatal` |
| `rescue` | No settings. Brings the player back to where they last stood safely, for the trigger `void` |
| `hide` | `radius`, `duration`. Whatever hunts the player loses them, and no creature notices them |
| `sense` | `radius`, `targets`: `creatures`, which is all of them, `hostile`, `animals`, `players`, and `particles`. With `glow: 7s`, what is found glows, which everybody can see |
| `warn` | No settings. Names the attacker, only useful with `targeted` |

`sense` finds players only if `balance.detect-players` is `true`, and never those who sneak or are invisible. It leaves
out the player's own pets. A radius can be at most 48.

### Auras

An aura reaches every creature and every player around: monsters, animals, villagers, golems, fish, calm Endermen, and
whatever else moves on its own. These are safe:

| Who | Why, and how to change it |
|---|---|
| Pets of the player and of players in the same team, and what the player rides | `balance.spare-pets` in `config.yml` |
| Players of the same `/team` | `balance.pvp.spare-teams` in `config.yml` |
| Players where PvP is off, by the game rule or by a region | Minecraft and the region decide |
| Players in creative and spectator mode, and players whom the player cannot see because they vanished | Always |
| Animals, villagers and golems where a region does not let the player hurt them | [WorldGuard](CONFIGURATION.md#worldguard) |
| Armor stands, invulnerable creatures and NPCs of Citizens | Always |

`balance.creatures: hostile` in `config.yml` limits all abilities to monsters and whatever hunts the player. Endermen and
zombified piglins that are calm are then only reached by potion effects, and zombie villagers that are being cured not at
all.

| Setting | Meaning | If missing |
|---|---|---|
| `radius` | How far it reaches | required, except for `attacker`, `victim` and `reached` |
| `who` | `around`, `attacker`: whoever set the ability off, wherever they are, `victim`: whoever the player has hit, for the trigger `hit`, `both`, which is `around` and `attacker`, `reached`: everybody whom earlier effects of this ability have reached, or `new`, which is `around` without those | `around` |
| `creatures` | `all`, `hostile`: only monsters and whatever hunts the player, or `none` | `all` |
| `players` | `all`, `foes`: only those who fought with the player within `abilities.combat-time` of `config.yml`, or `none` | `all` |
| `at` | `here`, or `start`: where the player was when the ability began, for example before a `blink` | `here` |
| `undead-only` | Only the undead | `false` |
| `in-peace` | `true`: works without a [fight](#fights) | `false` |
| `damage` | In health points. Armor only helps against `lightning` and `thorns` | 0 |
| `damage-players`, `damage-bosses` | Another amount for players and for bosses. Those are the Ender Dragon, the Wither, the Warden and the Elder Guardian | `damage` |
| `damage-type` | `magic`, `sonic-boom`, `lightning`, `thorns` or `dragon-breath` | `magic` |
| `potions` | A list such as `[{effect: slowness, level: 2, duration: 5s}]` | none |
| `ignite`, `freeze` | How long | none |
| `until-water` | `true`: they burn until something puts the fire out. Leaving the server does not help | `false` |
| `knockback` | 0 to 5, away from the middle | 0 |
| `pull`, `lift` | 0 to 2 blocks per tick. Wind that draws them to the middle, or throws them up, at most 3 blocks above it. Players with knockback resistance resist it, creatures such as golems do not. It does not move bosses, whoever is held or whoever rides, and does not lift whoever glides | 0 |
| `more-in-the-air` | `0.3` is 30% more damage to whoever has at least one empty block below them | 0 |
| `radius-fliers` | How far it reaches players and hostile creatures in the air, if that is further than `radius`: whoever glides or flies, and whoever is too high for a jump | `radius` |
| `grounded` | For how long players cannot glide, fly or use Riptide. Whoever does falls down without getting hurt, and is no longer pulled down when they land or the time is over. Creatures in the air are only pushed down once | none |
| `hold` | How long they cannot move. Bosses can, but get Slowness IV for as long | none |
| `hold-look` | `none`, `ice`, `thorns`, `rock` or `water`. With `none` and `ice` they cannot hit or use anything either | `none` |
| `drowning` | Damage per second while they cannot move | 0 |
| `wave` | A growing ring as wide as the aura. A particle, a color or [other paint](CONFIGURATION.md#looks): `FLAME` or `'#FFB627'`. `size` changes how large its colored particles are | none |
| `bolt` | `sonic-boom` or `lightning`, drawn for up to ten who are reached. It does no damage itself. Only the first two bolts of lightning can be heard, and with `who: reached` only the first one | none |

`balance.pvp.area-abilities: false` in `config.yml` keeps all auras away from players. To be harder on creatures than on
players, use two auras, one with `players: none` and one with `creatures: none`, as Eternal Dawn does.

Minecraft itself lets the Wither and the Ender Dragon ignore potion effects. Damage is all that they feel.

### Zones

| Setting | Meaning | If missing |
|---|---|---|
| `radius`, `duration` | How large and how long | required |
| `follows` | `true`: it moves with the player | `false` |
| `effects`, `interval` | Actions that run in it again and again, at least `0.5s` apart. Give an aura in it the same radius | none, `1s` |
| `only-if-needed` | `true`: it does not even start if its effects find nothing to do | `false` |
| `damage-reduction`, `against` | How much less the player is hurt inside, and by which creatures only | 0, all |
| `damage-reduction-others` | With `against`: how much less all other creatures and players hurt | 0 |
| `tornado` | `{height: 18, fall-damage-players: 4}`: it carries everybody whom its `effects` have reached so many blocks up, 2 to 64, and around its middle, see [below](#tornadoes) | none |
| `strikes-back` | Damage to whoever hits the player with their hands | 0 |
| `stops-projectiles` | `true`: whatever flies stops in the air. Those of the player fly on | `false` |
| `edge`, `mist` | A particle, a color or [other paint](CONFIGURATION.md#looks) for the edge and for the inside, and `size` | none |
| `ground` | `{block: soul_fire, on-top: true, share: 0.35}`: what the ground looks like, on it or instead of it, and how much of it | none |

The ground and the water around somebody who is held are only shown to players nearby. The world itself never changes.

### Tornadoes

```yaml
- type: zone
  radius: 5
  duration: 3s
  interval: 10t
  tornado: {height: 18, fall-damage-players: 3}
  effects:
    - {type: aura, who: new, radius: 5, damage: 2}
    - {type: aura, who: reached, damage: 2.5, bolt: lightning}
```

- The first aura catches whoever comes near, the second one strikes everybody who is up there, however high that is.
- It stands on the ground, up to 8 blocks below the player.
- It moves no bosses, nobody who is held, and no players with full knockback resistance. Their own damage they get anyway.
- Players and monsters fall out of boats and minecarts, villagers and animals stay in them. Riders go along with their mount.
- Players in it cannot glide, fly, use Riptide or mount anything. An ender pearl or a teleport gets them out.
- When it ends, everybody falls. For players, that fall does at most `fall-damage-players`. Creatures fall like from
  anywhere else, and golems take no damage from falls in Minecraft.

## Names

Damage types, attributes, potion effects, creatures, blocks, biomes and sounds use the names of Minecraft, for
example `mob_attack` or `minecraft:mob_attack`. For damage types, biomes and blocks, `#` starts a tag. Quote it:
`'#minecraft:is_fire'`.
