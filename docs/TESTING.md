# Testing BurPath on a server

Use a test server, not one that people already play on. If time is short, do parts 1 to 3 and the
active abilities in part 4.

## What has been tested so far

435 automated tests run the plugin with its real files and a real database on a simulated server (MockBukkit). **On a
real server, only earlier builds have been started.** One of them loaded on 1.21.11 and showed the selection and the
introduction, and the owner has tried abilities of an earlier build. The abilities of this build, with their ice, thorns,
water, zones and dashes, have never run on a real server, and neither have the effects of `visuals.yml`. The simulation
does not have real physics, clients or other plugins, so everything about looks, sounds, feeling and balance is open. The
tests play every effect to its end and check that nothing is left. Shapes, directions and colors of the most important
ones were checked in simple drawings made from what the plugin sends, not in the game.

| Minimum test from the specification | Automated | On a server |
|---|---|---|
| 1. New players get the selection | yes | seen with an earlier build |
| 2. Returning players are not asked again | yes | open |
| 3. Choosing needs a confirmation | yes | open |
| 4. The Path stays after leaving and a restart | yes | open |
| 5. Requirements use experience levels (now those of the Path) | yes | open |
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
| 18. Starts without the optional plugins | yes | seen with an earlier build |
| 19. No errors during normal play | in the simulation | open |
| 20. Stops without leaving effects behind | yes | open |

Not covered by any test: WorldGuard, and BurEnchant, Akashic and PlaceholderAPI as running plugins.

These parts of the server are replaced in the tests, so look at them closely: being under water, how far a swing is
charged, whether a place for the teleport is safe and in sight, knockback, rain, all damage by abilities, lightning, the
outlines of ores, blocks and particles of effects, and the tags for biomes and damage types.

## 1. Install

1. Copy `build/libs/BurPath-1.0.0.jar` into `plugins/` and start the server. If an earlier build is there, stop the
   server first and copy the folder `plugins/BurPath/` somewhere else.
2. The log must contain `10 Paths and 143 abilities are ready.` and no warnings or errors from BurPath. After an earlier
   build it also says for each file you never changed that it `is now the one of this version`, and
   `data/burpath.db.v1.bak` exists.
3. Make yourself an operator: `op <name>` in the console.

Useful while testing. `/xp` does not change the Path level:

```
/burpath admin setlevel <name> 100
/burpath admin setquest <name> 49
/burpath admin settier <name> 4
/burpath admin setpath <name> frost
/attribute <name> minecraft:max_health get
```

Cooldowns end when the server restarts.

## 2. Choosing

- [ ] Join with a new player. After about two seconds the selection opens, with ten Paths.
- [ ] Every Path has its own icon. The texts fit on the screen, and nothing looks broken.
- [ ] Click a Path. Every Tier has its own item that fits the Path, and Tier 5 glows. Pointing at one shows its
      abilities, and the title at the top and the last ability are both on the screen. Back works.
- [ ] The chat explains in three steps how to choose. Click both buttons: one opens the selection, the other the guide.
- [ ] Close the selection with Esc. The chat tells you how to open it again.
- [ ] Click the book in the selection. The guide opens, every page fits, and its links work.
- [ ] Choose it and cancel. You still have no Path. Close the menu, `/burpath choose` opens it again.
- [ ] Choose and confirm. A title, a sound, particles and a message with the next steps appear.
- [ ] `/burpath choose` now refuses.
- [ ] Try to take items out of a menu: click, shift-click, number keys, drag, double-click, drop with Q.
- [ ] Leave and join, then restart the server. The Path is still there and the selection does not open.

## 3. Tiers

- [ ] Collect some experience: the Path level in `/burpath` grows with the level above the experience bar. Die. The level
      above the bar is gone, the Path level is not.
- [ ] Enchant something. The Path level stays.
- [ ] `setlevel <name> 99`: `/burpath progress` shows what is missing and has no button to confirm.
- [ ] `setlevel <name> 100` and do the quest, or `setquest` with a high number: a message says that Tier 1 is within reach.
      Advance. The Path level stays 100, you have half a heart more, and a title, a sound and particles appear.
- [ ] The next quest starts at 0. Its progress appears above the hotbar and in the menu, and is still there after leaving
      and after a restart.
