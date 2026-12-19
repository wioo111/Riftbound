# #61 Obsidian Rift: dry badlands surface preview

This slice adds the blackstone-and-obsidian double rib from #70 without its
generic LocalLandform or its unrelated registrations. The base is the accepted
crystal-only stage at `19d044f80d37f3b583a5d7478d241a98a267850b06cccaf0507c4afbbf07acec`.
No separate archive, ores, recipes, loot, items, blocks, biome, fluid, gameplay
state or forced progression is needed. The surface formation uses 14 basalt
footings, 14 blackstone footings and 29 obsidian voxels, exactly 57 writes.

Normal worldgen uses the original in-square rarity 1/16 and native
MOTION_BLOCKING_NO_LEAVES surface step in Badlands, Eroded Badlands and Wooded
Badlands. Origin, both path ends and both lateral ends must sample the same
allowed family. Production requires a WorldGenRegion centered on the target
chunk, with no known structure starts or references. Preflight verifies all
55 existing support columns (including sandstone or sturdy terracotta/stone,
and sand only on sturdy natural rock), all 57 dry air destinations and the
untouched 3×9 dry lane two air blocks tall. The lane goes one block past each
end of the raised ribs. No path, floor or fluid block is edited. Connected
native terrain beyond the two ends and actual discovery frequency are open.

## Reproducible preflight and held native checks

Run the pure `tools/world/ObsidianRiftShapeCheck.java` against
`ObsidianRiftShape.java` under JDK 17. It compares each voxel to the #70
silhouette, individually blocks every dry or support cell, and tests all
36 legal in-chunk centers; a separate Forge-mapped compile checks real APIs.

Freeze vanilla nearest Badlands/eroded/wooded positions from origin for the
registered seeds 12001, 948123 and -50119 before looking for positives. For
a first bounded check sample both versions on the same at-most-three deduped
5×5 windows per seed (≤225 total core chunks); document any command-assisted
chunk population. Never invoke /place or modify blocks in a natural-positive
world. Save and stop, inspect native FULL Anvil with actual biome, candidate
57 air→precise block deltas against the pinned comparator, and unchanged
floor/air across all 27 route columns. Report denominator, naturally dry
and supported control candidate counts and zero honestly. Separate old-FULL
upgrade comparison and /place negative copy; do not substitute an old saved
formation for a new positive or write the user's world. Client walkability
beyond the guard, collision, distribution and performance are unmeasured.
