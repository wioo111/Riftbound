# #254 · Local noise investigation

A nominated listener keeps one expiring position and a secondary 3-tick projectile deduplication record. Time is server game time, and the position never grants a mob sight or a combat target. Using an axe, picking up loot, sneak toggling, the shooter's UUID or a global nearby-player scan is not substituted for a projectile landing. A nearby player must be in direct sight of the creature before any attack goal can target them. A keeper's bell can only make an existing nominated listener investigate; it cannot spawn, damage or re-ring anything.

## Signals

| Signal | Source | Maximum range |
| --- | --- | --- |
| Crouch or off-hand silent copper bell movement | Player STEP | 2 |
| Walk / sprint | Player STEP | 4.5 / 9 |
| Land / open or close container | HIT_GROUND / CONTAINER_OPEN / BLOCK_OPEN / CONTAINER_CLOSE | 8 |
| Mine / destroy | BLOCK_DESTROY | 13 |
| Anvil output collected | Forge AnvilRepairEvent and the opened vanilla menu's anvil position | 14 |
| Explosion | EXPLODE | 16 |
| Thrown projectile | PROJECTILE_LAND | 11 |
| Resonant arrow | Same impact plus LocalSound.emitLure; duplicate is folded when contiguous | 16 |
| Recently placed torch | BLOCK_PLACE + vanilla torch state | 12, watchman |
| Combat | ENTITY_DAMAGE / ENTITY_DIE | 9, corpse dog |
| Bell keeper | Successful BellBlock.attemptToRing, local extra GameEvent | 14 |

Source check: Forge 47.3.0 official-mapped Entity.vibrationAndSoundEffectsFromBlock dispatches STEP; Projectile.onHit dispatches PROJECTILE_LAND at entity hit vector or struck block; BlockItem.place emits BLOCK_PLACE with the placed state; AnvilMenu output uses vanilla levelEvent 1029/1030, so Forge's actual repair event supplies the additional localized event. Standard six near-coincident wool ray tests use vanilla's OCCLUDES_VIBRATION_SIGNALS tag and reject wool at an affected block; non-wool solids still block sight and paths. No user/world data writes.

## First slice and gates

1. In a fresh loaded mine test fixture, sprint at 8 blocks; the miner stops its swing, turns, and walks to the noise. At 6 blocks walk/sneak in a separate case; outside both ranges, compare action state and navigation requests. Repeat with the silent bell in the off hand and collect anvil output to prove deliberate interaction stays loud.
2. Use a stone wall and a wool wall. A heard position behind stone may trigger a detour but never pins the emitter as target. The fully wool-occluded ray suppresses the same stimulus.
3. Snowball into the side passage once, then spam three spaced throws from two players. Compare landed coordinates, duplicate count, memory expiry, obstructed routes, and idle mining resumption. Test an enhanced arrow's native and extra hit events against the same projectile.
4. Reload during an investigation; the ephemeral record does not cross unload/restart. Compare process/navigation cost at 0/5/20 nominated listeners, one near each other plus an equivalent batch of stock mobs, without force-loading chunks.
5. Confirm in the complete candidate using normal Survival input and record seed/coordinates, actual SHA, client clips and measured tick evidence independently of command fixtures.

Verified at this revision: official-mapped targeted Java compilation on Windows without starting Minecraft; engine call-site inspection. Native runtime, multiplayer, controlled no-load/path performance, and full integration checks are pending. The module is wired into the unified mod by Integration with LocalSound.register(modBus).