- [ ] Click the confirm button many times very quickly at the next Tier. You only advance once.
- [ ] Tier 2: Speed II is always there. Drink milk. It comes back within a second.
- [ ] Drink a potion of Swiftness or stand near a beacon with Speed. Speed II is still there afterwards.
- [ ] Put a world into `disabled-worlds`. Give yourself `/effect give @s speed 30 3` and go there. When the effect ends, no
      Speed is left. Back in the other world, Speed II is there again.
- [ ] Tier 5 has 16 hearts, and the whole server sees the announcement.
- [ ] Tier 5: three lights circle around you. They fit the Path, do not get in the way of seeing or building, and stop
      while you sneak.
- [ ] At Tier 5 with full health: leave and join, die and respawn, change the dimension, restart the server.
      The hearts are always 16 and never more. After leaving and joining, the health is as before.
- [ ] Tier 4: hit a zombie without armor with an empty, fully charged hand. It needs about 7 hits instead of
      more than 20. Other weapons are stronger as well. Arrows are not.
- [ ] Set `level-source: minecraft` and `consume-levels: true` in `tiers.yml` and reload. The menu says so
      before you confirm, and the levels are taken once.
- [ ] `/burpath abilities`: below each Tier is a mark. Green is reached, the star is your Tier, gray is not
      reached yet.
- [ ] `/burpath top` lists the players in the right order, also those who are offline.

**Quests.** Try at least one of each kind. `setpath` and `settier` bring you to the right one:

- [ ] Defeat: Sun, Tier 0. Zombies killed with a sword, a bow and Sharpness count. A cow does not.
- [ ] Break: Nether, Tier 0. Quartz ore counts, but not with Silk Touch.
- [ ] Breed: Wild, Tier 0. Each young animal counts once.
- [ ] Fish: Tide, Tier 0. Fish count, boots do not.
- [ ] Throw: End, Tier 0. Each pearl counts.
- [ ] Travel: Echo, Tier 0. Only sneaking counts, about one per block. Teleporting does not.
- [ ] Travel: Storm, Tier 4. Gliding with an elytra counts, also at full speed with rockets.
- [ ] Defeat the Wither or the Ender Dragon with two players. Only the one Minecraft names as the killer gets it.

## 4. Abilities

Give yourself the Path with `setpath` and the Tier with `settier`, and switch to survival mode.

**Active abilities.** Set each Path to Tier 1, sneak and press F. All of them: the name appears above the hotbar, a
second press shows the remaining time, the items in your hands do not swap, and without sneaking they do.

- [ ] Sun, Solar Flare: a ring of fire runs outwards. **Everybody** around you loses a little more than 4 hearts, burns and flies back.
- [ ] Tide, Breaker: monsters fly far back. Let go of the sneak key: nothing more happens. Next time, keep sneaking: after a
      second they are in a cage of water and drown for 5 seconds. The water leaves nothing wet and no block behind.
- [ ] Echo, Shatter Note: the wave of the Warden goes to every creature around you, and one blow kills it. A second player
      cannot move for 1.5 seconds.
- [ ] End, Far Step: you go where you look, up to 12 blocks. Never into walls or through them, over a drop or into lava. A
      purple wave hurts whoever was next to you before. Particles mark that place. Press the keys again within 5 seconds, but
      not at once: you are back there. After 8 seconds it works again. Put a block where you were: you cannot return.
- [ ] Nether, Purgatory: blue fire on the ground goes with you for 5 seconds. Let a skeleton and a blaze or ghast shoot at
      you: everything stops in the air. Afterwards arrows fall down, and no fire is left on the ground.
- [ ] Wild, Nature's Wrath: 5 hearts at once, more in the next seconds. Thorns grow out of the ground around every monster,
      lean towards it, and hold it for 6 seconds.
- [ ] Stone, Bulwark: monsters are thrown back and then all come to you, also those that hunted somebody else. You lose half
      as much for 8 seconds, and whoever hits you loses 3 hearts.
- [ ] Storm, Thunder Leap: you fly far to where you look, and a tornado stays where you were for 3 seconds. Everybody within 5
      blocks of it goes up about 18 blocks and is struck by lightning there, again and again. Try zombies, skeletons, an
      iron golem, a spider and a horse. Nothing happens where you land, and you land without damage, also after a leap
      straight up. An anti-cheat plugin does not complain, neither about you nor about a second player who was carried.
- [ ] Frost, Frost Nova: every monster is in a block of ice that fits its size, does not move for 5 seconds, and moves as
      always afterwards. Try a zombie, a spider, a slime, a creeper about to explode and a flying phantom.
