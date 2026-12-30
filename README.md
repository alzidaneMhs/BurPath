# BurPath

Supernatural Paths for Paper and Purpur survival servers. Every player chooses one of ten Paths, gets an
ability right away, and grows with the experience they collect until they are a Beyonder.

> **Status: hardly tried on a real server.** Version 1.0.0 is covered by 382 automated tests on a simulated
> server. The owner has tried an earlier build on a real one, but not yet the stronger abilities of this build.
> The tests cannot show how it looks, sounds and feels, and they do not run other plugins. Use a test server
> first and go through [Testing](docs/TESTING.md).

- Ten Paths: Sun, Tide, Echo, End, Nether, Wild, Stone, Storm, Frost and Void, with 125 abilities. Some are strongest early, others late.
- One ability of every Path is started by the player: sneak and press F.
- A Path sleeps until its player fights, so nobody gets into a fight by accident.
- In a fight, abilities reach every creature and every player nearby. Pets and the own team are safe, and settings limit the rest.
- Magic circles, crystals, waves and pillars of light for every Path, without a resource pack.
- Six Tiers, 0 to 5. Each one adds abilities, health, a title and more.
- Experience counts for the Path for good. Dying and enchanting do not take it away.
- A quest for every Tier of every Path.
- `/burpath top` shows who got furthest.
- Menus for choosing, for the profile, for advancing and for administrators.
- Titles in chat, and placeholders for scoreboards and tab lists.
- Requirements, quests, rewards, abilities, effects, texts, sounds and icons are all in YAML files. New Paths need no code.
- Works without other plugins.

## Quick start

1. Put `BurPath-1.0.0.jar` into `plugins/` and start the server.
2. Join. After two seconds the selection opens. `/burpath choose` opens it again.
3. `/burpath` shows your profile with your Path level and your quest. When both are enough, the button at the
   bottom advances you.
4. To try something without collecting levels: `/burpath admin settier <player> 4`.

A server that already has BurPath: stop it, copy `plugins/BurPath/` somewhere safe, replace the jar and start.
[Updating](docs/CONFIGURATION.md#updating) says what happens to your files and players.

## Tiers

The levels are **Path levels**: every experience point a player collects counts for them, and nothing takes them
away. A level needs as many points as the same level of Minecraft. If you would rather use the level above the
experience bar, there is [a setting](docs/CONFIGURATION.md#common-changes) for that.

Every Tier also has a quest, for example to defeat 40 blazes. [Paths](docs/PATHS.md) lists them.

| Tier | Path level | Rewards for every Path |
|---|---|---|
| 0 | - | First ability |
| 1 | 100 | +1 health, 5% faster mining |
| 2 | 200 | +2 health, permanent Speed II |
| 3 | 300 | +2 health |
| 4 | 400 | +5 health, +2 melee damage, Beyonder title |
| 5 | 500 | +2 health, final abilities, final Beyonder title |

Rewards add up, so Tier 5 has 12 more health points (6 hearts). [Paths](docs/PATHS.md) lists all
abilities.

## Requirements

- Paper or Purpur 1.21.11. See [compatibility](docs/COMPATIBILITY.md) for what was checked.
- Java 21 or newer.
- Optional: BurCore, BurEnchant, Akashic, PlaceholderAPI, WorldGuard.

## Documentation

- [Paths, their abilities and quests](docs/PATHS.md)
- [Configuration, looks, commands, permissions, placeholders and backups](docs/CONFIGURATION.md)
- [Writing abilities](docs/ABILITIES.md)
- [Compatibility and known limitations](docs/COMPATIBILITY.md)
- [Testing on a server](docs/TESTING.md)
- [Developer API](docs/DEVELOPER_API.md)
- [Decisions](docs/DECISIONS.md)

## Build

Building needs JDK 25, because the compatibility check reads the 26.x API.

```
./gradlew build
```

This writes the plugin to `build/libs/`, runs the tests and compiles the sources against a newer Paper API.
`libs/BurEnchant-0.1.0.jar` is only used for compiling and testing.

If Gradle stops with `Unable to establish loopback connection` on Windows (PowerShell):

```
$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:\Users\Public'
```

## License

[MIT](LICENSE)
