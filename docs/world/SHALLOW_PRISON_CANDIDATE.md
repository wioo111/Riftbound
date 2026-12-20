# #60 — shallow underground prison candidate (not release evidence)

One native Minecraft 1.20.1 rigid single-pool structure owns the 19 × 10 × 23 footprint. The two original #114 floor plans now have a bounded seven-stair surface approach at x=9 or x=14. The unsupported back exit is closed; the route allows return through the stairs. The existing iron gate, adjacent button, independent bypass, cell chains and hidden vanilla stronghold-corridor barrel remain. The byte-stable generator changes only 36 cells in each historical source layout, and never edits another asset family.

Placement is independent: salt 1104661428 (CRC32 of `riftstrata:shallow_prison`, fixed before searching seeds), spacing 48, separation 24, mine-set exclusion 5 chunks. In addition to the JSON exclusion, the Java candidate checks the actual active placement definitions of the named mod sets, and the actual nine critical vanilla sets. No blocks are read from future carvers, no chunk is forced and no terrain outside the authored single piece is written. A cut uses deepslate stairs; both original back apertures are solid. Layout and deterministic template data check: `python tools/generate_shallow_prison.py` or explicitly regenerate its own seven assets with `--write`.

## Initial offline evidence

- Both generated layouts: 3,503 explicitly authored positions, 316 reachable two-block interior nodes with the iron route closed; same vanilla barrel/loot table and working-path candidate reachable independently of the door. Verified native mapped stair collision shape and all four rotations. The two previous 19 × 8 × 23 #114 NBT inputs independently round-trip to the exact historic bytes.
- Mapped official Forge 47.3.0 method names, Java 17 source/target compile of the production structure passed. The mapped Minecraft native terrain and structure-set RNG preflight (`tools/qa/shallow_prison_mapped.jsh`) performs dry support/roof/exit/placement checks on 528 actual native noise columns per positive. The raw predicate scopes distinct vanilla and local sets; it is still a pre-generation simulation.
- Rigid footprints that passed, seed and chunk respectively: 2029 (67,154) arm0/0° at origin (1071,72,2473), door stand (+1080,79,+2472); 12001 (193,-38) arm0/180° at (3105,100,-601), door stand (+3096,107,-600); 948123 (501,167) arm1/90° at (8023,70,2666), door stand (+8024,77,+2680).
- Secondary variants: 2029 (-464,-614) arm1/180°, 12001 (492,-317) arm1/180°; public seed42 supports arm1 (402,-275) and arm0 (-760,64). Seed314159 had no pass in the bounded scan; do not re-tune the salt.
- Initial acceptance plan: genuine first generation from fresh copies on all three named seeds, read stock native start/SinglePoolElement and child exact rotation, validate all saved FULL footprint chunks, survival walk in then out, actual iron button and independent bypass, barrel loot interaction, dry clear street and changed-block footprint, retained existing FULL old chunk, normal four saves and no forced stop. This plan was written before the native evidence below.

## Exact Forge native two-layout evidence on the original branch object

Basis: `56e89d304d0dc69056e3c1078a757abd8031490fcac5e8bb22706e7a9e5ce170`, Java 17, Forge 47.3.0 stock `forgeserver`. Diagnostic overlay SHA-256 `4c1e618c746c2581afe8b52816dd602d21d868a703368313dca03712ac81bc03` does not ship. Each ran in a separate genuinely empty test world; the bounded fixture used regular chunk tickets, not structure placement, player movement or terrain writes. Both stopped normally with four dimension and four independent storage save lines, EOF, code 0 and no forced stop.

| Seed | Actual start chunk | Template / rotation | Saved FULL | Console log SHA-256 |
| --- | --- | --- | --- | --- |
| 2029 | (67,154) | ancient/expansion_prison_0 / NONE | 9/9 | `aad8c1866318d047c3f10ae002032c6a119c02ca5fcb246048f417f1ebc7dabd` |
| 948123 | (501,167) | ancient/expansion_prison_1 / CLOCKWISE_90 | 4/4 | `5fe37a853cb863c8caa816009553e65e6292bc89b0bb99a0cc1df9e3c87614f6` |

Each native template had seven correct steps, a dry supported surface entry, 316 traversable nodes through the closed-door bypass, the sealed rear and intact unopened vanilla loot. Independent save readback matched all 3,503 authored block names per world; stair orientation was exact and there were no unrelated references in the bounded footprint. No player walked the route, pressed the button or opened the barrel. A third native seed, interactive validation, old-edge verification and a release build remain separate.

## Seeded stronghold avoidance

Stock Flat seeds its rings from zero even for nonzero worlds. This revision keeps the radius-10 stronghold exclusion with Normal and the actual world seed. It only computes the one active vanilla stronghold set after the terrain passes. The weak keyed cache stores just the seed and an immutable list, without retaining its random-state key.

The probe binds the actual 1.20.1 server-extra archive’s stock tags (53 eligible, 35 preferred). Flat and the corrected state both yield 128 nodes, but around old-only (-13,-106) and real-seed-only (-67,-61), (138,83) and (91,27) the radius-10 results disagree for seeds 2029, 948123 and 12001. All three selected candidates, including both native geometry witnesses above, retain the same positions and rotations. The exact compiled cache received 32 concurrent submissions on four workers per seed; the real supplier ran once and returned one shared immutable list.

Reproduce with Java, the official mapped Forge classpath and original Mojang server-extra archive: set `PRISON_JAVAC_CP` to the mapped classpath, set `RIFT_VANILLA_EXTRA` to the corresponding vanilla archive, then run `jshell --class-path "$PRISON_JAVAC_CP" tools/qa/shallow_prison_mapped.jsh` from the checkout. Original native tests cover the unchanged geometry. This source update has mapped compile and controls; the corrected package native reruns are recorded below. The independent Library candidate additionally needs combined sibling-exclusion regression before any integration.

## Corrected world-seed build: fresh native reruns

With exact source `f61ccae1a287b8196fe884a644c14db17546f3c5b167cc291dbdcde23e275df1`, Forge 47.3.0 / Java 17, two isolated directories each started with no world. Ordinary bounded chunk generation, no manual placement or player action, produced both layouts. The private console observer cannot ship. Each arm stopped normally after saving all four dimensions and their independent stores.

| Seed and chunk | Layout and real structure | Saved result |
| --- | --- | --- |
| 2029, (67,154) | 0 / NONE, bbox (1071,72,2473)–(1089,81,2495) | 9/9 FULL; raw `02bdd3ff7542ddd41537c070b9e430e4e8605ff7ba7607ff87263186f9e487e5` |
| 948123, (501,167) | 1 / CLOCKWISE_90, bbox (8001,70,2666)–(8023,79,2684) | 4/4 footprint FULL; raw `66db983e2b19817206e45c102677596d8d35bb459f714c7b029318ecaebc3a4a5` |

Both recorded 3,503/3,503 authored positions, seven stairs, dry surface access, a 316-position interior path around the closed gate and the unopened original loot barrel. The corrective build retained both real sites after switching to the actual seed for vanilla stronghold placement. The native negative case, the third seed, human survival traversal/button/barrel, older boundary chunks and joint Library coverage remain pending. No release claim.