- [ ] Void, Abyssal Domain: the ground turns black. It stays there for 10 seconds when you walk away, and is as before
      afterwards. Monsters in it lose health every second.
- [ ] With nobody within 7 blocks, the Frost Nova says so and can be used again at once.

**A Path sleeps until there is a fight.** You with Frost, a friend with Sun, both Tier 5, PvP on, no common team:

- [ ] Stand next to each other for a minute, with a cow between you. Nothing happens to anybody.
- [ ] Hit a zombie. "Path of the Frost is awake" appears above the hotbar, and the cold hits the zombie and the cow, but not
      your friend. About 10 seconds after your last blow it says that the Path rests, and the cow of the next pen is safe.
- [ ] Let a zombie hit you without hitting back. The Path wakes up as well.
- [ ] Hit your friend once. Both Paths are awake, and both of you feel it.
- [ ] Sneak and press F next to your friend: awake as well. With nobody around: not awake.
- [ ] Fall, burn or starve: not awake.
- [ ] Without a fight, Absolute Winter still heals in snow, and the Echo still feels who is around.
- [ ] `spare-bystanders: false` and a reload: your friend feels your fight with the zombie.
- [ ] `only-in-fights: false` and a reload: the Path works all the time, as in earlier builds.

**Everybody is reached.** Frost, Tier 1. Look at the sky or away from them, it must not matter:

- [ ] A cow, a villager, an iron golem, a squid, a bat, a tame wolf of somebody else and a calm Enderman: Frost Nova freezes
      each of them. The golem and the Enderman are angry afterwards.
- [ ] A second player in survival mode freezes, with PvP on and without a common team. In creative mode they do not.
- [ ] Your own wolf and the horse you sit on do not freeze. With `spare-pets: false` and a reload they do.
- [ ] Wither, Ender Dragon and Warden lose health. The Warden also gets slower.
- [ ] A pen with 50 cows: all of them are in ice. The server and your game stay smooth, and all of them walk again.
- [ ] `balance.creatures: hostile` and a reload: the cow is left alone, the zombie is not.
- [ ] With WorldGuard: in a region of somebody else, their animals and villagers are not frozen, but zombies are.

**Sun**

- [ ] Tier 0 to 1: lava hurts less with each Tier. Tier 2: fire and lava do nothing, but drowning still hurts.
- [ ] Tier 2: hit a zombie, also with an arrow. It burns.
- [ ] Tier 3: in a fight, everybody around you glows and burns every 12 seconds. Tier 5: every 8 seconds, and they slow
      down. Players burn for 4 seconds.
- [ ] Tier 5: let a zombie hit you. It burns until it dies or gets into water.
- [ ] Against the Frost: let a friend freeze you with Frost Nova. The ice is gone sooner than for another Path. In the ice,
      sneak and press F: Solar Flare breaks it.
- [ ] Tier 5, Phoenix: let something deadly hit you, for example fall from very high, and then in a fight. You do not die, but
      rise into the air with burning wings and 3 hearts, and in a fight everybody around is thrown back and burns. You land
      softly and keep your items. A second time within 5 minutes you die.
- [ ] The same with golden hearts: eat a golden apple first, then let something deadly hit you. The Phoenix still comes.
- [ ] The wings are at your back when you turn, beat, and are gone after 5 seconds. A Totem of Undying is not used up.

**Tide**

- [ ] Tier 1: you see clearly under water, and no longer after coming up. The air lasts longer.
- [ ] Tier 3: in the rain you are faster than in dry weather. Under a roof you are not.
- [ ] Tier 2: the air does not run out. Tier 5: you swim very fast and mine as fast as on land.
- [ ] Tier 5: in water your health comes back very fast. On land it does not.
- [ ] Tier 2: hit something on land. About every 5 seconds water splashes up, and it is slower for 3 seconds. Tier 5: every 3
      seconds, also everybody around you.

**Echo**

- [ ] Tier 0: with a monster within 8 blocks, a text above the hotbar tells the distance and direction every
      20 seconds. The direction is right when you turn around.
- [ ] Tier 2: only you see particles above monsters. Use a second player to check.
- [ ] Tier 3: every 5 seconds a boom goes from you to whoever you hit. Tier 5: also to everybody around you.
- [ ] **A second player with an elytra,** the most important test of this Path. Tier 1, Shatter Note: let them glide past you
      within 20 blocks. They stop, fall quickly, and are not hurt by the fall. Nothing shakes or throws them back. They are told
      for how long they cannot fly, and after 4 seconds they can glide and use rockets as always.
