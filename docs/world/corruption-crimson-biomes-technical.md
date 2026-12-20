# Issue #35: bounded underground biomes (technical candidate)

IDs: `riftstrata:corruption` and `riftstrata:crimson`. Display name keys are
`biome.riftstrata.corruption` and `biome.riftstrata.crimson` (shared translation
work belongs to the integrator). No Forge/TerraBlender/Mixin dependency is added.
The existing Forge 47.3.0 coremod loader applies two post-return hooks:

| Owner | SRG | Descriptor | Stage |
|---|---|---|---|
| MultiNoiseBiomeSource | m_203407_ | (IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder; | Return a custom registry holder only inside a matching local envelope |
| BiomeSource | m_207840_ | ()Ljava/util/Set; | Extend the already-computed candidate set even if it was cached early |

These are the exact 1.20.1 descriptors in ForgeGradle's SRG → official mapping.
The target is bound to a single vanilla Overworld source instance on
`ServerAboutToStartEvent`. It rejects custom generator/source classes, nondefault noise
settings or parameters, shared source objects across dimensions, and missing biome/placement
data. The original codec, generator and preset remain unchanged. Net/End and a
non-default datapack generator must remain unmodified. Existing FULL chunk biome
palettes/structures remain as stored. A generation API such as `/locate biome`
queries the source rather than the saved chunk at a coordinate, so at an old/new
boundary read the actual saved local biome separately with F3 or `execute if biome`.

Rift locations use current random-spread placement geometry, a vanilla surface-family
check at the placement anchor plus bounded ellipsoid and depth. They do not read
chunks, inspect structures, or scan for placements. Each query checks at most four
candidate placement cells per feature and caches 64 positions per site and per active
server, with no worker-thread retention. The forest/taiga and warm-family tags help
correlate structures and local biomes. Exclusions, blending and underground conversion
may cause one to exist independently of the other. Generation must be measured from
real ordinary worlds, not inferred from the JSON or structure locations.

Corruption keeps the published seal, rift layouts and stock Boss progression.
Crimson retains the old `nest_0`/`nest_1` assets unchanged so old starts can read
them. It chooses two new layouts for newly placed structures. The red upper galleries
give access to two independent long shafts, with rest ledges, down to a covered
summoning hall and ordinary materials for one ordinary bloody spine craft. No free Boss
or finished summoning item is placed. At surface projection Y≤139 the stand has
Y≤35; higher sites and extreme collisions need real seed validation, not a guarantee.
The earlier seed 12001 Crimson chamber was around Y=58. A reading there can
legitimately show a vanilla biome. On 0.13 measure both the new lower hall at its
actual saved marker and points within the generated biome footprint, plus an
outside-depth control. Compare client F3 and server/saved palette at the exact
same XYZ; report separately if hall location and biome do not coincide.
Existing recipe, item behavior, sky test, non-peaceful gate and collision/guard-ring
tests remain unchanged. The deeper room is reachable from both entrances and the
Python geometry test exercises eight candidate spawn angles in each variant.

## Exact acceptance steps after Forge slot is assigned

1. On the candidate SHA, build reobfuscated production JAR and run history +
   `python tools/check_corruption.py --vanilla-jar <official Minecraft jar>`.
   Inspect JAR for Forge coremod script, JSON biomes and both original/new structures.
2. Isolated Forge normal worlds with structures enabled: seeds 12001, 948123, -50119.
   For each, run `locate structure riftstrata:corruption_rift` and its crimson
   equivalent. At the two coordinates query `locate biome riftstrata:<id>`
   with an explicit local origin around Y=0 and record the result plus distance.
   Do not use /place. Load only 7×7 for the test, wait for chunk readiness, save and
   stop. Create `.riftstrata-biome-qa` in that disposable world and run
   `python tools/fixtures/biomes/inspect_world.py <world> <corruption|crimson> <x> <z>`.
   It inspects independent Anvil quart palettes and actual natural starts and markers,
   reports target footprint, boundary and sampled fractions by Y. Check saved
   `execute if biome` or F3 for each interior and at each edge. A nearby locate
   receipt alone does not pass.
3. Repeat from a copy of older *QA-only* saves with FULL structure chunks and adjacent
   ungenerated land; compare old structures/biome palettes and item/room accessibility.
   Save+reload between two real Eater seal uses; require a single root UUID and
   spent=true persistence. In Crimson use actual existing spine at the covered stand;
   confirm boss UUID, stack consumption, nearby repeat rejection and no second boss
   on rejoin. Record whether movement/inputs were human, automated or commands.
4. Negative scope: Nether/End, flat, non-default noise settings preset, restart and
   second integrated-server world. Check outside depth and coverage. Confirm no extra
   dimensions, custom codec in level.dat, forced chunks or old biome palette changes.
   Check production and dedicated server logs for launch failures/feature-order cycles.
5. Pair identical seed/regions on old and new production JAR with dedicated sequential
   server sessions and stable JVM settings. Time bounded command-to-ready 3×3 windows
   excluding startup and flush; summarize raw samples, poll granularity and limits.
   Keep Forge client F3 and visual route/exit screenshots distinct from console checks.

Status: implementation/geometry only until production build, server and client pass.
