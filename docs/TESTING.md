# Testing BurPath on a server

Use a test server, not one that people already play on. If time is short, do parts 1 to 4.

## What has been tested so far

176 automated tests run the plugin with its real files and a real database on a simulated server
(MockBukkit). **BurPath has not been started on a real server yet.** The simulation does not have real physics,
clients or other plugins, so everything about looks, sounds, feeling and balance is open.

| Minimum test from the specification | Automated | On a server |
|---|---|---|
| 1. New players get the selection | yes | open |
| 2. Returning players are not asked again | yes | open |
| 3. Choosing needs a confirmation | yes | open |
| 4. The Path stays after leaving and a restart | yes | open |
| 5. Requirements use experience levels | yes | open |
| 6. Levels are used up as configured | yes | open |
| 7. A Tier cannot be claimed repeatedly | yes | open |
| 8. Health is given exactly once | yes | open |
| 9. Joining again does not add up bonuses | yes | open |
| 10. Speed follows the configuration | yes | open |
| 11. The melee bonus works by hand and with items | yes, with reported hits | open |
| 12. The melee bonus counts once | yes | open |
| 13. Abilities unlock at their Tier | yes | open |
| 14. Disabled abilities and worlds are respected | yes | open |
| 15. Menus cannot get around the requirements | yes | open |
| 16. Administrator commands check what is typed | yes | open |
| 17. The database survives a restart | yes | open |
| 18. Starts without the optional plugins | yes | open |
| 19. No errors during normal play | in the simulation | open |
| 20. Stops without leaving effects behind | yes | open |

Not covered by any test: WorldGuard, and BurEnchant, Akashic and PlaceholderAPI as running plugins.

These parts of the server are replaced in the tests, so look at them closely: being under water, how far a swing is
charged, whether a place for the teleport is safe and in sight, knockback, and the tags for biomes and damage types.

## 1. Install

1. Copy `build/libs/BurPath-1.0.0.jar` into `plugins/` and start the server.
2. The log must contain `10 Paths and 75 abilities are ready.` and no warnings or errors from BurPath.
3. Make yourself an operator: `op <name>` in the console.

Useful while testing. `/xp` is a Minecraft command:

```
/xp set <name> 100 levels
/burpath admin settier <name> 4
/burpath admin setpath <name> frost
/attribute <name> minecraft:max_health get
```

Cooldowns end when the server restarts.

## 2. Choosing

- [ ] Join with a new player. After about two seconds the selection opens, with ten Paths.
- [ ] Every Path has its own icon. The texts fit on the screen, and nothing looks broken.
- [ ] Click a Path. Every Tier has its own item that fits the Path, and Tier 5 glows. Pointing at one shows its
      abilities. Back works.
- [ ] The chat explains in three steps how to choose. Click both buttons: one opens the selection, the other the guide.
- [ ] Close the selection with Esc. The chat tells you how to open it again.
- [ ] Click the book in the selection. The guide opens, every page fits, and its links work.
- [ ] Choose it and cancel. You still have no Path. Close the menu, `/burpath choose` opens it again.
- [ ] Choose and confirm. A title, a sound, particles and a message with the next steps appear.
- [ ] `/burpath choose` now refuses.
- [ ] Try to take items out of a menu: click, shift-click, number keys, drag, double-click, drop with Q.
- [ ] Leave and join, then restart the server. The Path is still there and the selection does not open.

## 3. Tiers

- [ ] With level 99, `/burpath progress` shows what is missing and has no button to confirm.
- [ ] `/xp set <name> 100 levels`: a message says that Tier 1 is within reach. Advance. The level stays 100, you
      have half a heart more, and a title, a sound and particles appear.
- [ ] Click the confirm button many times very quickly at the next Tier. You only advance once.
- [ ] Tier 2: Speed II is always there. Drink milk. It comes back within a second.
- [ ] Drink a potion of Swiftness or stand near a beacon with Speed. Speed II is still there afterwards.
- [ ] Tier 5 has 16 hearts, and the whole server sees the announcement.
- [ ] At Tier 5 with full health: leave and join, die and respawn, change the dimension, restart the server.
      The hearts are always 16 and never more. After leaving and joining, the health is as before.
- [ ] Tier 4: hit a zombie without armor with an empty, fully charged hand. It needs about 7 hits instead of
      more than 20. Other weapons are stronger as well. Arrows are not.
- [ ] Set `consume-levels: true` in `tiers.yml` and reload. The menu says so before you confirm, and the levels are
      taken once.