- [ ] The same with a player who uses Riptide in the rain, with `/fly` of another plugin, and high above the void in the End:
      there they only sink slowly, and can open their wings again before it is too late.
- [ ] Tier 3: shoot an arrow at somebody who glides. They fall, and can glide again after 2 seconds. Tier 5: fight somebody
      who glides around you within 16 blocks. Every 6 seconds they fall and are held for 3 seconds.
- [ ] Bees and parrots more than 8 blocks away survive Shatter Note. Phantoms in the air up to 20 blocks away do not.
- [ ] Tier 4: your attack recharges a little faster, and monsters hurt you a little less.
- [ ] Tier 5: about every 9 seconds a blow does nothing at all to you, and you are very fast for 2 seconds.
- [ ] The text also counts animals and players. Players who sneak are not found, and your own pets are not counted.
- [ ] Tier 5: you are told when a creature starts to hunt you, also an iron golem. A cow that you lead with wheat does not.
- [ ] Tier 5: what the text finds glows through walls. In a fight, a creature that comes close stops for 5 seconds,
      about every 6, and a player for 3.
- [ ] Tier 5: go into a cave. Ores within 10 blocks have an outline in their color, only for you, and it does not flicker.
      Break one: its outline is gone after at most 5 seconds.

**End**

- [ ] Tier 1: let a zombie hit you. You are 2 blocks behind it and look at its back. The next time after 3 seconds. Then a
      skeleton from about 10 blocks away, a second player, and an attacker with their back to a wall.
- [ ] The same while you sneak: you stay. On a tower and next to lava you never land where it hurts.
- [ ] Tier 1: hit something from behind. There are purple sparks, and it hurts much more than from the front.
- [ ] Tier 3: a second player who hits you sees nothing for a moment.
- [ ] Ender pearls hurt less with each Tier, and from Tier 1 the cooldown is shorter.
- [ ] Tier 3: let a zombie hit you below 35% of your health. You are teleported to a safe place that you could see:
      never into a wall, over a drop, into lava or through a closed door. Try it in a small room, on a tower and in a
      cave. It works again only after a minute. You do not land next to the zombie again, and it no longer hunts you.
- [ ] Tier 3: the same with a second player who hits you next to a house or a hill. Most of the time they cannot see where you
      are, and they see nothing for 2.5 seconds. On an empty plain you are at least far away.
- [ ] Tier 4, Long Step: up to 18 blocks. A player of the Storm who chases you cannot sprint after you at once. Return, and
      wait for the cooldown of 10 seconds. Try it as well while somebody of the Echo or Frost holds you: you stay.
- [ ] Tier 2: hit something right after an ender pearl, and again 5 seconds later. The first blow does a little more damage.
- [ ] In a region that forbids ender pearls, neither the step nor the way back works.
- [ ] Tier 5: the same, and your health comes back quickly afterwards.

**Nether**

- [ ] Tier 0: magma blocks hurt half as much. Tier 2: lava hurts less but still hurts.
- [ ] Tier 2: hit a second player. Their hearts turn black, and they lose health for 3 seconds. The next time after 8 seconds.
- [ ] Tier 3: in a fight with less than half of your health, there is a roar and stones circle around you. You hit harder, and
      your blows heal you. After a fall without a fight, nothing of that happens.
- [ ] Tier 5: the same already below 60%, and everybody around whoever you hit withers as well.
- [ ] Tier 4: when a hit leaves you below half of your health, everybody around is pushed **away** and burns.
- [ ] Tier 5: walk and sprint over a lake of lava. It turns to magma before you, 3 blocks wide, does not hurt, and is lava
      again a few seconds after you have left. Stand still in the middle for a minute: you do not fall in.
- [ ] Tier 5: you have 3 golden hearts in every world. Lose some: they are back after about half a minute, not sooner, even if
      somebody keeps hitting you.
- [ ] Tier 5: netherrack breaks faster than for a player of another Path.

**Wild**

