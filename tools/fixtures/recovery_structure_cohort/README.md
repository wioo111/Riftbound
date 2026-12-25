# Fixed first-native-host cohort (test-only)

The selector shares the six predeclared seed/region centers in
`../recovery_native_qa/unbiased_cohort_v1.json`, applies each target's actual
native random-spread spacing and native placement/exclusion, and examines
289 placement regions in deterministic Chebyshev rings per dimension/family.
It never ranks candidates by terrain or picks an admitted root.

Host eligibility is intentionally probed by the **actual** typed provider's
`GenerationContext.validBiome` predicate, recording the real native biome
holder's membership in the target's registered biome set and returning false.
This is an eligibility diagnostic only, not a native start. A provider that
does not reach an unambiguous host check, or does not return absent after
that check, produces HOST_UNKNOWN and stops. Record every visited candidate
and the first root with genuine target host eligibility; the accepted native
structure is generated only after the candidate is fixed.

At that root call actual native member generation in the exact registered
weighted order, including the declining/lost/cursed village set. If a
different member is valid before the lost village, report OTHER_MEMBER, not
a successful lost village. If all actual members are invalid, report
NATIVE_INVALID and retain that root. NO_HOST is distinct from an invalid
start; HOST_UNKNOWN is distinct from both.

## Required native execution and evidence (pending integration/lease)

- Run the unmodified production + exact mapped artifact with this helper
  in an isolated observer. Record source/production/mapped/observer SHA,
  fixed cohort manifest SHA, seed/dimension, registry set/target/spacing,
  all examined roots, exact target-host holder, member order and validity.
- Before natural generation externally prove the selected region's complete
  target footprint Anvil slots absent. A detached `getChunkNow==null`
  is only unloaded, not a virgin-save proof.
- For a valid native target, freeze ordered real piece NBT digest,
  exact authored/route/source-cell/BE/loot/resident/footing coverage.
  Do not substitute bounding boxes for block/route checks. Record actual
  native references and all footprint chunks without forcing tickets.
- For NATIVE_INVALID or OTHER_MEMBER, generate the exact frozen root
  using ordinary player tickets anyway. Inspect the real native root
  structure starts for all members of the set; report absence or the
  actual winner. Do not move on to a replacement root. An observed
  contradiction with detached generation is a separate failure.
- Close normally, retain exact original world, and replay a read-only cold
  clone; no retroactive repair, no rewriting the original negative.
- Controlled spectator ticket sweeps and source/footing readbacks do
  not certify ordinary survival movement. Separately verify genuine
  first-arrival, traversable routes/return/loot and encounters with the
  actual survival observer; no hidden teleport or creative supply.

This source has not been compiled or run. It does not claim current
native generation, physical safety, survival, performance, or coverage.
