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
- Active abilities, quests, ceremonies, parties and artifacts, as section 18 asks.

## Rules

- **Everything is derived from the saved Path and Tier.** Rewards are not handed out once and remembered, but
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
- **The Echo does not find players** unless `balance.detect-players` is on. Seeing players through walls would decide
  fights and spoil hidden bases.
- **Respawning gives full health including the bonus.** Joining and advancing do not heal.
- **Added:** `/burpath admin disable` and `enable` with the permission `burpath.admin.abilities`, because section 14 asks
  for a way to turn off problematic abilities immediately. Also `/burpath help`.
- **Names are original.** No names, sequences or symbols of *Lord of the Mysteries* are used. `Beyonder` is in the
  titles because the specification requires it.
