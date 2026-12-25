# 重塑诸界：同根原生验证记录（进行中）

Runtime: Minecraft Java 1.20.1, Forge 47.3.0, Java 17, GeckoLib Forge 4.8.6. The source work in this record is an integration candidate, not a final release. All source reviews, command-assisted tests, real client views, and ordinary player survival acceptance remain separate.

## Exact natural Badlands root

Predeclared seed `7105814753089342048`; the first eligible root under the fixed candidate order was chunk `(-558, 436)`. Original placement, selected rotation, 128 saved pieces and structure digest `f72522628e0e62eb2441ca32910dd049064d9b6805c20c4305c59ce01a5cbf25` are identical across the matched physical rounds. No favorable replacement seed/root was used. Both rounds generated and then independently cold-read all 197 FULL footprint chunks and all 229,046 exact physical coordinate witnesses.

| Exact candidate | Independent physical/cold read | Unmatched coordinates | Scope |
|---|---:|---:|---|
| a9a3ff05 | 228,591 / 229,046 | 455 | Failed, original baseline |
| 45605c4a | 228,836 / 229,046 | 210 | Failed, 245 exact corrections, no new mismatches |

The current residual comprises 208 expected stone/footing rows altered by vanilla stone variants, ore or dirt, and 2 missing dead bushes. The first candidate had `local actual write budget 128` and a geometry check restricted to a two-block chunk border. The second uses the existing bounded 512-cell maximum per tick, atomic per-local-chunk correction, full authored local mask verification, and exact fresh-generation cross-region protection. The 169-cell transaction that originally exceeded 128 was corrected. A later native magma support HOLD and direct OreFeature section setter were identified; the follow-up contains scoped changes for the exact fresh source mask, non-FULL ProtoChunk and remembered native footing. These changes require the next same-root cold read.

Native generation wall times, not complete gameplay time:

- a9 detached original: 28.630813289 s; unprofiled physical stage: 36.893116349 s.
- 45605 detached root with real JFR: 24.150331298 s; unprofiled physical stage: 36.748718395 s. This does not establish a material unprofiled speedup.
- 45605 exact root JFR: 1,234/1,346 Server-thread CPU samples in native getBaseColumn, 918/1,234 in NoiseChunk construction and its two slices, 216 in getInterpolatedState, 88 selectCellYZ, 11 updateForY/X/Z, 1 supplier. An exact detached native one-cell sampler candidate is held behind independent 447-column, three-seed parity and timing tests; the production path remains original until evidence.

Physical witness process HWM a9 1,722,728 KiB; 45605 1,720,024 KiB. These are single comparable observations, not a claim of general RAM savings.

Raw archive SHA256:
- a9 closed world/actual logs/cold evidence: `6afc295b45c6f3b9b16ad700ab839238295241a47d998b02c1f32e9d0bdd750a`.
- 45605 closed world/actual logs/cold evidence: `24129d2c2be843a79c3160b99807e3427a4355f006a790b4a48993b1f88460f6`.
- 45605 original JFR/detached world: `fa220aab5ccdd6ebd8e2083186f468141fc27ba8ce1ad90bdc8e5040e6733336`.

## Package gates

`0979550c` compiled but failed native startup: two invalid namespace names and a missing production inner class removed by an old broad development-probe glob. The corrected `45605c4a` official ForgeGradle package has 914 compiled, mapped, reobfuscated, and final classes with exact class roster equality; 176 native structure NBT files / 2,287 valid palette names. Its single test JAR SHA256 is `b257f85166c67e3ee0605b0834547ba8dec2babe115b207ddc55ad6edf16f50b`, size 11,493,967 bytes. Five separate native observer source suites compiled, not a gameplay certification.

Whole-resource generation at `e8ca36d2` completed normally; 110 pinned raw NBT assets were checked in a separate final strict run. The generator transaction retained 89 byte-exact semantically equivalent old files. Only two glow-mask PNGs changed encoding, for a combined six bytes less, with original RGBA pixels, dimensions and non-IDAT chunks all identical. New subsequent source changes still require a final whole-resource pass.

## Real controlled combat

`45605c4a`, isolated native flat control world, seed `3332026`, survival ServerPlayer, normal difficulty, complete unenchanted iron armor (15 armor), full 20 HP, shield not raised and natural recovery disabled, native Wraith starts at 3.5 blocks. Four real enemy attacks completed at age ticks 41 / 93 / 145 / 197. Each hit input raw 7.0 HP → after iron armor 3.7799997 → observed health decrease 3.7799988 HP. Final 4.880002 HP; total 15.119998 HP actual lost. Four native audio warnings each 22 ticks before hit; no shield blocks or possible rejected i-frame attacks. The predefined stand-test exits at HP ≤ 5. It intentionally does not test player strikes, creature death, drops, natural spawning or pickup. This is a controlled behavioral regression, not natural survival. Native registry reads 63 entities, exactly the 35 ordinary and 28 existing Boss companions/projectiles/other registered identities in source audit.

Receipts: complete archive SHA `742ebf397eb59bc9cf1aeee7bca939e66088d2812f8be18966bc9f933faeb705`, actual receipt `6ace7c99cda895c5e2c7fbac0cd4628aae1cda14c98569ff63b70a584fdbab30`, native log `9f7635a3fdfddee2f4e6a4e4cb48b5f314c06c5e55057467c89b5f7fa8442aee`.

## Current release blockers (#328–337)

- #329 actual natural density, per monster and per surface/underground time window: pending; registry weights are not actual densities.
- #330 true natural trade, map failure/re-survey, actual room signals, return route: newly implemented; actual full test pending.
- #331 seven civilization reviews and actual player views: independent source reviews and targeted fixes underway; a real a9 client diagnostic joined the world and inspected the road, explicitly not a passing showcase.
- #332 8 authored spaces and natural terrain adaptation: source geometry and many independent source-route tests exist; physical regression still fails and actual new large-region first entries, returns and timings are pending.
- #333 Wraith controlled iron defense passes the target; all other attacks, difficulty/equipment, room encounters, real kills and pickup require measurements.
- #334 actual item/effect registration and full 48-item source audit exist; equipment controls in progress. Loot source paths are not proof of pickup or usefulness.
- #335 existing direct facility/actual gate/sea air/return behaviors require native player interaction and natural return validation.
- #336 daily contact cues and loot routes are real source implementations; native action, fishing, exploration and player comprehension are pending.
- #337 20 real survival checks, 30 independent Badlands art signoffs, matched memory/performance and full final release regression all remain gates.
- #328 final single complete JAR, main merge, issue closures and cleanup are contingent on evidence from the actual final source, not the candidate counts alone.

