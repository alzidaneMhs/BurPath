# Compatibility

| Check | 1.21.11 | 26.4.1 |
|---|---|---|
| Sources compile against the Paper API | yes | yes |
| Automated tests on a simulated server | yes | no |
| Started on a real server | no | no |

BurPath only uses the Paper API, which Purpur includes. Servers older than 1.21.11 refuse to load it. Folia is
not supported.

## Other plugins

| Plugin | What BurPath does | Checked |
|---|---|---|
| BurEnchant | Damage caused by an enchantment gets no melee bonus | Against its API, not with the plugin |
| Akashic | Nothing to connect. It is only shown as found in the administrator menu | No |
| PlaceholderAPI | Adds `%burpath_...%` | The values, not with the plugin |
| WorldGuard | Adds the region flag `burpath-abilities` | It compiles, nothing else |

All of them are optional and can be turned off in `integrations.yml`. If connecting fails, the log says so and
BurPath runs without it. The administrator menu shows the state of each.

**Plugins that change health, speed or damage:** BurPath only adds and removes its own attribute modifiers and
leaves others alone. A plugin that sets the *base* maximum health still works, and the bonus is added to it.
A stronger Speed effect from elsewhere is never replaced.

**Other protection plugins:** abilities cannot break blocks or hurt players. The one thing regions have to stop
is the teleport of the Path of the End, which counts as an ender pearl for them.

## Known limitations

- If the server crashes, health above the normal 20 is lost. The maximum comes back, the health has to regenerate.
  With a normal stop or when leaving, it is kept.
- Permanent potion effects replace weaker ones of the same kind. They are repaired half a second after milk or a
  command removed them.
- Stealth only works on creatures that look for players in the usual way. Wardens, endermen that were looked at
  and mobs from other plugins may ignore it. Creatures that were hit always know who did it.
- Conditions are checked once per second, so such an ability can start or end up to a second late.
- Cooldowns are not saved. They end when the server restarts.
- The title is only added to chat and placeholders, not above the head or in the tab list.
- Regeneration of the Path of the Wild improves healing by food, not by potions or beacons.
- The history cannot be seen in the game. Read it in `logs/`.