- [ ] Tier 2: sneak near animals and players. After at most 5 seconds you are told where the closest one is.
- [ ] Tier 3: in a forest, cactus and falls hurt less. In a desert they do not. This checks the biome tags.
- [ ] Tier 3: whoever hits you loses health. Tier 5: they are also poisoned.
- [ ] Tier 4: below 40% of your health you get Regeneration.
- [ ] Tier 4: when a zombie hits you, two wolves with a green collar come and go for it. They leave you, your team and your pets
      alone, cannot be fed, bred or led, drop nothing, and are gone after 12 seconds. Leave the server while they are
      there: they are gone as well. Tier 5: three of them.
- [ ] Tier 5: your blows heal you.
- [ ] Tier 5: in a fight, green particles surround you for 10 seconds, and everybody within 12 blocks gets slower and loses
      health. A second player with less than 3 hearts gets Regeneration, also without a fight, and so does a wounded cow.

**Stone**

- [ ] Mining is a little faster with each Tier. Tier 2 and up show more armor.
- [ ] Tier 3: about every 8 seconds, your blow lets rocks shoot out of the ground, and everybody around loses health.
- [ ] Tier 4: whoever hits you has their feet in rock for 2 seconds. A player can still hit and shoot, but not walk.
- [ ] Tier 5: in a fight, the ground quakes every 5 seconds.
- [ ] Tier 5: zombies cannot push you, and hurt you clearly less than a player of another Path.
- [ ] Tier 5: let something deadly hit you, for example fall from very high. You live with 5 hearts. A second time within 3
      minutes you die. With a Totem of Undying in your hand, the totem is not used up the first time.
- [ ] The same after a golden apple, and with two or more creatures that hit you at once. You live with 5 hearts.

**Storm**

- [ ] You are faster than a player of another Path with the same Tier, and strike faster.
- [ ] Tier 1: hit a zombie three times, also with arrows. The first two blows each add a small light that circles around you,
      with a sound. The third one calls lightning. After a fight it begins again.
- [ ] Tier 3: the lightning also reaches everybody within 6 blocks. Tier 5: already with every second blow.
- [ ] Tier 2: the second blow throws a zombie about 2 blocks up, and the third one strikes it there. Then a second player, one
      with netherite armor, who should rise less, and the Warden, who stays where it is.
- [ ] Many blows in a row do not sound like a thunderstorm to players far away. Only Thunder Leap, Cyclone and Storm King make
      real thunder.
- [ ] Tier 4, Cyclone: the same as Thunder Leap, but the tornado is much wider and 24 blocks high, and you fly further.
      Afterwards everybody moves as always.
- [ ] Either tornado with a second player: they turn around its middle without their view shaking. They lose about 4 hearts in
      all, at Tier 4 about 6, landing included. They can still hit, shoot and get out with an ender pearl, but not open an
      elytra. It feels fair to them.
- [ ] Press the keys in the air, on a slope, in a cave with a low ceiling, and close to a wall. The tornado stands on the
      ground, and nobody gets stuck or ends up inside of blocks.
- [ ] The Warden is struck, but stays on the ground.
- [ ] Tier 4: rush past a zombie in a fight. The wind throws it aside. Tier 5: lightning strikes it as well.
- [ ] Tier 4: starting to sprint throws you forward and makes you faster. Speed II is there again right after it.
- [ ] Tier 5: the same, clearly further, every 15 seconds.
- [ ] Tier 5: let a zombie hit you. It and every other monster around you is thrown up, and then struck by lightning, every 10
      seconds. Nothing burns.

**Frost**

- [ ] Tier 1: you are faster on snow and ice than on grass.
- [ ] Tier 2: powder snow does not hurt. Tier 3: monsters around you slow down when one hits you.
- [ ] Tier 5: whoever hits you is in a block of ice for 3 seconds, also a skeleton that shot from far away.
- [ ] Tier 5: in a fight, monsters within 8 blocks freeze and die within seconds. On snow and in snowy places you heal, elsewhere not.

**Void**

- [ ] Tier 0: Darkness near a Warden or shrieker ends sooner.
- [ ] Tier 3: zombies notice you later than another player at the same distance.
- [ ] Tier 2: hit a second player. Their screen gets dark for 4 seconds. The next time after 6 seconds.
- [ ] Tier 4: when a hit leaves you badly hurt, monsters stop hunting you for a few seconds. Other
      players only see your armor.
- [ ] Tier 5: jump into the void in the End. You are back where you last stood, without losing hearts. Try it from a bridge
      one block wide, too.

**All of them**

- [ ] A triggered ability shows its name above the hotbar. If it is not ready, the remaining time is shown.
- [ ] Leaving and joining does not end a cooldown.
- [ ] Sounds and particles fit and are not annoying after ten minutes.

