# BurPath

Supernatural Paths for Paper and Purpur survival servers. Every player chooses one of ten Paths, gets an
ability right away, and grows with their experience level until they are a Beyonder.

> **Status: not tried on a real server yet.** Version 1.0.0 is covered by 160 automated tests on a simulated
> server. Those cannot show how it looks, sounds and feels, and they do not run other plugins. Use a test
> server first and go through [Testing](docs/TESTING.md).

- Ten Paths: Sun, Tide, Echo, End, Nether, Wild, Stone, Storm, Frost and Void, with 75 abilities.
- Six Tiers, 0 to 5. Each one adds abilities, health, a title and more.
- Menus for choosing, for the profile, for advancing and for administrators.
- Titles in chat, and placeholders for scoreboards and tab lists.
- Requirements, rewards, abilities, texts, sounds and icons are all in YAML files. New Paths need no code.
- Works without other plugins and without a resource pack.

## Quick start

1. Put `BurPath-1.0.0.jar` into `plugins/` and start the server.
2. Join. After two seconds the selection opens. `/burpath choose` opens it again.
3. `/burpath` shows your profile. When your experience level is high enough, the button at the bottom
   advances you.
4. To try something without collecting levels: `/burpath admin settier <player> 4`.

## Tiers

The levels are Minecraft experience levels. They are **not used up** unless you turn that on.

| Tier | Level | Rewards for every Path |
|---|---|---|
| 0 | - | First ability |
| 1 | 100 | +1 health, 5% faster mining |
| 2 | 150 | +2 health, permanent Speed II |
| 3 | 200 | +2 health |
| 4 | 300 | +5 health, +2 melee damage, Beyonder title |
| 5 | 400 | +2 health, final abilities, final Beyonder title |

Rewards add up, so Tier 5 has 12 more health points (6 hearts). [Paths](docs/PATHS.md) lists all abilities.

## Requirements

- Paper or Purpur 1.21.11. See [compatibility](docs/COMPATIBILITY.md) for what was checked.
- Java 21 or newer.
- Optional: BurEnchant, Akashic, PlaceholderAPI, WorldGuard.

## Documentation

- [Paths and their abilities](docs/PATHS.md)
- [Configuration, commands, permissions, placeholders and backups](docs/CONFIGURATION.md)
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
