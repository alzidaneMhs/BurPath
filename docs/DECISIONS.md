# Decisions

What the specification left open or stated in two ways, and what was done.

## Build

| Item | Value |
|---|---|
| Minecraft | 1.21.11 |
| Bytecode | Java 21 |
| Build JDK | 25 |
| Gradle | 9.9.4 (wrapper, checksum pinned) |
| Main class | `io.github.azenenen.burpath.BurPathPlugin` |
| Dependencies | None in the jar. The SQLite driver is part of Paper. JUnit, MockBukkit and ByteBuddy for tests only |

## Left out of version 1

- **MySQL and MariaDB.** Section 10 calls them optional, section 18 lists them as a future update. The storage is
  behind an interface, so they can be added.
- **Cosmetic aura, selected title and cosmetic settings.** Section 5.8 and 10 call them optional, section 18 lists
  auras as a future update.
- **Weapon and enchantment synergies** with Akashic and BurEnchant. BurPath only makes sure that enchantments do not
  get the melee bonus. Akashic's API does not tell whether an ability is running, so there is nothing to ask it.
- **Titles above the head and in the tab list.** Other plugins usually own those. Placeholders cover it.
- Ceremonies, parties and artifacts, as section 18 asks.

## Added after the specification

The owner asked for these, although section 18 lists some of them for later: Path levels, quests, active abilities,
particles at the final Tier, the list of who got furthest, and more help in fights for the Echo and the Tide.

- **A Path is for good.** The owner decided that players can never change it, not even once and not for a price. There is
  no item, no command and no setting for it. Administrators have `setpath` and `reset` for mistakes.
- **Path levels replace the level above the experience bar.** That level drops with every death and every enchantment, so
  the Tiers punished playing. The owner asked for 100 more levels for each Tier, so the last one needs 1,045,970 points.
  `level-source: minecraft` counts the level above the experience bar instead.
- **Players from before** start with their experience, but at least with what their Tier needs. Nobody loses a Tier.
- **Active abilities use sneak and F,** because this needs no item, no command and no resource pack, and nothing useful is
  lost: swapping still works without sneaking.
- **Abilities reach every creature and every player.** The owner asked for literally all of them. Before, only monsters and
  players in a fight were reached, and an ability seemed to need a zombie. The price is that a fight also hurts farm animals
  and villagers close to it. What works on its own is weaker for players: Dead Silence holds them for 3 seconds instead of 5,
  Eternal Dawn burns them for 4 seconds instead of all the time, and Absolute Winter takes half a heart instead of four.
  `creatures` and `players` can limit all abilities or a single one.
- **A Path sleeps until its player fights.** The owner does not want anybody to get into a fight by accident, now that every
  Path is strong. It wakes up when the player hits somebody, is hit, or reaches somebody with the key, and sleeps again 10
  seconds after the last blow. What a Path does on its own does not count, because two of them would never stop.
- **A fight with a zombie leaves other players alone.** The owner asked for a Path that hits everybody once it is awake, and
  also for no fights by accident. A friend next to somebody who defends themself against a zombie would be hit without
  either of them wanting it, so players are only reached in fights with players. `spare-bystanders: false` changes it.
- **The Sun is the answer to the Frost.** The owner found the Frost too strong and wanted the Sun to change, not the Frost.
  Ice melts sooner for the Sun, Solar Flare works from inside a block of ice and breaks it, and the Phoenix brings its player
  back from death once in five minutes.
- **The Phoenix saves from the blow instead of bringing back the dead.** Items, levels and the place stay as they are, no
  death is counted, and other plugins see no death that did not happen.
- **Stone, Wild and Echo got answers to blows instead of higher numbers.** Friends of the owner found them dull. The ground
  quakes and holds whoever hits the Stone, wolves and thorns fight for the Wild, and the blows of the Echo resound while some
  of those against it miss.
- **Every Path has its time.** The owner wants some to be strongest early, some in the middle and some late, each with its
  own way to play. `strongest` and `style` in `paths.yml` tell players before they choose, because they can only choose once.
- **The Storm is for the early game.** It had nothing to hurt anybody with before Tier 5. Now every third blow is lightning
  from Tier 1 on, and Thunder Leap strikes twice. Most of it does not grow with the Tiers, while other Paths catch up.
- **The lightning of the Storm ignores armor.** With the damage of real lightning, diamond armor left almost nothing of it,
  and numbers that are felt through diamond would kill a player without armor with one key press.
- **The Nether is about wounds.** It hits harder the less health is left, and its blows wither. Purgatory was all it had for
  a fight, so it fell behind after Tier 2.
- **The End steps behind whoever hits it.** This is an idea of the owner: every 3 seconds, 2 blocks behind the attacker. Alone it
  changed little, because an attacker has to wait for their next blow anyway. That is why blows from behind hurt more. The
  attacker can be 12 blocks away, less than what the rift reaches, so that an arrow does not bring a player back who has just
  got away. Whoever sneaks stays where they are, for example on a bridge.
- **Tide and Void only became a little stronger,** as the owner wanted, but both had nothing for a normal fight on land. Now
  their blows do something: they crash like a wave, or darken the eyes. The Void hits harder whoever is in the dark. In water,
  the Tide wins about three of four duels at Tier 3 and all of them at Tier 5.