**Looks.** Best at night and on flat ground, then once on a slope and once in a cave:

- [ ] Each active ability: a magic circle lies flat on the ground, grows, turns smoothly and shrinks again. Its lines meet,
      and it does not flicker with the ground.
- [ ] Frost: the circle is a snowflake and the crystals lean outwards. Tide: a wall of water rolls outwards. Stone: plates of
      stone circle around you, with their broad side to you. Void: the pillars lean inwards. Storm: bolts come from the sky.
- [ ] The pillars of light of the Sun and the Frost can be seen through, and get thinner until they are gone.
- [ ] End, Far Step: a small circle where you were, a large one where you are.
- [ ] Look with F5 and in first person. You can still see whom you fight.
- [ ] `/burpath admin settier <name> 3`, a quest and level for Tier 4, then advance. The same for Tier 5: the light first
      gathers around you, and after two seconds the pillar rises.
- [ ] Ten seconds later, nothing of it is left. `/execute as @e[type=block_display] run say here` finds none.
- [ ] Walk 100 blocks away while a friend stands in Purgatory, and come back: no fire is left on the ground.
- [ ] The selection tells for every Path when it is strongest and how to play it.
- [ ] The names of the Paths in the menus have a symbol and two colors. None of the symbols is an empty box.
- [ ] Set particles to "Minimal" in the video settings: there are fewer. Set `particle-amount: 0.3` and reload: also fewer.
- [ ] Many at once: `/tick query` or `/mspt` while several players use abilities among 50 monsters.

## 5. Administration

- [ ] `/burpath admin`: open a player, set a Tier, change the Path, reset. Reset asks once more. The Path level is
      shown.
- [ ] Turn an ability off in the menu. It stops at once for everybody, and is still off after a restart.
- [ ] Write `max-tier: 9` into `tiers.yml` and reload. You are told what is wrong, and everything keeps working.
      Undo it.
- [ ] A player who is not an operator cannot use any `/burpath admin` command, and does not see them with Tab.
- [ ] Stop the server while a player with Tier 5 is online. Remove BurPath, start again and join: 10 hearts, no
      Speed, no other effects. Put BurPath back: everything is there again.

## 6. PvP

- [ ] Two players with Tier 5 fight. Nobody is invincible, and no Path wins every time.
- [ ] Freeze another player with Frost Nova. They cannot move, hit, throw pearls or use their ability for 5 seconds, are told
      so, and are not kicked, also while falling or in a boat.
- [ ] Hold a player with Nature's Wrath and Breaker. They cannot walk, but can hit back.
- [ ] Hit a player with Tier 5 of the Sun. You burn until you jump into water. Leaving and joining does not help.
- [ ] Stand next to somebody with Tier 5 of the Frost, the Echo, the Sun or the Wild without a fight. You lose half a heart
      every 2 seconds, stop for 2 of 6 seconds, burn for 3 of 8 seconds, or get slower.
- [ ] `/team add friends`, `/team join friends <both players>`: no ability reaches the other one or their pets any more.
- [ ] Freeze a player and let them leave and join: they can move. Freeze a zombie and stop the server: it moves afterwards.
- [ ] The rift of the End does not work inside a region that forbids ender pearls.
- [ ] Set the four `balance.pvp` settings to `0`, `0`, `false` and `false`. The abilities no longer matter in the fight.

- [ ] Fight with as many players as you can get. `/mspt` stays far below 50. If effects look jerky, say with how many players.

## 7. Other plugins

Restart the server for each. `/burpath admin` shows the state under "Other plugins".

- [ ] BurEnchant: put an enchantment that deals area damage on a sword. At Tier 4 only the creature you hit gets the
      additional damage.
- [ ] Akashic: a weapon and its ability work as without BurPath.
- [ ] PlaceholderAPI: `/papi parse me %burpath_title%` shows your title, `%burpath_quest%` your quest.
- [ ] WorldGuard: `/rg flag <region> burpath-abilities deny`. Inside, abilities stop, also with sneak and F.
      Hearts and Speed stay. With `/rg flag <region> pvp deny`, Frost Nova does nothing to players in it.
- [ ] Your chat plugin: the title is in front of messages, once.

## 8. What to report

- Type and version of the server from `/version`.
- Which checkbox failed, and what happened instead.
- `logs/latest.log` if there was an error.
