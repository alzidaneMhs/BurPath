# Paths

The ten Paths with the settings BurPath comes with. Everything here can be changed, see
[Configuration](CONFIGURATION.md) and [Abilities](ABILITIES.md).

Every Path also gets the same rewards for each Tier: more health, faster mining, Speed II and melee damage.
They are listed in the [README](../README.md#tiers). A stronger ability replaces the weaker one it grew from.

## Path of the Sun

Light, warmth and fire. ID: `sun`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Sun | Ember Skin | Fire, lava and hot blocks hurt 25% less. | always |
| 1 | Initiate of the Sun | Ash Ward | Fire, lava and hot blocks hurt 50% less, and you stop burning sooner. Replaces Ember Skin. | always |
| 2 | Sunbearer | Flameborn | Fire, lava and hot blocks hurt 100% less, and you do not keep burning. Replaces Ash Ward. | always |
| 3 | Radiant Adept | Radiant Pulse | Your light regularly makes hostile creatures around you glow, even behind walls. | every 20s |
| 4 | Solar Beyonder | High Noon | A stronger pulse with a wider reach. The undead in it catch fire. Replaces Radiant Pulse. | every 16s |
|  |  | Corona | Fireballs hurt 30% less. | always |
| 5 | Eternal Solar Beyonder | Eternal Dawn | Your pulse becomes a sunrise. Hostile creatures glow and slow down, and the undead burn. Replaces High Noon. | every 12s |
|  |  | Daybreak | In bright light, creatures and their projectiles hurt 10% less. | while the condition holds |

## Path of the Tide

Oceans, currents and deep water. ID: `tide`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Tide | Held Breath | Your air lasts longer under water. | always |
| 1 | Tidewader | Deep Breath | Your air lasts much longer under water. Replaces Held Breath. | always |
|  |  | Clear Water | You see clearly while your head is under water. | while the condition holds |
| 2 | Brineborn | Gills | You breathe under water. | always |
|  |  | Swift Current | Water slows you down less. | always |
| 3 | Warden of the Reef | Wet Stone | You mine faster while your head is under water. | always |
| 4 | Deepwater Beyonder | Riptide Stride | Water hardly slows you down. Replaces Swift Current. | always |
|  |  | Pressure Hide | Drowned and guardians hurt 25% less. | always |
| 5 | Tidal Beyonder | Heart of the Tide | In water you move with the grace of a dolphin. | while the condition holds |
|  |  | Sunken Quarry | Under water you mine as fast as on land. Replaces Wet Stone. | always |

## Path of the Echo

Sound, vibration and awareness. ID: `echo`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Echo | Faint Tremor | Now and then you feel hostile creatures close to you. | every 20s |
| 1 | Hushed Ear | Sharp Ear | You feel hostile creatures from further away. Replaces Faint Tremor. | every 15s |
| 2 | Sculk-Touched | Awareness Pulse | A pulse that only you can see marks hostile creatures. Replaces Sharp Ear. | every 12s |
| 3 | Reader of Tremors | Wide Hearing | The pulse also marks animals. Replaces Awareness Pulse. | every 12s |
| 4 | Resonant Beyonder | Resonance | The pulse reaches further and comes more often. Replaces Wide Hearing. | every 8s |
| 5 | Echo Beyonder | Perfect Pitch | Nothing around you moves unheard. Replaces Resonance. | every 6s |
|  |  | Sixth Sense | You notice the moment a creature starts to hunt you, and where it is. | when it happens, then 10s cooldown |

## Path of the End

Pearls, rifts and folded space. ID: `end`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the End | Soft Landing | Ender pearls hurt 40% less. | always |
| 1 | Pearlhand | Quick Hand | Ender pearls hurt 60% less and are ready 20% sooner. Replaces Soft Landing. | always |
| 2 | Chorus-Touched | Pearl Mastery | Ender pearls hurt 80% less and are ready 40% sooner. Replaces Quick Hand. | always |
| 3 | Rift Stepper | Rift Step | When an attack leaves you badly hurt, you slip through a rift to a safe spot in sight. | when it happens, then 2m cooldown |
| 4 | Riftbound Beyonder | Rift Stride | Your rift reaches further and recovers sooner. Replaces Rift Step. | when it happens, then 80s cooldown |
| 5 | Ender Beyonder | Riftborn | Your rift reaches even further, and you leave it with Resistance. Replaces Rift Stride. | when it happens, then 1m cooldown |
|  |  | Pearl Ascendant | Ender pearls hurt 100% less and are ready 60% sooner. Replaces Pearl Mastery. | always |

## Path of the Nether

Ash, magma and hostile dimensions. ID: `nether`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Nether | Magma Walker | Magma blocks hurt 50% less. | always |
| 1 | Ashfoot | Scorched Hide | Fire and hot blocks hurt 30% less, and magma blocks even less than before. | always |
| 2 | Cinderblood | Blazing Marrow | Fire, lava and hot blocks hurt 60% less. Unlike the Sun, you are never immune. Replaces Scorched Hide. | always |
| 3 | Basalt Reaver | Old Grudge | Creatures of the Nether hurt 15% less. | always |
| 4 | Infernal Beyonder | Ashen Mantle | When an attack leaves you hurt, hot ash shields you and throws hostile creatures back. | when it happens, then 1m cooldown |
| 5 | Nether Beyonder | Infernal Mantle | The mantle comes back sooner, lasts longer and keeps fire away from you. Replaces Ashen Mantle. | when it happens, then 45s cooldown |
|  |  | Sovereign of Ash | Creatures of the Nether hurt 25% less, and fire, lava and hot blocks 75% less. Replaces Old Grudge and Blazing Marrow. | always |

## Path of the Wild

Forests, animals and survival. ID: `wild`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Wild | Green Blood | In forests, plains and other green places, food heals you 15% more. | while the condition holds |
| 1 | Sworn to the Sapling | Forager | You get hungry 15% slower. | always |
| 2 | Mossheart | Kinship | Sneak to feel where animals are. | every 5s |
| 3 | Keeper of the Grove | Thorn Friend | In green places, thorns, stings and falls hurt 40% less. | while the condition holds |
| 4 | Verdant Beyonder | Bark Mend | When you are badly hurt, your wounds close quickly for a moment. | when it happens, then 90s cooldown |
| 5 | Wild Beyonder | Heartwood | Your wounds close faster and more often, and your skin hardens like bark. Replaces Bark Mend. | when it happens, then 1m cooldown |
|  |  | Evergreen | Food heals you 30% more in every place, and you get hungry 30% slower. Replaces Green Blood and Forager. | always |

## Path of the Stone

Earth, endurance and mining. ID: `stone`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Stone | Steady Hand | You break blocks 3% faster. | always |
| 1 | Gravelhand | Quarrier | You break blocks 8% faster. Replaces Steady Hand. | always |
| 2 | Reader of Veins | Deep Miner | You break blocks 12% faster and have 1 more armor. Replaces Quarrier. | always |
| 3 | Deepslate Adept | Bedrock Bones | Falls, falling blocks, dripstone and being buried hurt 30% less. | always |
| 4 | Bedrock Beyonder | Mountain Stance | You break blocks 16% faster, have 1 more armor and are harder to push. Replaces Deep Miner. | always |
| 5 | Stone Beyonder | Living Mountain | You break blocks 22% faster, have 2 more armor and are very hard to push. Replaces Mountain Stance. | always |
|  |  | Blast Shell | Explosions hurt 20% less. | always |

## Path of the Storm

Lightning, wind and speed. ID: `storm`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Storm | Light Step | You move 3% faster. | always |
| 1 | Child of the Breeze | Tailwind | You move 6% faster. Replaces Light Step. | always |
| 2 | Gale Runner | Gale Stride | You move 8% faster and can fall a little further without getting hurt. Replaces Tailwind. | always |
| 3 | Skybreaker | Carried by Wind | Falls hurt 40% less. | always |
| 4 | Tempest Beyonder | Slipstream | Starting to sprint gives you a burst of speed. | when it happens, then 30s cooldown |
| 5 | Storm Beyonder | Thunderhead | The burst of speed lasts longer and comes back sooner. Replaces Slipstream. | when it happens, then 20s cooldown |
|  |  | Eye of the Storm | You move 12% faster. Falls hurt 70% less and lightning 75% less. Replaces Gale Stride and Carried by Wind. | always |

## Path of the Frost

Ice, snow and controlled movement. ID: `frost`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Frost | Cold Blood | Freezing hurts 50% less. | always |
| 1 | Snowstrider | Snowstride | You move 10% faster on ice and snow. | while the condition holds |
| 2 | Rimebound | Winterborn | Freezing hurts 100% less. Replaces Cold Blood. | always |
| 3 | Warden of Icicles | Rime Guard | When you are attacked, frost slows hostile creatures around you. | when it happens, then 30s cooldown |
| 4 | Glacial Beyonder | Glacial Ward | Your frost reaches further, slows more and comes back sooner. Replaces Rime Guard. | when it happens, then 25s cooldown |
| 5 | Frost Beyonder | Heart of Winter | Your frost turns into a blizzard, and ice protects you from the next blows. Replaces Glacial Ward. | when it happens, then 20s cooldown |
|  |  | Permafrost Stride | You move 20% faster on ice and snow. Replaces Snowstride. | while the condition holds |

## Path of the Void

Darkness, silence and dangerous places. ID: `void`

| Tier | Title | Ability | What it does | Works |
|---|---|---|---|---|
| 0 | Path of the Void | Dim Eyes | Darkness and Blindness wear off 50% sooner. | always |
| 1 | Duskling | Underdark | Deep underground, creatures and their projectiles hurt 10% less. | while the condition holds |
| 2 | Stalker in the Gloom | Hushed Step | Out of combat you sneak faster, and creatures notice you from 30% less far away. | while the condition holds |
| 3 | Umbral Adept | Unseen | Creatures notice you from 25% less far away. | always |
| 4 | Lightless Beyonder | Shadow Veil | When an attack leaves you badly hurt, creatures lose sight of you for a moment. Players do not. | when it happens, then 90s cooldown |
| 5 | Void Beyonder | Lightless Veil | The veil reaches further, lasts longer and comes back sooner. Replaces Shadow Veil. | when it happens, then 1m cooldown |
|  |  | One with the Dark | Creatures notice you from 40% less far away. Darkness and Blindness wear off 80% sooner. Replaces Unseen and Dim Eyes. | always |
|  |  | Night Eyes | You see clearly where there is almost no light. | while the condition holds |