- [ ] `/burpath abilities`: below each Tier is a mark. Green is reached, the star is your Tier, gray is not
      reached yet.

## 4. Abilities

Give yourself the Path with `setpath` and the Tier with `settier`, and switch to survival mode.

**Sun**

- [ ] Tier 0 to 1: lava hurts less with each Tier. Tier 2: fire and lava do nothing, but drowning still hurts.
- [ ] Tier 3: monsters around you glow every 20 seconds. Tier 5: they glow and slow down, zombies burn.

**Tide**

- [ ] Tier 1: you see clearly under water, and no longer after coming up. The air lasts longer.
- [ ] Tier 2: the air does not run out. Tier 5: you swim very fast and mine as fast as on land.

**Echo**

- [ ] Tier 0: with a monster within 8 blocks, a text above the hotbar tells the distance and direction every
      20 seconds. The direction is right when you turn around.
- [ ] Tier 2: only you see particles above monsters. Use a second player to check.
- [ ] Tier 5: you are told when a monster starts to hunt you. Other players are not found.

**End**

- [ ] Ender pearls hurt less with each Tier, and from Tier 1 the cooldown is shorter.
- [ ] Tier 3: let a zombie hit you below 35% of your health. You are teleported to a safe place that you could see:
      never into a wall, over a drop, into lava or through a closed door. Try it in a small room, on a tower and in a
      cave. It works again only after 2 minutes.

**Nether**

- [ ] Tier 0: magma blocks hurt half as much. Tier 2: lava hurts less but still hurts.
- [ ] Tier 4: when a hit leaves you below half of your health, monsters are pushed **away** and burn.

**Wild**

- [ ] Tier 2: sneak near animals. After at most 5 seconds you are told where they are.
- [ ] Tier 3: in a forest, cactus and falls hurt less. In a desert they do not. This checks the biome tags.
- [ ] Tier 4: below 40% of your health you get Regeneration.

**Stone**

- [ ] Mining is a little faster with each Tier. Tier 2 and up show more armor.
- [ ] Tier 5: zombies push you back less.

**Storm**

- [ ] You are faster than a player of another Path with the same Tier.
- [ ] Tier 4: starting to sprint gives a short burst. Speed II is there again right after it.

**Frost**

- [ ] Tier 1: you are faster on snow and ice than on grass.
- [ ] Tier 2: powder snow does not hurt. Tier 3: monsters around you slow down when one hits you.

**Void**

- [ ] Tier 0: Darkness near a Warden or shrieker ends sooner.
- [ ] Tier 3: zombies notice you later than another player at the same distance.
- [ ] Tier 4: when a hit leaves you badly hurt, monsters stop hunting you for a few seconds. Players still see you.

**All of them**

- [ ] A triggered ability shows its name above the hotbar. If it is not ready, the remaining time is shown.
- [ ] Leaving and joining does not end a cooldown.
- [ ] Sounds and particles fit and are not annoying after ten minutes.

## 5. Administration

- [ ] `/burpath admin`: open a player, set a Tier, change the Path, reset. Reset asks once more.
- [ ] Turn an ability off in the menu. It stops at once for everybody, and is still off after a restart.
- [ ] Write `max-tier: 9` into `tiers.yml` and reload. You are told what is wrong, and everything keeps working.
      Undo it.
- [ ] A player who is not an operator cannot use any `/burpath admin` command, and does not see them with Tab.
- [ ] Stop the server while a player with Tier 5 is online. Remove BurPath, start again and join: 10 hearts, no
      Speed, no other effects. Put BurPath back: everything is there again.

## 6. PvP

- [ ] Two players with Tier 5 fight. Nobody is invincible, and no Path wins every time.
- [ ] The rift of the End does not work inside a region that forbids ender pearls.
- [ ] Set all three `balance.pvp` settings to `0`, `0` and `false`. The abilities no longer matter in the fight.

## 7. Other plugins

Restart the server for each. `/burpath admin` shows the state under "Other plugins".

- [ ] BurEnchant: put an enchantment that deals area damage on a sword. At Tier 4 only the creature you hit gets the
      additional damage.
- [ ] Akashic: a weapon and its ability work as without BurPath.
- [ ] PlaceholderAPI: `/papi parse me %burpath_title%` shows your title.
- [ ] WorldGuard: `/rg flag <region> burpath-abilities deny`. Inside, abilities stop, hearts and Speed stay.
- [ ] Your chat plugin: the title is in front of messages, once.

## 8. What to report

- Type and version of the server from `/version`.
- Which checkbox failed, and what happened instead.
- `logs/latest.log` if there was an error.
