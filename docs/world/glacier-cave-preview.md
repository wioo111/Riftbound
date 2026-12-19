# #61 Glacier Cave / ice ribs standalone preview

Parent: exact crystal-only e76ffbb2. Glacier originates in #70 3c4324a's separate
`LocalLandform.Kind.GLACIER` (two distinct ice ribs); the installed crystal's
`NoneFeatureConfiguration` cannot select another shape. Three new resource files
wire one distinct `riftbound:glacier_cave` feature; no unused biome tag, no lake and
no broader seven-kind Java class. The original `deep_dark` placement alternative
is deliberately excluded: the selected preview uses actual Frozen Peaks/Snowy
Slopes at origin and both ends, rather than treating Deep Dark as cold.
Single candidate at each accepted rarity-filter pass, original uniform Y -42…34;
27 untouched three-wide dry foot/head columns with solid native rock or ice support.
The two end rows are outside the rib length; they do not prove access from surface.
Generation-only WorldGenRegion and its own center chunk; no structure starts or
references; both ribs fully preflighted before first write. Exactly 22 packed ice
and 6 blue ice targets, all replacing air. No terrain cuts, fluid writes, or clocks.

Run the pure Java shape test against actual `GlacierShape.java`. It enumerates
every origin and checks rib counts, footprint confinement and disjoint route.
Exact Forge-mapped source compilation is a separate check. Neither proves that
the natural rarity/height draw found usable cold rock or a player walked here.

## Native entry/exit gate (open)
Use paired clean same-seed Forge 47.3.0 normal worlds under a bounded test load.
Freeze a few Frozen Peaks/Snowy Slopes windows via the baseline locate first.
No `/place` or `/setblock` in positive worlds; save/stop and read the resulting
FULL chunks. On a candidate anchor, record dimension, seed, nearest entry,
actual biome at x-4/x/x+4, 22 packed-ice and 6 blue-ice exact positions and
the two air and one support blocks at each of 27 corridor positions. Require
28 matching baseline air→ice deltas plus unchanged corridor at that anchor;
natural pre-existing ice is not proof. Try the path with basic equipment for
survival usability. For old saves, copy untouched FULL chunks, load/save them
with the preview without forcing feature placement, and compare decoded block
states against the retained copy. An independently isolated `/place feature
riftbound:glacier_cave` negative should write no ice. No positive native result
or performance measured in this preview.
