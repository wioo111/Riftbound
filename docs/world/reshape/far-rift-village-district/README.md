# Far Rift suspended village: first expanded district

Scope: actual source-art and terrain integration prototype for issue #332.
The issue's full independent otherworld ruins target remains 180×180–300×300 and
30–60 minutes of real first exploration. This 65×65 district is a **partial**
milestone, not the completed large ruins or a native survival acceptance.

The native original two-entry pool/weights (2:1) and host remain unchanged. The
selected old deck is translated into its corresponding district asset, and the
expanded origin shifts by the same inverse rotation; the old deck world position
remains stable except where ordinary legal vertical adaptation is needed. Old
source IDs/bytes remain intact for old starts. Each new asset preserves the
original 318/299 exact rows including both original barrel block entities.
The newly active native piece stores the new district asset and actual two
exterior approach descriptors.

## Player route and intended experience

- The northern five-wide marked approach enters a civic arch, then the original
  deck between recognizable low dwellings. Its ring opens sightlines to the
  low timber loading derrick and the high broken archive. A south service stall
  and preserved central stores remain a recognizable reference for return.
- The west bridge descends four levels to the workshop: actual craft stations,
  pulley load, lower patrol lane, and a second reachable work balcony. It has
  genuine iron/coal/amethyst supplies. A finite hound guards the open yard.
- The east bridge ascends four levels to a broken masonry arcade with raised
  archive platform, readable stairs and a guarded viewing ledge. Existing
  fallen-star and ender-pearl materials are the actual reward here.
- Two sentinels and two hounds have exact persistent native source anchors in
  clearance-tested open areas. Players can use cover and return through the
  central ring instead of being forced through a sealed fight.
- The southern marked approach has an existing amethyst-shard return-use
  supply cache. It uses the existing world relay/return mechanics; no new
  portal system. A complete native route from district to the actual relay
  is still unmeasured, and an owned landing cannot advertise external OPEN.

## Evidence and review state

- [Axonometric voxel projection](district-axonometric.png) and [top view](district-top.png)
  are rendered from the actual generated NBT source rows, not from a concept
  drawing or an in-game renderer.
- First static projection exposed flat silhouette and insufficient west/east
  distinct vertical form; revised the crane platform, broken upper archive,
  civic arch and rock strata. Exact original cells retained.
- Source route validation caught the east bridge shoulder overriding one stair
  and an archive barrel blocking the ledge. Repaired both and re-ran. Native
  hound width 1.02 required a true nine-cell clear footprint; moved east
  authored anchor within the intended open archive patrol zone.
- Run python -B tools/generate_far_rift_village_district.py to check exact generated
  bytes, old row/BE preservation, four residents, three new caches, all three
  floor levels, both outer approaches, work balcony, archive ledge, all actual
  cache access and 1141 reachable explicit three-high source standing cells.
  The discrete stair model is not a Forge collision/AI simulation.
- Run python -B tools/check_recovery_floating_surfaces.py to check all source
  variants and actual root-relative rotation/reference bounds.
- Required next: independent art review from player perspectives, actual
  Forge fresh selected root(s) without seed substitution, cold source
  residents/chests, walk stairs and return route, genuine native combat
  and reward acquisition, survival route without commands. No such native
  result is asserted here.
