# Riftstrata 0.19.0 — natural record acquisition, isolated server QA

Package under test SHA256:
`5b38677fc0136855b24b3bb5d07fd33a27d91c6813d1d28c88a4709f2fc71ae6`.
Forge 47.3.0 / Java 17 actual dedicated server; embedded synthetic survival
player; original randomly populated unopened natural container; actual native
right-click action and menu shift-click; inventory registry identity check.

All five records have at least one natural `StructureStart` and unchanged
original loot-table container with a reachable adjacent two-block approach and
native survival menu opening. Four have positive survival inventory transfer.
No /give, /place, chest-seed modification, loot-rate modification or reopening
already rolled boxes. Chunk loading and position setup were QA-assisted. No
human GUI, travel from spawn, or full survival journey claimed.

| Item | Actual native world seed | Natural start chunk | Native container xyz | Original loot seed | Verified result |
|---|---:|---|---|---:|---|
| I39 record_snowline | -50119 | 340,227 | 5437,94,3648 | 2351166111727656350 | Native open, chance missed |
| I39 record_snowline | 2066779 | -878,729 | -14048,145,11652 | -2966314285399456073 | Native open, chance missed |
| I40 record_last_bell | 2029 | 48,16 | 761,140,237 | 5306671201256906065 | ChestMenu slot13, transferred |
| I41 record_purple_earth | 2029 | 83,-118 | 1308,40,-1873 | 7014428283699963869 | ChestMenu slot12, transferred |
| I42 record_sunken_ship | -50119 | 55,-115 | 886,43,-1830 | -7012036237681473160 | ChestMenu slot23, transferred |
| I43 record_stars_fall | 2066779 Far Rift | -291,273 | -4644,82,4388 | 6995294646325231755 | ChestMenu slot24, transferred |

I39 chest pool uses a 0.15 random chance. Two independent natural opens did
not contain the record; the missing positive remains HOLD, not a defect based
solely on these two rolls. Unbrushed natural ice archaeology blocks were read
from saved MCA NBT at (5435,94,3644) and (-14045,145,11656) respectively.
They are original `riftstrata:archaeology/ice` blocks; no brush result asserted.

The first server saved proven I40/I41 outcomes. Subsequently the native
`/locate structure riftstrata:shallow_ice_temple` command crossed the 180 s
watchdog. The crash stack reached MicroIceTempleStructure.surface through
LocateCommand and ChunkGenerator. This is a real debug-command performance
problem, not evidence that ordinary walking/exploration freezes.

The second and third runs used bounded native structure candidate checks,
then actual chunk generation and original container access, and cleanly saved
all dimensions and exited status 0. These avoid the expensive /locate search.

## Evidence
- run-2029/console.log SHA256 d443661000f69745cd002d613b1203b59feeab90afe47389b7b1a34f4ffba015
- run-2029/crash-reports/crash-2026-12-22_13.50.54-server.txt SHA256 f1b2de9a91962b6f540ba8c6365bc1e0cec81dfb3cb94698cd29c9842683fe30
- run-v2--50119/console.log SHA256 a97a98ecfb3154892230c91b566e66db39379480651641c0e8db73d4aaa35165
- run-v2--50119/receipt.json
- run-v3-2066779/console.log SHA256 83aaa1ecc4e79f2c7d484801b0adb044d27c227985fb7d954919699269c62ab8
- run-v3-2066779/receipt.json

Next gate I39 acquisition from a fresh, original naturally generated ice
container. V4 scanner prioritizes cold biome candidates, verifies original
native structure generation, and loads only valid bounded candidate regions.
