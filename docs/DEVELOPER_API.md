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
| `TierAdvanceEvent` | A player has confirmed an advancement, before it is saved. No levels have been taken yet |
| `AbilityActivateEvent` | A triggered or periodic ability is about to run. Cancelling does not start the cooldown |

Administrator commands do not call the first two.

```java
@EventHandler
public void onAdvance(TierAdvanceEvent event) {
    if (event.getTier() == 4 && !hasFinishedQuest(event.getPlayer())) {
        event.setCancelled(true);
    }
}
```

## Working beside BurPath

- Attribute modifiers of BurPath have names that start with `burpath:`. They are not saved with the player.
- The melee bonus is added in `EntityDamageByEntityEvent` at the priority `LOW`, only for real swings. Damage
  you deal with `target.damage(amount, player)` gets no bonus.
- Damage reductions are applied at the priority `NORMAL`.
- BurPath teleports with the cause `ENDER_PEARL`. Cancel `PlayerTeleportEvent` to prevent it.
