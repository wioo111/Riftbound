# #63: eight Far Rift creatures, Forge evidence matrix

The collector is independent of the mod and uses a stopped or immutable save. It does not launch Forge, use the live save, load chunks or infer spawn reason from NBT. It hashes the supplied JAR, reads actual world seed/difficulty/game tick, checks modifiers and class packaged in the JAR, samples only full saved terrain, reports observed species/UUIDs, joins the current feet to the exact saved biome, captures whale/sentinel anchors, and optionally compares snapshot UUIDs. Signature of the supplied commands is recorded; it is not proof of no unlogged inputs. SAVED_OBSERVATIONS_ONLY is deliberate.

## Existing native data-only baseline

The existing native Forge seed-12001 control located Sky Isles [-192,72,-192], Starlit Woods [64,72,-64], Void Wastes [192,72,160], Court [0,72,0]. Those are biome locate results, not walkable ground guaranteed. A read-only pass in the stopped central world measured 25/25 FULL chunks and 10 suitable-looking Court terrain columns (one example [-18,69,30]). Its JAR lacks all 8 creature modifiers/registry class, and zero were observed. The receipt native_seed12001_data_only_negative.json is an old data-only control, not the #63 candidate and not a natural-observation run (its original setup used diagnostic chunk loading).

## 1. Natural observation: dedicated new worlds only

- Three fixed seeds 12001, 948123, -50119. Normal, doMobSpawning true, one actual Survival player. Enter through the legitimate Far Rift gate where available; record any gateway or route limitation. No summoned subjects, entity data changes, forced chunk load, accelerated spawn, placed structures or creative/spectator observer.
- On each seed record one stable land point per target biome as its two-chunk-radius window (≤100 union chunks). Preserve actual locate and stand positions; move to a second explicitly logged safe extent if the biome locate lands above the void. Observe each biome for eight real-clock minutes and note elapsed game ticks, simulation/view distance, difficulty, number of players, deaths, and vanilla mobs. Keep candidate pockets 25–85 blocks from the participant when practical. A zero observation cannot establish an empty spawn bucket or the species' true rarity.
- Stop after save-all flush; archive the entire receipt and immutable run. An optional before snapshot helps identify newly observed UUIDs. Keep a full command journal including in-game operator commands, not solely server console output. As a positive per species, look for an unprompted visible appearance, or a newly observed saved UUID with independent clean run provenance. Do not call a current biome mismatch a spawn mismatch because entities move. No positive for a species means report not observed with actual exposure; any expansion of preregistered windows needs a separately counted cohort.

| Species | Normal natural biome opportunity | Command-control positive and negative |
|---|---|---|
| Star Deer | Sky Isles, Starlit Woods | Standing player within 7 blocks prompts flee; repeat crouched, then approach at a precipice to measure navigation/fall rather than just goal selection. |
| Crystal Butterfly | Starlit Woods, Shattered Court | Torch within four horizontal/two vertical blocks of flying subject versus unlit identical room, 40 seconds each. Observe visits toward near-light candidates; verify no wall crossing and compare low/normal particle settings. |
| Floating Whale | Sky Isles | Original natural anchor, open path versus low roof; sample position each 100 ticks and record drift. Save/reload same UUID and CruiseAnchor; differentiate ID and collision from Sky Whale boss. |
| Rock Shell | Void Wastes, Shattered Court | Compare first blow with a second paced beyond damage invulnerability but inside the 35-tick brace; compare environmental damage and 75-tick recovery; swimming case cancels brace. |
| Rift Hound | Starlit Woods, Void Wastes | Strike one while three allies are nearby; independently observe two recipients maximum without relay. Opaque LOS break and thirteen-block retreat versus matched visible/no-hit control. |
| Void Eel | Void Wastes, beside qualifying terrain edge or rock face | Visible target at 4.5 blocks: 15-tick warning then up to 10-tick lunge, at most one hit, 70-tick recovery. Separate sidestep and opaque-wall cancel cases. |
| Lost Sentinel | Void Wastes, Shattered Court | Four patrol directions at five blocks, one blocked waypoint, combat approach then leave fourteen-block post leash. Check same UUID, PatrolPost and PatrolPhase after restart. |
| Court Guard | Shattered Court | Facing target receives at most one hit after 22-tick lock. Step behind, move beyond 2.7 blocks, or put cover in path separately; 32-tick recovery on misses. Check actual shield orientation separately. |

## 2. Command and Peaceful cohorts

Use a separate disposable save with natural spawns off. Summon the exact eight IDs on a safe site, e.g. execute in riftstrata:far_rift positioned X Y Z run summon riftstrata:star_deer ~ ~ ~ {Tags:["fr_test_deer"]}. Capture UUID, position and Health before/after using data get entity @e[tag=...,limit=1]. Then save and compare the same UUID with the offline reader. Command-created entities, direct placement of torches and probe pads, and peaceful/reload controls never qualify as natural. Peaceful cohort: copy same initial command save, switch to Peaceful in an isolated ticking area, check four passive species persist and each hostile is removed, then compare UUIDs through reload; record despawn or unloaded confounds. For GUI/3D, capture front, side, rear and moving views, with 20-second same-camera frame-time samples (0, 8 and 20 command-control subjects) separated from the natural route.

Example invocations:

    python tools/fixtures/far_rift_life/test_collect_saved_population.py
    python tools/fixtures/far_rift_life/collect_saved_population.py /stopped/save_after --jar /candidate/complete.jar --mode natural-observation --commands /receipt/operators.txt --before /stopped/save_before --center -192 -192 --center 64 -64 --center 192 160 --center 0 0

The positive reader test is synthetic serialization, not Forge behavior. No claim of an admitted #63 build, natural spawn, behavior, client rendering or performance follows from this fixture or the data-only native baseline.
