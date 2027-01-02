# Developer API

Everything in the package `io.github.azenenen.burpath.api`. Other packages can change at any time.

Compile against the jar and add `softdepend: [BurPath]` to your `plugin.yml`. Use it on the main thread.

```java
BurPathApi burPath = Bukkit.getServicesManager().load(BurPathApi.class);
if (burPath != null) {
    burPath.profile(player).ifPresent(profile ->
            player.sendMessage(profile.pathName() + ", Tier " + profile.tier() + ", " + profile.title()));
}
```

| Method | Returns |
|---|---|
| `paths()` | IDs of all Paths |
| `profile(player)` | Path, Tier and title. Empty without a Path and while the player is still being loaded |
| `hasAbility(player, id)` | Whether the player has unlocked an ability, it is on and nothing has replaced it |

`BurPathApi` cannot change Paths or Tiers. Use the administrator commands for that.

## Events

All of them can be cancelled and run on the main thread.

| Event | When |
|---|---|
| `PathSelectEvent` | A player has confirmed a Path, before it is saved |
| `TierAdvanceEvent` | A player has confirmed an advancement, before it is saved. Path level and quest have been checked, and no levels have been taken yet |
| `AbilityActivateEvent` | A triggered, periodic or active ability is about to run. Cancelling does not start the cooldown. A periodic one that finds nothing to do tries again every second, with this event each time. Returning with a `way-back` calls it once more. One that only works in a fight does not call it before there is one |

Administrator commands do not call the first two.

```java
@EventHandler
public void onAdvance(TierAdvanceEvent event) {
    if (event.getTier() == 4 && !hasVisitedTheTemple(event.getPlayer())) {
        event.setCancelled(true);
    }
}
```

## Working beside BurPath

- Attribute modifiers of BurPath have names that start with `burpath:`. They are not saved with the player.
- The melee bonus is added in `EntityDamageByEntityEvent` at the priority `LOW`, only for real swings. Damage
  you deal with `target.damage(amount, player)` gets no bonus.
- Damage reductions are applied at the priority `NORMAL`.
- Damage of an ability has the cause `MAGIC`, `SONIC_BOOM`, `LIGHTNING`, `THORNS` or `DRAGON_BREATH`, never
  `ENTITY_ATTACK`, and names the player as the attacker.
- Creatures that cannot move have their AI turned off for that time, and `burpath:held` in their persistent data.
- Active abilities listen to `PlayerSwapHandItemsEvent` at the priority `NORMAL` and cancel it. If your plugin has cancelled
  it before, BurPath does nothing.
- Experience is counted from `PlayerExpChangeEvent` at the priority `MONITOR`.
- BurPath teleports with the cause `ENDER_PEARL`. Cancel `PlayerTeleportEvent` to prevent it.

## Together with BurCore

If BurCore is installed, BurPath announces `BurPathApi` in the version 1.0.0 and tells BurCore the Path and Tier of attacker and victim. Other
plugins can then use both without checking for BurPath themselves. It does not change damage through BurCore.
