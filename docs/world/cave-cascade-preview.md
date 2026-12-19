# #61 Cave Cascade: contained short drop beside a dry passage

Private source-only preview on accepted stage ed1ea5c. The design isolates
only cave_cascade from #70: one two-cell water column, original glass sides,
one tuff footing and three dry calcite blocks. The original had two still
sources; the preview uses one vanilla source above an actual vanilla falling
block and one additional glass cap. It is a visible enclosed small drop,
not an open waterfall, a fillable basin, a new system, or a water prerequisite
for movement. Players can walk past it on an existing two-wide dry side lane.
Breaking a glass wall intentionally may release ordinary vanilla water.

The unchanged three data files attach rarity 1/10, in-square, uniform
Y -42…34 and the biome filter to original Lush Caves/Dripstone Caves. The
actual center plus chosen natural side-lane endpoints must sample that same
biome family. WorldGenRegion center only, no existing structure starts or
references, all 15 targets real dry air, all 4 foundation slots with natural
sturdy support, both ends connected in a contiguous two-high side lane
without terrain edits. No forcing other chunks, changes to spawning, new
currency/resource chains, or prior gameplay-state changes.

Before any water write all 13 dry cells must set successfully and read back
as full dry containment. This closes all 10 outward wet faces; no liquid can
escape through the closed designed footprint. Vanilla falling water goes in
before the sole source, after closure, with one scheduled native fluid tick
per wet block. The feature does not add an update loop. An unexpected failed
dry placement cannot start fluid; a failed second wet set does not put water
outside its already verified seal. Tests do not substitute for native fluid
state, closed save/reload, or player traversal.

Pure shape checks test all faces, every occupied/wet target failure and
every missing seal, 36 origins and lane/floor/biome negatives. Source uses
actual vanilla FluidState.createLegacyBlock; native font/visuals are not
claimed. Native acceptance should qualify two exact states at actual tick 1
and later settled/reloaded state, original normal spawn versus exact baseline,
unchanged outside fluid block states and untouched 2-wide path. Existing
already-FULL world and /place negatives must be separate; no duplicate
growth, new patches, broad #70 code, or test command inside natural results.

Archived native geometry-only preflight (before this slice existed): two fixed
3×3 input windows reused from retained e76 Anvil archive, seed 12001 around
chunk (-3,7) and seed -50119 around (-12,-9), both 9 FULL. First window lacked
a matching nonstructure cave palette. Second had 15,264 eligible saved cave
quart cells, 1,616 with origin foot/head dry and 733 complete dry vessel
envelopes. None retained all four required same-height native supports or a
verified two-wide side lane together. This is a post-generation geometry proxy
on two old windows, no candidate loaded and no actual placement/flow evidence.
Do not weaken the vessel or claim novelty/geometric frequency from it. Sample
later under fixed cave windows and compare matched baseline states after review.
