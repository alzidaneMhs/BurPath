# Compatibility

| Check | 1.21.11 | 26.4.1 |
|---|---|---|
| Sources compile against the Paper API | yes | yes |
| Automated tests on a simulated server | yes | no |
| Started on a real server | an earlier build: start, selection and introduction | no |

BurPath only uses the Paper API, which Purpur includes. Servers older than 1.21.11 refuse to load it. Folia is
not supported.

## Other plugins

| Plugin | What BurPath does | Checked |
|---|---|---|
| BurCore | Tells other plugins the Path and Tier of both sides of a hit. Changes no damage | With the plugin on a simulated server, in the tests of BurCore |
| BurEnchant | Damage caused by an enchantment gets no melee bonus | Against its API, not with the plugin |
| Akashic | Nothing to connect. It is only shown as found in the administrator menu | No |
| PlaceholderAPI | Adds `%burpath_...%` | The values, not with the plugin |
| WorldGuard | Adds the region flag `burpath-abilities` | It compiles, nothing else |

All of them are optional and can be turned off in `integrations.yml`. If connecting fails, the log says so and
BurPath runs without it. The administrator menu shows the state of each.

**Plugins that change health, speed or damage:** BurPath only adds and removes its own attribute modifiers and
leaves others alone. A plugin that sets the *base* maximum health still works, and the bonus is added to it.
A stronger Speed effect from elsewhere is never replaced.

**Plugins that use sneak and F:** BurPath takes that key press for players who have an active ability. If another plugin
needs it more, set `enabled: false` for the active abilities in `abilities.yml`.

**Plugins that change experience:** BurPath counts what players get after those plugins have changed it. Plugins that
store experience in bottles or give it back after dying can make the same points count twice.

**Other protection plugins:** four things concern them. Every teleport of the Path of the End, also the way
back, counts as an ender pearl.
Damage to players, animals and villagers is an attack by the player who used the ability; if it is prevented, nothing else
of that hit happens either. Fire is announced with the event for a player who sets somebody on fire. Underworld King changes
lava to magma for a moment, with the same event as Frost Walker. No ability breaks blocks. Potion effects and holding do no
harm themselves and have no event that such plugins could prevent. BurPath only asks WorldGuard about them.

**NPCs and shops:** NPCs of Citizens and creatures that cannot be hurt are left alone. Shop plugins that use normal
villagers have to protect them; if in doubt, put them into a region that denies `burpath-abilities`.

**Teams:** plugins for name tags and ranks sometimes put many players into the same team of the main scoreboard. Abilities
then do not reach them. `balance.pvp.spare-teams: false` helps.

**Anti-cheat plugins:** dashes, leaps, knockback, wind, being held and being brought down from the air move players in ways
that such plugins may not expect. The tornado of the Storm carries them 18 to 24 blocks up, which looks like flying.
If one complains, look for an exception for velocity and teleports by plugins.

**Anti-Xray:** Sixth Sense shows ores through walls on purpose, also if the server hides them.

**Bedrock players through Geyser:** blocks of ice, thorns, magic circles, crystals, pillars of light and the outlines of
ores are display entities, which Bedrock does not have. The abilities work and particles appear, but these things cannot
be seen.

**Plugins that remove entities to prevent lag:** if they also remove block displays, effects end early. Nothing else
happens.

## Known limitations

- Abilities that hurt animals and villagers have the consequences that Minecraft knows: golems get angry, prices rise, and
  one calm zombified piglin or Enderman that is hit fights back, the piglins all together.
- The Wither and the Ender Dragon ignore potion effects, and no boss can be held or moved by wind.
- Shulkers cannot be carried by a tornado, because Minecraft does not let them move. Lightning strikes them anyway.
- Villagers and animals that a tornado has carried fall like from anywhere else, which often kills them. Pets of the player,
  players of the same team and protected regions are spared as always.
- Whoever the Echo brings down falls with the speed that the server sends, and can steer a little if nobody holds them. With a
  bad connection, it can take a moment until their own game closes the wings. Plugins that let players fly with `/fly` are
  respected again when the time is over, but players have to start to fly themselves.
- Experience that Mending uses for repairs does not count for the Path. Neither does `/xp`.
- After a crash, up to a minute of experience and quest progress is missing. Paths and Tiers are saved at once.
- Quests cannot tell apart everything that a player could repeat on purpose. Blocks that drop themselves can be placed
  and broken again; the quests of BurPath mostly avoid them. A creature counts for whoever Minecraft names as the one
  who killed it, so creatures of a farm count if the player deals the last blows.
- Traveling counts on foot, in boats, on animals and with an elytra, unless a condition says otherwise. Standing in
  a water current counts as well.

- If the server crashes, health above the normal 20 is lost. The maximum comes back, the health has to regenerate.
  With a normal stop or when leaving, it is kept.
- Permanent potion effects replace weaker ones of the same kind. They are repaired half a second after milk or a
  command removed them.
- Stealth only works on creatures that look for players in the usual way. Wardens, endermen that were looked at
  and mobs from other plugins may ignore it. Creatures that were hit always know who did it.
- Conditions are checked once per second, so such an ability can start or end up to a second late.
- Cooldowns are not saved. They end when the server restarts.
- Once a fight has begun, Eternal Dawn, Absolute Winter, Worldshaker and Dead Silence work on their own. A player who is hit
  again and again can stand still and defeat what comes close. `enabled: false` turns them off one by one.
- Another plugin that lets a player deal damage begins a fight as well, if it says that the player did it.
- The wolves of the Wild are real wolves of Minecraft. Plugins that limit or remove creatures can get rid of them, and where
  a region allows no creatures, none come.
- The Phoenix and Unbroken do not help against the void and `/kill`.
- Whoever burns through Undying Flame needs water, rain or powder snow. There is none in the Nether.
- Bosses cannot be held or killed with one blow. These are the Ender Dragon, the Wither, the Warden and the Elder
  Guardian. Bosses of other plugins count as normal creatures.
- If the server crashes while somebody walks on lava with Underworld King, a few magma blocks stay. A normal stop turns
  them back.
- Creatures that were held during a crash move again as soon as they are loaded.
- Void Walker saves players once the void hurts them, which is 64 blocks below the world. It remembers the last places
  since joining; without one, it uses the spawn.
- Fire, water and black ground of abilities are only shown to players within 80 blocks. Whoever comes closer sees them up
  to a second later.
- Whoever comes closer than 48 blocks while an effect is running only sees the parts of it that begin after that.
- The title is only added to chat and placeholders, not above the head or in the tab list.
- Regeneration of the Path of the Wild improves healing by food, not by potions or beacons.
- The history cannot be seen in the game. Read it in `logs/`.
