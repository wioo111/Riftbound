# Saved seed-12001 Far Rift observer platforms

The old Forge 47.3.0 receipts used ordinary terrain generation triggered by admin chunk loads only in disposable data-only diagnostics. They did not have #74 creatures. The scanner reads stopped saves exclusively and checks named windows, motion-blocking heightmaps, saved quart biome palettes, native surface materials and two air blocks above every cell in a flat 3×3 neighborhood. It ranks larger flat 5×5 starts first. The walking footprint approximates one-block vertical steps between cardinal centers; actual arrival, light, biome jitter and runtime behavior still need verification.

| Original native data-only control | Confirmed geometrical foothold and floor |
|---|---|
| Shattered Court | (0.5,72,0.5), smooth basalt, 5×5 flat; both central AIR and R3 control independently agree. |
| Sky Isles | (-183.5,75,-213.5), end stone, 5×5 flat. Original locate at (-192,72,-192) has a FULL Sky Isles quart but heightmap 0; do not use it as a landing spot. |
| Starlit Woods | New diagnostic foothold (178.5,77,-90.5), moss, 5×5. Old locate (64,72,-64) is a FULL woods quart but heightmap 0; never use it as a landing point. |
| Void Wastes | No validated start in our saved windows. The new window is FULL and contains Void Wastes quart palettes, but no cobbled-deepslate footing or exposed alternative floor on the checked 128-high material/biome intersection. |

The new native data-only diagnostic exited normally after save and releasing both explicit force-load rectangles. It used two bounded disjoint windows (woods x96..223, z−160..−33; wastes x128..255, z112..239). A negative sampled substrate does not prove the biome can never host safe terrain. No /summon in these controls, no original route or natural spawn evidence. Use exact candidate JAR in real QA and confirm live feet and biome; preserve administrator path setup and command/summon controls separately.

    python tools/fixtures/far_rift_life/find_observer_platforms.py PATH_TO_STOPPED_SAVE --jar PATH_TO_EXACT_DATA_ONLY_JAR
