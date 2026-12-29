# Configuration

All files are in `plugins/BurPath/`. They are created on the first start and explain every setting.

| File | What is in it | Applied by |
|---|---|---|
| `config.yml` | Selection, disabled worlds and abilities, balance, chat titles, sounds, logging | reload |
| `tiers.yml` | Required levels and rewards of the Tiers | reload |
| `paths.yml` | Names, colors, icons and descriptions of the Paths | reload |
| `abilities.yml` | All abilities, see [Abilities](ABILITIES.md) | reload |
| `titles.yml` | Titles of every Tier | reload |
| `messages.yml` | All texts, for example to translate them | reload |
| `gui.yml` | Icons in the menus | reload |
| `storage.yml` | Where players are saved | restart |
| `integrations.yml` | Other plugins | restart |

`/burpath admin reload` checks all files first. If there is any mistake, nothing changes and you are told the
file, the setting and what is wrong. When the server starts, mistakes are written to the log, a faulty ability
is left out and other faulty settings use their default.

Reloading or changing files never changes the saved Path or Tier of a player.

## Common changes

**Lower requirements**, `tiers.yml`:

```yaml
tiers:
  1:
    level: 30
```

**Use up the levels when advancing**, `tiers.yml`. Players see it before they confirm and afterwards:

```yaml
consume-levels: true
```

**No Speed II**, `tiers.yml`. `1` would be Speed I:

```yaml
tiers:
  2:
    speed: 0
```

**No abilities in some worlds**, `config.yml`. All rewards pause there as well:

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
and abilities to `abilities.yml`. The titles of Tier 4 and 5 must contain the word Beyonder.

**Remove a Path**: set `selectable: false` in `paths.yml`. Players who have it keep it. If you delete the
entry instead, they stay saved but get nothing until it is back or you give them another Path.

## Commands

`/bp` is short for `/burpath`.

| Command | Permission | What it does |
|---|---|---|
| `/burpath` | `burpath.use` | Your profile, or the selection without a Path |
| `/burpath choose` | `burpath.use` | Choose a Path |
| `/burpath profile [player]` | `burpath.profile`, `burpath.profile.others` | A profile. Also for players who are offline |
| `/burpath abilities` | `burpath.profile` | Your abilities and cooldowns |
| `/burpath progress` | `burpath.use` | What the next Tier needs and gives |
| `/burpath guide` | `burpath.use` | A book that explains Paths, abilities and Tiers |
| `/burpath help` | `burpath.use` | The commands you can use |
| `/burpath admin` | `burpath.admin` | Administrator menu |
| `/burpath admin setpath <player> <path>` | `burpath.admin.setpath` | Set the Path. The Tier stays |
| `/burpath admin settier <player> <tier>` | `burpath.admin.settier` | Set the Tier, without needing levels |
| `/burpath admin reset <player>` | `burpath.admin.reset` | Remove Path and Tier. Has to be confirmed within 30 seconds |
| `/burpath admin disable <ability>` | `burpath.admin.abilities` | Turn an ability off for everybody |
| `/burpath admin enable <ability>` | `burpath.admin.abilities` | Turn it on again |
| `/burpath admin reload` | `burpath.admin.reload` | Reload the configuration |

Everybody has `burpath.use`, `burpath.profile` and `burpath.profile.others`. Operators have the others, and
`burpath.admin` includes all of them. A player without `burpath.use` gets no abilities and no rewards.

## How players learn about it

- New players get an introduction with three steps and buttons in the chat, and the selection opens. The same happens
  every time they join until they have chosen.
- Whoever closes the selection without choosing is told how to open it again.
- After choosing, players are told how to go on.
- `/burpath guide` and the book in the selection open the guide.

All of it is in `messages.yml`: `introduction`, `how-to-choose`, `pending`, `next-steps` and `guide`. Set a text to
`''` to turn it off. The levels in the guide come from `tiers.yml`.

Texts you already have in `messages.yml` are never changed by a new version. To get all texts of the new version,
stop the server, delete the file and start again.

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
| `%burpath_next_level%` | 400 |
| `%burpath_levels_missing%` | 90 |

## WorldGuard

BurPath adds the region flag `burpath-abilities`. Abilities are allowed unless you deny them:

```
/rg flag <region> burpath-abilities deny
```

Health, speed, mining speed and melee damage of the Tiers stay. To keep a single ability working there, add
`ignores-regions: true` to it. Rift abilities also respect the flags `enderpearl` and `entry`.

## Data and backups

Players are saved in `plugins/BurPath/data/burpath.db`, an SQLite file. It has the Path, the Tier, when both
were reached, and a history of every change with who made it. `logs/` has the same history as text, one file per
month. The history stays when a player is reset.

**Backup:** stop the server and copy the folder `plugins/BurPath/`.

**Restore:** stop the server, replace the folder with the copy and start it again. Do not replace
`burpath.db` while the server is running.

If a new version of BurPath changes the format of the file, it first copies it to `burpath.db.v<number>.bak`
beside it. An older BurPath refuses to open a file of a newer one, instead of damaging it.

**If something fails:** when a change cannot be saved, it does not happen, and levels that were taken are given
back. When a player cannot be loaded, BurPath gives them nothing and does not treat them as new; it tries again
every 30 seconds. When the file cannot be opened at all, BurPath stays off and says why in the log.
