# 0.13 local biomes: three-seed regression checkpoint

This checkpoint describes the **angle-alignment candidate**, production JAR SHA-256
`4e7426951e486d837be63a71e175bc5164b00a122a9830664d0bc3777cd66a20`.
The production rebuild, reobfuscation and historical suite passed. Each seed ran in
an isolated normal Forge 47.3.0 world. The three server processes saved all three
dimensions and exited 0. Candidate 948123 did not meet the acceptance assertions,
despite normal Forge exit. No /place was used.

| Seed | Corruption: nearest natural structure X/Z, biome query, saved local quart cells | Crimson: structure X/Z, query at same X/Z and Y=0, saved local quart cells | Actual saved biome at new Crimson standing point |
|---|---|---|---|
| 12001 | -224,272; biome -224,0,272; 2169 | -512,48; 3397 | (-527,-30,33), Crimson |
| 948123 | -320,-496; biome 352,0,-400 (678 blocks apart), no target cells in 49 FULL chunks at the old structure | -288,1312; 3396 | (-273,-41,1327), savanna |
| -50119 | -416,-448; biome -416,0,-448; 2154 | -224,-496; 3396 | (-209,-32,-481), Crimson |

Each of the three worlds rejected a Corruption query in the Nether and a Crimson
query in the End. The inspected hall stand cells are actual independent saved
biome palettes selected by the vanilla nearest-quart rule; no client F3 screenshots
were produced. The two passing Crimson hall points have two blocks of air and
Y≤35. These checks do not prove live Boss activation, full entry/return, or
resummoning/reload behavior.

## Why 948123 missed, and what the next source changes do

- **Corruption at a forest boundary:** At (-312,-488), the sampled chunk center,
  saved vanilla terrain was plains at Y=-16, 0, 42, 64, 75, 90 and at
  its ground. At the rotated template interior (e.g. -308,-484), all
  corresponding sampled heights were forest. The next source change keeps
  the successful center fast path. Only on a Corruption miss does it query,
  in order and short-circuiting, the four representative rotated template
  interior points. The sampler-keyed result cache is unchanged. It uses the
  original vanilla climate source, no block/chunk access. This is reconciliation
  with the footprint, not a claim that all independently valid structure and
  biome placements are identical.
- **Crimson hall slightly too deep:** The next source change lowers only the
  vertical center from Y=-4 to Y=-16. Radii, global depth clamp, parent-family
  anchor, structure geometry, starting depth, ladder routes, item and Boss rules
  remain fixed. The recorded hall quart is (-69,-11,331), physically at
  Y=-44 at its quart origin. Re-evaluating the exact three archived hall quart
  inputs changes predicted inclusion from yes/no/yes to yes/yes/yes. The
  registered biome's center at Y=0 continues to satisfy the geometry in all
  three cases. This is a deterministic geometry test, not evidence from a
  new Forge run.

Retest on the next reobfuscated JAR: 948123 first, then 12001 and -50119.
Check both local structures, complete saved Anvil palettes and hall coordinates.
Exact public 0.12 upgrade, Superflat negative, client F3, exploration and boss
interactions still need dedicated runs. The remote draft remains unmerged.
