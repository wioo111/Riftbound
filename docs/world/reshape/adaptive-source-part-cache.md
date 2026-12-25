# Adaptive native source part cache

Scope: immutable decoded source geometry only. The world generator, native
structure start choice, terrain writer, block/entity placement flags, source
asset paths, native route semantics, old saved piece identity, and player
interactions are unchanged.

## Exact cache contract

* At most 128 weak entries, keyed by native StructureTemplate **object identity**,
  canonical local offset, exact dimensions, and family. Values are weak.
  A live composite strongly retains its immutable source parts; once all
  such composites expire the part records and rows can be collected.
* The part is decoded with the existing source schema and resident validation.
  A malformed source is never admitted or cached. Existing single-template
  cache remains unchanged. Composite identities also bind all actual current
  native template objects and family; reload or changed child invalidates the
  local composite instead of using stale data.
* Source rows, tags (private copied read-only CompoundTags), resident records,
  and sorted per-column lists are shared. Each aggregate map remains immutable.
  Exact duplicate Y in a column, void/source overlap in either order,
  duplicate void, and duplicate resident anchor all fail closed, matching
  the previous global coordinate-set rejection.
* Neither the key/value nor the source rows refer to a world, chunk, generator,
  context or template manager. Cache locking covers lookup/identity insertion
  only; simultaneous parse outside the lock may temporarily duplicate work,
  after which both users receive the same retained winner.

## Actual serialized source count

Command: `python -B tools/check_recovery_adaptive_part_cache.py`

The final Royal Court has 16 actual original weighted works/city combinations.
Enumerating their exact original NBT and 18 actual new wings gives these
logical object/reference counts **if all 16 aggregate geometries are live**:

| Logical retained metric | Previous per-combination allocation | New shared parts |
| --- | ---: | ---: |
| Source row objects | 4,983,936 | 315,654 |
| Per-column lists (including retained part lists) | 254,112 | 17,853 |
| Source references in those lists | 4,983,936 | 330,774 |
| Source resident records | 288 | 18 |

31 exact parts, 128 maximum weak entries; source row objects avoided
4,668,282 (93.6665719624008%). This is an exact NBT-derived logical upper
scenario for simultaneously live weighted combinations, **not an actual JVM
heap, process RSS, TPS, wall time, or game-memory reduction**. Cached aggregate
maps and unrelated game data still consume memory. Actual paired native
instrumentation with the same real source manager/16 exact weighted cohorts,
and a separate fresh-survival route comparison, remain pending.
