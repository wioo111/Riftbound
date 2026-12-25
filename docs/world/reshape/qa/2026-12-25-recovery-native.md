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

## Native equipment pulse controls

Same pinned official candidate `45605c4a`, isolated fixed-seed `3342026` control world. Ten of eleven actual short trials hit the unarmored controlled vanilla Skeleton. Actual single-hit output, not DPS or a complete armor/distance/enchantment benchmark:

| Weapon | Native measured HP | Resources |
|---|---:|---|
| Vanilla diamond sword (fully charged, 1.6 blocks) | 7 | durability 1 |
| Pale Hunter Bow (6 blocks, 20-tick charge) | 13 | arrow 1, durability 1 |
| Nightwatch Crossbow (6 blocks) | 15 | arrow 1, durability 1 |
| Amethyst Staff (6 blocks) | 6 | mana 5, durability 1 |
| Starlight Staff (6 blocks) | 11 | mana 12, durability 1 |
| Prism Lance (6 blocks, native hitscan) | 14 | mana 14, durability 1 |
| Rimeblade ordinary cone (5 blocks) | 8 | mana 0, durability 2 |
| Pale Hunter silverlight arrow (8 blocks) | 10 | one real arrow |
| Nightwatch silverlight arrow (8 blocks) | 14 | one real arrow |
| Pale Hunter armor-piercing arrow (8 blocks) | 13 | one real arrow |

The 11th observation, supposed empowered Rimeblade at 8 blocks, actually released its ordinary cone because the test sent the crouch state and used the weapon in the same native tick before `isCrouching()` changed. Actual 0 HP, 0 mana, 2 durability retained in original evidence. A new test uses the real shift packet, waits a native tick and checks crouching before invoking the weapon; remains unverified. Bow/crossbow individual native random critical damage varies. No claim of all armor, all attacks, full DPS or natural play.

Actual full registry: 152 mod items, 5 enchantments, 24 potions, 48 audited source equipment entries with 29 effects. Real Prism Lance registry enchantable= true, value 17, durability 420, supports observed unbreaking, mending, vanishing, mana efficiency, mana echo and mana power. Does not support mana leech. Combat-mechanism regression still needs the complete matrix.

Raw joined four-dimension world/pulse archive SHA `b38952a9e4cba2d8ee3560691348bf0b5ffcffb6a797f936ec874bc68fddd191`; receipt SHA `abc0f98a3fb5c57d89035f772dd4f183dafc9d73826a28a4d766b95e6ceacaf2`.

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

## 23:28 UTC: exact same native town first physical regression

Exact official source `3b448bc0647ac274ea2ca02c084262c8fcd1c0d6b6f16735122d0a9c49625b0d` built 927 classes with Forge 47.3.0 and produced complete JAR SHA-256 `1fee6ccc870e749e92a85a42477ba5f7691175ccd2290344446c14d119492ed5`. On the originally declared seed 7105814753089342048, original first eligible root (-558,436), the server assembled all 128 native members and first generated all 197 intended FULL chunks. The source witness table was regenerated from that exact source before running. All 229,045 actual block observations passed, then an independent closed-world Anvil decoder read the entire table and found zero deviations. Compared by common exact position with the previous 45605 physical result, 208/208 observed erroneous shared cells were corrected; zero newly incorrect common observations. Two separately recorded moved shrubs were found at the intended red-sand supports, and both former positions were air. An independent closed save inspection checked 50,176 actual foundation columns: 50,148 directly on dry natural solid and 28 over loose bearing layers with continuous dry solid below; zero cavities, liquid or unknown support. First placement and offline readback passed. Restart/new final geometry, natural first access, all routes and all survival acceptance remain separate.

Raw 61-file log and world archive 20,382,319 bytes, SHA-256 `f44c1eb03a7128fab3bf0a3b49b4d4d4419a8a25889efbe539ff95c5aee66058`. Independent comparative raw rows SHA-256 `861bb1e2a6b7764a611af6f9f8a1c672f245ee6c1145cf488d5d8808c11f0b85`. These are retained in the user's durable Library.

## Exact native footing speed control

Before switching production to the scoped exact sampler, native Forge ran three predetermined seeds and 447 real columns. 35,193 arbitrary native block-state reads (including alternating corners and heights sharing interpolation regions) plus 6,258 original-predicate bearing samples all matched the stock native column reads. Independent reader: 41,451/41,451, no absent or extra rows, zero additional target chunk loads, all six paired timing checksums equal. Aggregate paired elapsed local bearing query improvement 10.871×; this is not end-to-end generation speed or actual memory improvement. Receipt SHA-256 `16dc21f74f42a8d29d3eb18d23ab290fff4f084a1ae2ec8765f5b3d6657e8a37`. Production integration is scoped to each relation, preserves the original path on unsupported generators or cache failures, and does not change placement/biome selection. The next frozen integration is required to pass same-root native generation and cold physical checks again.

## 23:38 UTC: timed same-root production integration

The exact official production candidate `dc1fc78d32bba87d36fcfaa9d1c6895abc05c5ebb7a9a32fe60aef92c9ae16eb` built 929 classes, 3,415 entries and 194 native structure assets (2,498 palette names without an invalid-format result). Complete JAR 11,718,610 bytes, SHA-256 `cac704f0c2c01b0beb47a12b38c0152a7eda99888ec416469c8e17cc29f14a86`; official build receipt `220dfb565390e8ceaee706a5abd11148024c064af7d2f3a7c837c81744af4442`. The 3b original full cold restart passed all 229,045 independently observed positions, with another independent Anvil scan after the second clean shutdown; native restart receipt `cee944922d97b9647ae01e812075e97526e108cfee466fbac00b2ca7905cdbef`.

| Exact same fixed candidate order, root and native structure digest | 3b without scoped sampler | dc1 integrated scoped sampler | time ratio |
|---|---:|---:|---:|
| Detached actual Forge root evaluation | 33.251851184 s | 12.620206596 s | 2.635× |
| Independent physical process root evaluation, real full placement follows | 37.649054733 s | 19.279546340 s | 1.953× |

The root is unchanged, 128 valid pieces, 197 intended chunks, and all 591 far target save slots were still empty in the detached run. No favorable-seed substitution. This is actual integrated native root evaluation time in two controlled observations, not broad game FPS, entire town-generation time, memory reduction or isolated causal proof for one optimization. Complete dc1 physical persistence remains pending. New memory telemetry records actual PID RSS/HWM at READY, 1/32/64/96/128/160/197 FULL and 20 stable actual ticks; older 3b only has 5-second telemetry, so no aligned RSS inference is justified from it. A cache-only matched benchmark needs its own same-source paired build.


Historical Boss evidence recheck: the repository-mandated `python -B tools/verify_bosses.py history --archive-root <clean checkout>` ran from a verified clean detached checkout of exact archival revision `9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088`; exit 0 and 27 PASS records. Log SHA-256 `8680b5e2311a06f3a4954fb81489678d51c19688f0c7c5e88bf086a688296a87`. The archived inputs and clean checkout were not altered. This validates the historical evidence only, not current Boss play or current final JAR.

