# Changelog

## 1.0.0 (unreleased)

- Path selection for new players, with a permanent choice and a confirmation.
- Ten Paths with six Tiers of abilities. One ability of every Path is started with sneak and F.
- Path levels that grow with every experience point and are never lost. They replace the level above the
  experience bar, and the Tiers need 100, 200, 300, 400 and 500. `level-source: minecraft` brings the old way back.
- A quest for every Tier of every Path, in `quests.yml`.
- Rewards: health, mining speed, permanent Speed II and additional melee damage.
- Lights that circle around players at the final Tier, in the colors of their Path.
- Titles in profiles and chat, with Beyonder titles for Tier 4 and 5.
- Menus for the profile, the details of a Path, advancing and administration.
- Instructions for new players in the chat, and a guide in the game with `/burpath guide`.
- A list of who got furthest with `/burpath top`.
- Commands `/burpath` and `/bp`.
- SQLite storage with a history of every change.
- Files of an earlier build that nobody has changed are replaced by the new ones. The database is backed up and
  brought up to date.
- The Paths of the Echo and the Tide help in every fight, no longer only with awareness and in the sea.
- Abilities reach every creature and every player around, wherever the player looks: also animals, villagers, golems, calm
  Endermen, and players who do not fight. Pets, mounts and the own team are safe. `creatures`, `spare-pets`, `detect-players`
  and `pvp.spare-teams` in `config.yml` are for all abilities, `creatures` and `players` in `abilities.yml` for a single one.
  - The Echo feels every creature and player, and tells how many are hostile.
  - What only protected against some creatures now also protects a little against everybody else.
  - The veils of the Void also hide from players.
  - Bosses, which cannot be held, get Slowness IV instead.
  - Without anybody close enough, a key press tells how close they have to be.
- A Path sleeps until its player fights: they hit somebody, are hit, or reach somebody with sneak and F. Until then it harms
  nobody, and 10 seconds after the last blow it rests again. A fight with creatures leaves other players alone.
  `only-in-fights`, `spare-bystanders` and `fight-messages` in `config.yml` change this.
- The menus tell when every Path is strongest and how to play it. `strongest` and `style` in `paths.yml` change it.
- `step-behind`, the trigger `backstab` and `if-target-has` for `damage-bonus` in `abilities.yml`.
- `every` in `abilities.yml` for abilities that need several blows, and `charge` in `visuals.yml` for how that looks.
- Stronger Paths:
  - Sun: Solar Flare hits everybody around. Eternal Dawn every 8 seconds, with damage. New: Undying Flame.
    Reworked against the Frost: ice melts sooner, Solar Flare breaks it, and blows burn. New at Tier 5: Phoenix, which brings
    the player back from death on burning wings.
  - Tide: Breaker throws far and can hold and drown everybody around. King of the Sea replaces Heart of the Tide.
    New: Crashing Wave, Breaking Surge and High Tide for fights on land. Breaker every 20 seconds.
  - Echo: Shatter Note is the attack of the Warden and kills creatures at once. Perfect Pitch lets creatures glow. New:
    Dead Silence, and Sixth Sense finds ores. New: Resounding Blow and Crescendo, and Foresight lets blows miss.
  - End: Far Step every 8 seconds, with a wave where you were. Riftborn heals, and every rift is ready about twice as often.
    New: Backstep and Phantom Step, which bring the player behind whoever hits them, and Blind Spot and Unseen Blade for blows
    from behind. Half Here and Elsewhere against blows.
  - Nether: Purgatory replaces Cinder Cloak. Underworld King replaces Magma Walker.
    New: Withering Touch, and Wrath, which hits harder the less health is left. Golden hearts in every world, and Purgatory every
    25 seconds.
  - Wild: Nature's Wrath replaces Second Bloom. New: Primordial Bloom, thorns against whoever hits the player, wolves that fight
    for them, and blows that heal.
  - Stone: now clearly the toughest Path. Bulwark strikes back and draws creatures away from friends. New: Stone Skin and
    Unbroken. The ground quakes in a fight and holds whoever hits the player.
  - Storm: Slipstream and Thunderhead throw you ahead, Thunderhead every 15 seconds. New: Storm King.
    New at Tier 1: Static Charge, with lightning on every third blow, and Thunder Leap strikes twice.
  - Frost: Frost Nova, Glacial Ward and Heart of Winter freeze in a block of ice. New: Absolute Winter.
  - Void: Abyssal Domain replaces Umbral Cloak. New: Void Walker.
    New: Dread and Terror, which darken the eyes, and Nightstalker and Devouring Dark, which hit harder whoever is in the dark.
    Abyssal Domain every 40 seconds, and the veils are ready sooner.
- New effects for `abilities.yml`: zones, holding, golden hearts, bonuses for damage and mining, ores, and more.
- Effects for every Path: magic circles, crystals, waves, pillars of light and circling blocks for active abilities, for
  the strongest others and for reaching a Tier. Every Path has a symbol and two colors. `visuals.yml` changes all of it, and
  `particle-amount` in `config.yml` makes it less or more.
- The work for many players is spread over the whole second instead of one tick.
- Lighter for server and players: effects are only sent to players nearby and move on their own, outlines of ores stay
  instead of being made again every five seconds, and placeholders are only written once. When a whole farm is frozen, only
  the closest 16 get crystals and sounds, which are 246 blocks instead of 1,050 for 150 cows.
- The texts of all abilities and Paths are short enough for the menus. `docs/PATHS.md` has the whole descriptions.
- Fixed:
  - Golden hearts came back every second instead of every 30 seconds while somebody kept hitting the player.
  - The texts of Tiers with many abilities did not fit on the screen.
  - Whoever drank a stronger potion of Speed before losing their Path or entering a disabled world got Speed II back when the
    potion ended.
  - Fire, black ground and water around held creatures could stay on the screen of players who had moved away.
  - Players who were held could mount something and ride off.
  - Storm King made up to ten thunders at once.
  - Projectiles that were stopped in the air could hang there for good if their part of the world was unloaded.
  - The outline of an ore stayed for some seconds after it was mined.
  - Abilities that make blows hurt less did not work against maces and spears.
  - Protection plugins could not keep abilities from setting animals on fire.
- Connections to BurCore, BurEnchant, PlaceholderAPI and WorldGuard; Akashic is recognized.
- API for other plugins.
