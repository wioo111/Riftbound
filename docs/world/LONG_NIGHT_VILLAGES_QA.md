# Long Night: village source and test contract (#273)

Each of three genuine Jigsaw structures generates independently of ordinary and zombie villages. One rare weighted structure set, biome admission per village and exclusion around the vanilla village set. No village registry files or existing chunks are modified.

| Village | Terrain admissions | Native resident entities in template |
|---|---|---|
| Declining | plains, sunflower plains, meadow | cartographer and toolsmith |
| Lost | forest, pine taiga, taiga, windswept forest | no villagers; hostile ecology owned by D |
| Cursed | swamp and dark forest | cartographer, toolsmith, one unemployed resident; night anomalies owned by C/G |

Native Jigsaw template owns the road, broken belfry, church with walk-down crypt, smith, cartography house, henhouse, dry lanes and fallow field. There are two ramped thresholds. For loaded native starts, the authored entry is local (0,1,1); the sign, lectern, frame and cartographer barrel have explicit local markers in the code. Rotation uses the vanilla template transform. A owns additive loot; B owns the original-compatible wrapper IDs. Existing trade and POI systems stay active.

Rebuild/check with python tools/generate_long_night_villages.py [--check] and python tools/verify_long_night_villages.py. The latter checks authored terrain and traces, not natural world placement. Runtime evidentiary gate: three fresh seeds in a real Forge server, regular player reaches the chart marker from adjacent native terrain, crypt exit returns to entrance, no doubled persistent UUIDs after exact cold restart, cursed residents/behavior show expected day/night transition, and stock village comparison. This change does not yet attach native seed evidence.
