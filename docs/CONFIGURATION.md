# Configuration

All files are in `plugins/BurPath/`. They are created on the first start and explain every setting.

| File | What is in it | Applied by |
|---|---|---|
| `config.yml` | Selection, disabled worlds and abilities, balance, chat titles, sounds, logging | reload |
| `tiers.yml` | Required levels and rewards of the Tiers | reload |
| `quests.yml` | What players have to do for each Tier | reload |
| `paths.yml` | Names, colors, icons and descriptions of the Paths | reload |
| `abilities.yml` | All abilities, see [Abilities](ABILITIES.md) | reload |
| `titles.yml` | Titles of every Tier | reload |
| `visuals.yml` | What Paths and abilities look like, see [Looks](#looks) | reload |
| `messages.yml` | All texts, for example to translate them | reload |
| `gui.yml` | Icons in the menus | reload |
| `storage.yml` | Where players are saved | restart |
| `integrations.yml` | Other plugins | restart |

`/burpath admin reload` checks all files first. If there is any mistake, nothing changes and you are told the
file, the setting and what is wrong. When the server starts, mistakes are written to the log, a faulty ability
or quest is left out and other faulty settings use their default.

Reloading or changing files never changes the saved Path, Tier or experience of a player.

## Path levels

Every player with a Path has a second experience counter, the Path level.

- Each experience point the player collects counts: from creatures, ores, furnaces, breeding, fishing, trading and
  bottles. The level above the experience bar stays as it is and can be used for enchanting.
- Nothing takes the points away. Dying, enchanting and advancing do not, only an administrator can.
- Whoever chooses a Path starts with the experience they have at that moment.
- A Path level needs as many points as the same level of Minecraft: level 100 is 30,970 points, 200 is 149,720,
  300 is 358,470, 400 is 657,220 and 500 is 1,045,970.

Points that Mending uses for a repair do not count, and neither does experience from commands such as `/xp`. No
points are counted in the worlds of `disabled-worlds`. Experience that comes back counts again: what a player picks
up after dying, and bottles of plugins that store experience. If that is a problem on your server, use
`level-source: minecraft`.

## Quests

A player also has to finish the quest of the next Tier. The menu shows how far they are, and a text above the hotbar
tells about progress. Only the next quest counts, and only what is done after reaching the Tier before it.

```yaml
nether:
  4: {type: kill, text: Defeat %amount% wither skeletons, amount: 50, targets: [wither_skeleton]}
```

The number is the Tier the quest is for. `quests.yml` explains the types. The conditions are the same as for
[abilities](ABILITIES.md#conditions). To remove one quest, delete its entry. To remove all of them, set
`quests: false` in `tiers.yml`.

## Common changes

**Lower requirements**, `tiers.yml`:

```yaml
tiers:
  1:
    level: 50
```

**Use the level above the experience bar**, `tiers.yml`. Dying and enchanting then matter for the Tiers:

```yaml
level-source: minecraft
```

**Use up the levels when advancing**, `tiers.yml`. Only possible with the level above the experience bar. Players see
it before they confirm and afterwards:

```yaml
level-source: minecraft
consume-levels: true
```

**No Speed II**, `tiers.yml`. `1` would be Speed I:

```yaml
tiers:
  2:
    speed: 0
```

**No particles around players at the final Tier**, `config.yml`:

```yaml
presentation:
  final-tier-glow: false
```

**Fewer or more particles**, `config.yml`, from 0.1 to 3. [Looks](#looks) explains how to change single effects:

```yaml
presentation:
  particle-amount: 0.5
```

**No abilities in some worlds**, `config.yml`. All rewards pause there as well, and neither experience nor quests
count:

```yaml
disabled-worlds: [minigames, creative]
```

To keep only one ability out of a world, add `disabled-worlds` to it in `abilities.yml`.

**Weaker in PvP**, `config.yml`. A single ability can ignore players with `pvp: false`:

```yaml
balance:
  pvp:
    damage-reduction-multiplier: 0.25
    melee-damage-multiplier: 0.5
    triggered-abilities: false
```

**When a Path is strongest**, `paths.yml`. The menus show both texts, because players can only choose once. They change
nothing else. An empty text shows nothing:

```yaml
storm:
  strongest: Early game
  style: Hit fast and often. Every third blow calls lightning. Leap in, strike, leap out.
```

**When a Path is awake**, `config.yml`. What a Path does to others on its own, such as the cold of Absolute Winter, only
works while its player fights. That is until 10 seconds after they hit somebody, were hit, or reached somebody with sneak
and F. [Fights](ABILITIES.md#fights) has the details:

```yaml
abilities:
  # How long a fight goes on after the last blow.
  combat-time: 10s
  # "Path of the Frost is awake" above the hotbar.
  fight-messages: true
balance:
  # false: it works all the time, also against whoever only walks by.
  only-in-fights: true
  pvp:
    # false: whoever fights with a zombie also hurts the players next to them.
    spare-bystanders: true
```

**Abilities never touch other players**, `config.yml`. They then only work against creatures:

```yaml
balance:
  pvp:
    area-abilities: false
```

**Abilities leave animals, villagers and golems alone**, `config.yml`. They then only reach monsters and whatever hunts
the player:

```yaml
balance:
  creatures: hostile
```

**One ability leaves them alone**, `abilities.yml`. Abilities that work on their own in a fight are the ones to think about:
whoever fights with a zombie next to a farm kills the farm as well. They are Eternal Dawn, Dead Silence, Primordial Bloom,
Worldshaker and Absolute Winter, all of Tier 5, and Radiant Pulse and High Noon.
Add `creatures: hostile` below `type: aura`, and `players: foes` for only those who fought with the player a moment ago:

```yaml
frost-absolute-winter:
  effects:
    - type: aura
      radius: 8
      creatures: hostile
      players: foes
```

**Friends do not hurt each other**: put them into the same team. Their pets are safe as well:

```
/team add friends
/team join friends <player>
```

Everybody in one team means that no ability reaches any player. If another plugin puts all players into the same team, for
example for its name tags, set `balance.pvp.spare-teams: false`.

**Nothing finds players through walls**, `config.yml`. The Echo then only feels creatures:

```yaml
balance:
  detect-players: false
```

**Turn an ability off at once**, for example because it causes trouble:

```
/burpath admin disable end-rift-step
```

This works immediately, for everybody and after restarts. `/burpath admin enable` undoes it. The administrator
menu has the same switches.

**Other items for the Tiers in the menus**, `paths.yml`. Six items, for Tier 0 to 5. Without this setting, a Path
of BurPath uses its normal items and your own Path uses its `icon`:

```yaml
sun:
  tier-icons: [TORCH, GLOWSTONE_DUST, FIRE_CHARGE, BLAZE_POWDER, GOLD_BLOCK, TOTEM_OF_UNDYING]
```

The marks below them, which show the Tiers a player has reached, are `tier-mark-...` in `gui.yml`.

**Add a Path**: add an entry to `paths.yml`, one with the same ID to `titles.yml` with all Tiers from 0 to 5,
abilities to `abilities.yml` and, if you like, quests to `quests.yml` and looks to `visuals.yml`. The titles of Tier 4 and 5 must
contain the word Beyonder.

**Remove a Path**: set `selectable: false` in `paths.yml`. Players who have it keep it. If you delete the
entry instead, they stay saved but get nothing until it is back or you give them another Path.

## Looks

`visuals.yml` decides what Paths and abilities look like. Nothing in it changes what they do, so you can try anything.
`/burpath admin reload` applies it, and the next key press shows the result.

Under `paths:`, every Path has:

| Setting | Meaning |
|---|---|
| `symbol` | In front of its name in menus and titles. Use one that the font of Minecraft has |
| `accent` | The color in which its name ends. It begins with the `color` of `paths.yml` |
| `advance`, `final` | Shapes for choosing the Path or reaching a Tier, and for reaching the final one |
| `motes` | The lights that circle around players at the final Tier. Every entry is one of them, `[]` is none |

Under `abilities:`, every ability can have `cast`, shapes around the player, and `hit`, shapes at everybody it reaches. An
ability that is missing here still has the `sound`, `particle`, `wave`, `edge` and `mist` of `abilities.yml`. A shape is
one entry of such a list:

```yaml
abilities:
  frost-frost-nova:
    cast:
      - {shape: sigil, blocks: [blue_ice, snow_block], radius: 5, rays: 6, twigs: true, spin: 40, duration: 60t}
      - {shape: ring, paint: '#FFFFFF #7FD4FF', radius: 8, duration: 12t, delay: 2t}
    hit:
      - {shape: puff, paint: SNOWFLAKE, points: 20, spread: 0.5}
```

**All shapes** can have `delay`, `at-start: true` if they are where the player was at first, for example before a
teleport, and `follows: true` if they go with the player or the creature.

Paths have `advance`, `final` and `fight`, which is shown when a player begins to fight. Abilities have `cast`, `hit`, and
`charge`, which is shown each time that an ability with `every` comes closer to working. For an ability with `way-back`, it
marks the place where the player can return to, and for a zone with a `tornado` the place where that one stands.

**Shapes of particles** need `paint`:

| `paint` | Example |
|---|---|
| A particle without further settings | `SNOWFLAKE` |
| A color, or two that blend into each other | `'#FFB627'`, `'#FFF1C0 #FF6A2B'` |
| A flash of light with a color | `'flash #FFE3A3'` |
| Crumbs of a block | `'block blue_ice'` |

With colors, `size` is how large the particles are, from 0.1 to 4. The same paint works for `wave`, `edge` and `mist` in
`abilities.yml`.

| Shape | What it is | Settings and their defaults |
|---|---|---|
| `ring` | A circle that grows | `radius` 4, `from` 0.5, `height` 0.2, `rise` 0: how much higher it ends, `duration` 8t |
| `burst` | Particles that fly away from the middle | `points` 40, `speed` 0.4, `lift` 0: how much they go up, `ball` false: in all directions, `height` 0.3 |
| `helix` | Lines that wind upwards | `radius` 1, `end-radius` as `radius`, `height` 2.4, `strands` 2, `turns` 1.5, `duration` 20t |
| `funnel` | A tornado that turns and sways | `radius` 1: at the ground, `end-radius` 5: at the top, `height` 12, `points` 10 per tick, `strands` 3, `spin` 1.5 turns per second, `duration` 60t |
| `dome` | Half a ball around the place | `radius` 4, `points` 40, `duration` 20t |
| `fall` | Falls from above like snow | `radius` 4, `height` 4, `points` 40 per second, `duration` 40t |
| `gather` | Streaks of light that fly to the middle | `radius` 4, `points` 30, `duration` 16t, `outward` false. Its paint is one color |
| `streak` | A line from where the player was | `gap` 0.4 |
| `trail` | Particles that stay behind | `points` 3, `spread` 0.25, `duration` 20t. Only useful with `follows` |
| `arc` | A bolt from the player to the creature | `from-sky` false: it comes from above, `jag` 0.4: how crooked, `duration` 6t |
| `puff` | A small cloud | `points` 1, `spread` 0, `speed` 0, `height` 1 |

**Shapes of blocks** need `blocks`, a list such as `[blue_ice, packed_ice]`. They are only drawn: nobody can walk against
them, break them or keep them. With `bright: true` they glow in the dark.

| Shape | What it is | Settings and their defaults |
|---|---|---|
| `sigil` | A magic circle on the ground. The first block is for the circles, the second one for what is in them | `radius` 3, `rings` 1, `corners` 0: a star with so many, `skip` 2: how pointed the star is, `rays` 0, `twigs` false: like a snowflake, `spin` 0 degrees per second, `width` 0.08, `height` 0.06, `duration` 40t, `bright` true |
| `spikes` | Crystals, rocks or roots that shoot out of the ground | `radius` 3, `count` 8, `height` 1.4, `width` 0.35, `lean` 20 degrees outwards, less than 0 is inwards, `duration` 30t |
| `surge` | A wall that rolls outwards like a wave | `radius` 5, `height` 1.2, `count` 16, `duration` 14t |
| `orbit` | Blocks that circle around | `radius` 1.5, `count` 4, `height` 1, `block-size` 0.4, `tall` 1: how much higher than wide, `spin` 120, `duration` 60t |
| `wings` | Two wings at the back that open and beat. The blocks take turns from the lowest feather to the highest | `size` 1.8: the longest feather, `count` 5 feathers for each wing, `height` 1.3, `beat` 8t: one movement up or down, `duration` 60t, `bright` true. Best with `follows` |
| `pillar` | A pillar of light. The first block is the core, the second one what is around it, best of glass | `radius` 0.4, `height` 10, `duration` 24t, `bright` true |
| `debris` | Pieces that fly apart | `radius` 3, `count` 10, `height` 1.5, `block-size` 0.35, `duration` 18t |

`sound` is the last shape: `{shape: sound, sound: item.totem.use 0.7 1.2}`. Everybody around hears it.

**If players have slow computers,** lower `particle-amount` in `config.yml`. Everybody can also turn particles down in the
video settings of Minecraft, which BurPath respects. The plugin itself only shows effects to players within 48 blocks,
draws at most 600 blocks at a time, and gives every effect fewer particles and moves blocks less often while
very many of them run at once.
`particles: false` turns all of it off, except for the ice, thorns and water around somebody who is held, because players
have to see those.

## Commands

`/bp` is short for `/burpath`.

| Command | Permission | What it does |
|---|---|---|
| `/burpath` | `burpath.use` | Your profile, or the selection without a Path |
| `/burpath choose` | `burpath.use` | Choose a Path |
| `/burpath profile [player]` | `burpath.profile`, `burpath.profile.others` | A profile. Also for players who are offline |
| `/burpath abilities` | `burpath.profile` | Your abilities and cooldowns |
| `/burpath progress` | `burpath.use` | What the next Tier needs and gives |
| `/burpath guide` | `burpath.use` | A book that explains Paths, abilities, Tiers and quests |
| `/burpath top` | `burpath.top` | The ten players who got furthest: first by Tier, then by Path level |
| `/burpath help` | `burpath.use` | The commands you can use |
| `/burpath admin` | `burpath.admin` | Administrator menu |
| `/burpath admin setpath <player> <path>` | `burpath.admin.setpath` | Set the Path. The Tier stays |
| `/burpath admin settier <player> <tier>` | `burpath.admin.settier` | Set the Tier, without needing levels or quests |
| `/burpath admin setlevel <player> <level>` | `burpath.admin.setlevel` | Set the Path level |
| `/burpath admin setquest <player> <done>` | `burpath.admin.setquest` | Set how much of the next quest is done |
| `/burpath admin reset <player>` | `burpath.admin.reset` | Remove Path, Tier, Path level and quest. Has to be confirmed within 30 seconds |
| `/burpath admin disable <ability>` | `burpath.admin.abilities` | Turn an ability off for everybody |
| `/burpath admin enable <ability>` | `burpath.admin.abilities` | Turn it on again |
| `/burpath admin reload` | `burpath.admin.reload` | Reload the configuration |

Everybody has `burpath.use`, `burpath.profile`, `burpath.profile.others` and `burpath.top`. Operators have the
others, and `burpath.admin` includes all of them. A player without `burpath.use` gets no abilities and no rewards.

Players cannot change or give back their Path. Only `setpath` and `reset` can, and both are for administrators.

## How players learn about it

- New players get an introduction with three steps and buttons in the chat, and the selection opens. The same happens
  every time they join until they have chosen.
- Whoever closes the selection without choosing is told how to open it again.
- After choosing, players are told how to go on.
- `/burpath guide` and the book in the selection open the guide.

All of it is in `messages.yml`: `introduction`, `how-to-choose`, `pending`, `next-steps` and `guide`. Set a text to
`''` to turn it off. The levels in the guide come from `tiers.yml`.

## Updating

Stop the server, copy the folder `plugins/BurPath/`, replace the jar and start.

**Your files.** A file that you have never changed is replaced by the one of the new version, and the log says so. A
file that you have changed stays exactly as it is:

- `tiers.yml`, `config.yml`, `gui.yml`: settings that are missing use their default. Your levels stay. If you had
  turned on `consume-levels` or `level-rule: exact`, you keep the level above the experience bar.
- `visuals.yml`: effects that are missing are not added. What an ability of BurPath looks like is only in this file.
- `messages.yml`: new texts are taken from the plugin. Texts that exist in your file stay, also where the plugin now
  says something else, for example the guide.
- `abilities.yml`: new abilities are **not** added. The log lists them. Copy them from `abilities.yml` in the jar,
  which is a ZIP file, or rename your file, start the server and move your changes into the new one.

**Your players.** Path and Tier stay, also if the Tiers need higher levels than before. Players from before Path levels
existed get theirs when they join: their experience at that moment, but at least what their Tier needs. Their next quest
starts at zero.

`burpath.db` is copied to `burpath.db.v1.bak` before it is changed. To go back to the earlier build, stop the server
and restore the folder you copied. The earlier build cannot read the new files.

## Titles in chat

BurPath puts the title in front of the format of your chat plugin. If that plugin does not use Paper's chat
event, the title does not appear. Then set `titles.chat-prefix` to `false` and use a placeholder.

## Placeholders

With PlaceholderAPI installed. They are empty for players without a Path and for players who are offline.

| Placeholder | Example |
|---|---|
| `%burpath_path%`, `%burpath_path_colored%` | Path of the Sun |
| `%burpath_path_id%` | sun |
| `%burpath_tier%` | 4 |
| `%burpath_title%`, `%burpath_title_colored%` | Solar Beyonder |
| `%burpath_title_short%`, `%burpath_title_short_colored%` | Solar Beyonder |
| `%burpath_level%` | 460 (the Path level) |
| `%burpath_next_level%` | 500 |
| `%burpath_levels_missing%` | 40 |
| `%burpath_quest%` | Defeat the Wither |
| `%burpath_quest_done%`, `%burpath_quest_amount%` | 0, 1 |

## WorldGuard

BurPath adds the region flag `burpath-abilities`. Abilities are allowed unless you deny them:

```
/rg flag <region> burpath-abilities deny
```

Health, speed, mining speed and melee damage of the Tiers stay. To keep a single ability working there, add
`ignores-regions: true` to it. Rift abilities also respect the flags `enderpearl` and `entry`.
Abilities reach other players only where both may fight (`pvp`). They reach animals, villagers and golems only where the
player may hurt them, which is where they may build or where `damage-animals` allows it, and never where `burpath-abilities`
is denied. Monsters can be hurt everywhere. Lava only turns to magma where the player may build.

## Data and backups

Players are saved in `plugins/BurPath/data/burpath.db`, an SQLite file. It has the Path, the Tier, when both
were reached, the experience, the quest, and a history of every change with who made
it. `logs/` has the same history as text, one file per month. The history stays when a player is reset.

**Backup:** stop the server and copy the folder `plugins/BurPath/`.

**Restore:** stop the server, replace the folder with the copy and start it again. Do not replace
`burpath.db` while the server is running.

If a new version of BurPath changes the format of the file, it first copies it to `burpath.db.v<number>.bak`
beside it. An older BurPath refuses to open a file of a newer one, instead of damaging it.

Paths and Tiers are saved at once. Experience and quests are saved every minute, when a player leaves and when the
server stops. After a crash, up to a minute of them can be missing.

**If something fails:** when a change cannot be saved, it does not happen, and levels that were taken are given
back. Experience and quests that cannot be saved are tried again every minute, and the log says each time what is
missing. When a player cannot be loaded, BurPath gives them nothing and does not treat them as new; it tries again
every 30 seconds. When the file cannot be opened at all, BurPath stays off and says why in the log.
