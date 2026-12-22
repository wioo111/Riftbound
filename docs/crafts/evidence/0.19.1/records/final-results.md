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

## Final additional I39 evidence

- Third independent fresh original natural ice temple:
  seed 120793123, native start chunk (-2298,859), all 25 bounded chunks
  loaded, original chest (-36755,155,13747), original loot seed
  -2358188945345496409. Native SURVIVAL right-click returned CONSUME and actual
  ChestMenu; random 15% pool missed again (slot=-1, transfer=false).
  Four dimensions saved, server exit 0.
- Real Forge loaded exact production loot table, drew fixed seeds 1 through
  256 using native LootTable.getRandomItems with chest parameters. 36/256
  produced one record (14.0625%), 220/256 did not. No duplicates.
  Controlled sky-lab chest with original unmodified table and first positive
  test seed 29 used the actual native player action, ChestMenu slot18 and
  survival inventory shift-click, transfer=true. This controlled chest is
  explicitly not naturally generated and provides separate loot/transfer
  mechanism evidence.
- Expanded search used random-spread placement and a cold-biome heuristic,
  then exact native Structure.generate on screened candidates. The
  cross-seed RandomState reproduced both previously proven native starts:
  2066779 (-878,729), -50119 (340,227). Additional bounded screens:
  2066779 indices 968–16640 (15,673 grid cells, 80 cold-screened candidates,
  0 valid); -50119 16,641 grid cells, 152 cold-screened candidates, one
  previously proven start; 120793123 16,641 grid cells, 129 cold-screened
  candidates, one new valid start, subsequently genuinely generated and
  opened; 2029 16,641 grid cells, 148 cold-screened candidates, 0 valid.
  This is a heuristic candidate search, not an exhaustive proof of world
  frequency; its rejection of warm candidates does not establish that each
  rejected placement could never generate.
- Naturally acquiring I39 remains unverified; three independently opened
  natural chests all missed. The production table and actual native
  inventory-acquisition mechanism pass the controlled test. No production
  code, table seed, world generation parameters or chance changed.

Additional evidence:
- run-v4-2066779/console.log SHA256 45ac0aa2ec4c6be41f2e417fc3b2bb1efeeb704191bd21473b48ab7bf5a2b2d9
- run-v4-cross-seeds/console.log SHA256 456458dddfd26bb0adee20434fec66828f539962a18fcb0efc5062dd11a330a2
- run-v5-ice-final/console.log SHA256 c8fe65ced91f3394f1b7bf0016801cda3c9520a027cf3376b17e10bef5a7c4ce
- run-v5-ice-final/receipt.json
- run-v6-120793123/console.log SHA256 b8469edf270c6b4923215b6404108790b379cd702a706962cc26d8a13c19d7a8
- run-v6-120793123/receipt.json
- run-v7-last-screen/console.log SHA256 81755c5dc83f1d333f6f0ebdf6b3248e3fb8ea1de5617e14ccfc680c5e8926ef

Final: natural sources/menu openings proven for 5/5; positive natural
acquisition 4/5; I39 controlled production loot and native inventory
acquisition proven; human gameplay, GUI and listening not performed by this
workstream. No issue/PR/release mutation. Separate real `/locate` watchdog
warning retained.
