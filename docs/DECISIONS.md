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
- **Nobody flies away from the Echo.** The owner found that its stun did nothing to players with an elytra. Three things were
  wrong: it only reached 5 blocks every 6 seconds and only from Tier 5 on, holding somebody never closed their wings, and
  whoever pressed a key in the air was put back with every step and hung there. Now whoever flies is reached from further
  away, falls first and is held then, and the wings stay closed a little longer than the stun. On the ground nothing
  reaches further than before, so the answer to the Echo is to land, keep away from it, or break the line with a pearl.
- **Falling because of the Echo does not hurt,** and over the void players only sink slowly. A stun that ends with a deadly
  fall from 100 blocks would not be a stun. Nobody stays stuck either: landing, dying, leaving, another world, another
  game mode, and the end of the time all set them free.
- **Far away, the Echo only reaches enemies in the air.** Shatter Note kills creatures with one blow. With 20 blocks for
  everything that flies, it would empty the next bee farm.
- **The Storm is for the early game.** It had nothing to hurt anybody with before Tier 5. Now every third blow is lightning
  from Tier 1 on, and Thunder Leap does as well. Most of it does not grow with the Tiers, while other Paths catch up.
- **The Storm is wind first, and lightning after it.** The owner found it too much like a Path of thunder. The wind throws
  others into the air, and lightning hurts 30% more there, so that one leads to the other. To pay for it, its lightning
  became weaker on the ground. Knockback resistance, such as that of netherite, helps players against the wind and with it
  against the additional damage, and Cyclone has a longer break than Thunder Leap.
- **The leap of the Storm leaves a tornado behind.** Lightning used to strike where the player lands, which nobody can aim
  well, and the wind was one short push of about 4 blocks. Golems did not move at all, because Minecraft gives them full
  knockback resistance. The owner wanted everybody to go up more than 15 blocks, with lightning again and again. Now all of it
  happens where the player was, and the resistance of creatures no longer counts for any wind of the Storm.
- **A tornado hurts players much less than creatures.** They cannot do anything for 3 seconds, and a fall from 18 blocks would
  do 15 damage. So its lightning is weak against them and the fall is limited to 3 damage, at Tier 4 to 4. With the full
  damage, the Storm won more than 80 percent of the simulated duels from Tier 1 to 3.
- **Nobody hangs still in a tornado.** They go up and down a little, because Minecraft throws players out of the server who
  float in one place for four seconds.
- **The lightning of the Storm ignores armor.** With the damage of real lightning, diamond armor left almost nothing of it,
  and numbers that are felt through diamond would kill a player without armor with one key press.
- **The Nether is about wounds.** It hits harder the less health is left, and its blows wither. Purgatory was all it had for
  a fight, so it fell behind after Tier 2.
- **The End steps behind whoever hits it.** This is an idea of the owner: every 3 seconds, 2 blocks behind the attacker. Alone it
  changed little, because an attacker has to wait for their next blow anyway. That is why blows from behind hurt more. The
  attacker can be 12 blocks away, less than what the rift reaches, so that an arrow does not bring a player back who has just
  got away. Whoever sneaks stays where they are, for example on a bridge.
- **The End can take its step back.** The owner wanted it to be able to get away from fast Paths such as the Storm. A longer
  step alone did not help, because whoever follows is there a moment later. Now the follower has to guess whether the
  player returns. The way back is marked, works once, begins the cooldown again, and not while somebody holds the player.
- **The rift turns around a corner, and blinds.** In the open, somebody fast had the player again within a second. Whoever is
  blind cannot start to sprint, which is what the dashes of the Storm need. Each part of the way around the corner is in sight
  of the one before, so the rift never leads through walls.
- **The End strikes harder after every teleport,** because the owner asked for more damage as well. 15% and 25% made it win
  nearly every simulated duel at Tier 4, so it became 10% and 15%.
- **Tide and Void only became a little stronger,** as the owner wanted, but both had nothing for a normal fight on land. Now
  their blows do something: they crash like a wave, or darken the eyes. The Void hits harder whoever is in the dark. In water,
  the Tide wins about three of four duels at Tier 3 and all of them at Tier 5.
- **The golden hearts of the Nether are for everywhere.** They were only there in the Nether, where players rarely fight.
- **The numbers come from simulated duels.** Two players with diamond armor and a sword fought thousands of times with the
  real code of the plugin on the simulated server. How many of their duels against all nine other Paths they win, in percent:

  | Tier | Sun | Tide, on land | Echo | End | Nether | Wild | Stone | Storm | Frost | Void |
  |---|---|---|---|---|---|---|---|---|---|---|
  | 1 | 42 | 36 | 54 | 31 | 52 | 72 | 59 | 66 | 44 | 44 |
  | 2 | 50 | 48 | 39 | 64 | 53 | 47 | 63 | 70 | 25 | 40 |
  | 3 | 43 | 38 | 60 | 67 | 63 | 34 | 64 | 66 | 19 | 46 |
  | 4 | 38 | 38 | 60 | 61 | 66 | 30 | 75 | 65 | 14 | 53 |
  | 5 | 46 | 23 | 84 | 64 | 56 | 50 | 55 | 38 | 51 | 33 |

  Before the End, Nether, Tide and Void became stronger, the End won 8 to 20 percent, the Tide 3 at Tier 5 and the Void 11.
  Everybody else wins less often than before because of that, above all the Frost at Tiers 3 and 4.
  The owner wants to leave the Frost like that, because it is a Path for the late game.
  The Echo won 53 percent at Tier 5 before Dead Silence became a second longer. The owner knows the difference and wants to
  keep it every 6 seconds. With `interval: 8s` it would win about 58 percent.

  Before the Echo, End and Storm were reworked, they won 44, 36, 58, 56 and 82, 34, 51, 64, 57 and 58, and 65, 64, 58, 59 and
  26 percent from Tier 1 to 5. They should play differently and not simply be stronger. The End gained most at Tier 2, where
  its blade is new, and the Storm at Tier 5, where it is still one of the weakest.

  The table is from before the tornado. With it, the Storm wins about 69, 73, 68, 79 and 44 percent from Tier 1 to 5. In the
  same simulation it won 64, 72, 66, 73 and 44 before, so it is a little stronger early and still weak at Tier 5.

  The same simulation let the End flee from the Storm at Tier 5 for 30 seconds on open ground. With half of its health left
  it got away in 98 of 100 chases instead of 73, and with about a third in 83 instead of 39.

  The simulation knows no terrain, no bows, no elytra and no skill, and a few percent more or less are chance. It only shows
  large differences.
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
- **At most two bolts of lightning make thunder** when an ability strikes many. Ten at once were only loud. In a tornado, which
  strikes twice a second, it is one.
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