- **The golden hearts of the Nether are for everywhere.** They were only there in the Nether, where players rarely fight.
- **The numbers come from simulated duels.** Two players with diamond armor and a sword fought thousands of times with the
  real code of the plugin on the simulated server. How many of their duels against all nine other Paths they win, in percent:

  | Tier | Sun | Tide, on land | Echo | End | Nether | Wild | Stone | Storm | Frost | Void |
  |---|---|---|---|---|---|---|---|---|---|---|
  | 1 | 45 | 36 | 44 | 34 | 52 | 72 | 59 | 65 | 48 | 45 |
  | 2 | 50 | 53 | 36 | 51 | 54 | 52 | 68 | 64 | 26 | 47 |
  | 3 | 44 | 37 | 58 | 64 | 66 | 40 | 65 | 58 | 22 | 49 |
  | 4 | 39 | 46 | 56 | 57 | 63 | 34 | 69 | 59 | 18 | 61 |
  | 5 | 51 | 26 | 82 | 58 | 56 | 52 | 52 | 26 | 56 | 41 |

  Before the End, Nether, Tide and Void became stronger, the End won 8 to 20 percent, the Tide 3 at Tier 5 and the Void 11.
  Everybody else wins less often than before because of that, above all the Frost at Tiers 3 and 4.
  The owner wants to leave the Frost like that, because it is a Path for the late game.
  The Echo won 53 percent at Tier 5 before Dead Silence became a second longer. The owner knows the difference and wants to
  keep it every 6 seconds. With `interval: 8s` it would win about 58 percent.

  The simulation knows no terrain, no bows and no skill, and a few percent more or less are chance. It only shows large
  differences.
- **The Stone was measured too well at first.** In the first simulation, everybody kept hitting it during Bulwark, which
  strikes back. When most of them back off, as players do, it lost nearly all duels at Tier 5 against the Paths that are
  strong there. Worldshaker, Living Mountain and Unbroken became stronger because of that.
- **Pets, mounts and the own team are safe,** each with a setting. An ability that nobody can stop would kill the player's
  dog within seconds, and the team is the only way in which friends can stay close to each other.
- **What protected against some creatures protects a little against everybody.** Pressure Hide, Old Grudge, Sovereign of Ash,
  Purgatory and Underworld King would otherwise be useless against players. They are still best against their old enemies.
- **Bosses cannot be held, but get much slower.** Without its own mind, the Ender Dragon would get stuck in its fight.
- **Shatter Note kills creatures with one blow, but not players and bosses.** The owner asked for one blow. For players it
  is 5 hearts, as much as the Warden, because a fight that ends with one key press is none, and for bosses 15 hearts.
  `damage-players` and `damage-bosses` change that.
- **Ice, thorns, water, fire and the ground of zones are not real blocks.** Nothing can be stolen, burn down, flood a
  house or stay behind. Only the magma of Underworld King is real, because players have to stand on it.
- **The Path of the Stone is the best at defense.** It was a little of everything before. It now takes less from every
  blow, protects others by drawing creatures away from them, strikes back and survives one deadly blow.
- **Blocks of effects are moved as seldom as possible.** In a simulated fight of 30 players and 100 monsters, moving them took
  a quarter of all time, and everybody around has to be told about each movement. While a player stands still, blocks now move
  about once per second, and from 400 blocks on half as often. The game of every player draws the way in between.
- **Random tests look for what nobody thinks of.** Eight players fought, died, left, changed worlds and Paths in random order
  for more than 100,000 ticks, and settings were broken in random places 1,700 times. That found one mistake: the Speed of the
  Path stayed hidden below a stronger potion when it should have gone, and came back when the potion ended.
- **Every player has their own tick.** The plugin looks at each player once per second, but not at all of them at once. With
  20 fighting players and 100 creatures, the longest tick in the simulation became three times shorter.
- **What abilities look like has its own file.** `visuals.yml` cannot change what they do, so nobody breaks the balance by
  trying out colors, and a mistake in it never stops an ability.
- **Large shapes are block displays, not particles.** The game of every player moves them on its own, so a pillar or a
  magic circle needs a few packets instead of hundreds per second, and it looks solid. They are never saved with the world.
- **Effects are only sent to players nearby,** and not forced on them: the particle setting of Minecraft counts.
- **At most two bolts of lightning make thunder** when an ability strikes many. Ten at once were only loud.
- **Quests count from zero for every Tier** and only in survival and adventure mode. Mining with Silk Touch does not
  count, because the same block could be used again and again.

## Rules

- **All rewards are derived from the saved Path and Tier.** They are not handed out once and remembered, but
  calculated again on joining, after dying and after changes. Doing it twice has no effect, so nothing can stack.
- **Saved first, then applied.** A choice or advancement counts once it is in the file. The storage compares with what
  is saved at that moment, so two clicks or an administrator at the same time cannot raise a Tier twice.
- **Changing the Path keeps the Tier.** Only administrators can do it. `settier` lowers it if you want that.
- **`max-tier` does not change saved Tiers.** Players above it are treated as if they were at it.
- **Speed II is a reward for every Path,** as in section 5.5. The Path of the Storm has its own speed on top, so that
  Tier 2 is still something special for it.
- **The melee bonus counts once per swing.** It is weaker if the swing was not charged, like the damage of weapons in
  Minecraft. Sweeping hits, arrows and damage by plugins get none; `melee-damage.additional-causes` changes that.
- **Fire immunity** of the Sun is on, because section 4.1 describes it. `balance.allow-immunity` turns it off.
- **The Echo finds players,** because the owner wants abilities to work on everybody. Whoever sneaks or is invisible stays
  hidden, so that there is something to do about it. `balance.detect-players: false` turns it off.
- **Respawning gives full health including the bonus.** Joining and advancing do not heal.
- **Added:** `/burpath admin disable` and `enable` with the permission `burpath.admin.abilities`, because section 14 asks
  for a way to turn off problematic abilities immediately. Also `/burpath help`, `guide` and `top`, and `setlevel` and
  `setquest` to try things out and to help players.
- **Names are original.** No names, sequences or symbols of *Lord of the Mysteries* are used. `Beyonder` is in the
  titles because the specification requires it.
