# Test plan: Crystal Matriarch

Run PYTHONDONTWRITEBYTECODE=1 python tools/check_crystal_matriarch.py. This runs offline asset validation plus the production Java geometry in isolation: aim math, nearest incident sampling, 24 synthetic rotation/click pairs transcribed from W03, partial decorations, a normal geode, an original-lake-style center with no support, blocked volume, negative-coordinate loaded-chunk corners and world height. The fixture supplies expected cell values. It does not test Forge worldgen, collision or spawn and cannot establish a single naturally generated Matriarch site.

Current integration uses `dev.riftstrata.matriarch.MatriarchContent.register(modEventBus)`. The following historical integration fragment documents the sound keys; validate the common sound map and translated keys after any changes:

| Key | zh_cn | en_us |
|---|---|---|
| entity.riftstrata.crystal_matriarch | 晶簇母体 | Crystal Matriarch |
| riftstrata.matriarch.warning | 晶簇开始共振。退开，给中央留出空间。 | The crystals resonate. Leave room at the center. |
| riftstrata.matriarch.busy | 晶簇暂时没有回应。 | The crystal cluster is quiet for now. |
| riftstrata.matriarch.interrupted | 共振停止了。清出中央空间，再试一次。 | The resonance subsides. Clear room in the center and try again. |
| riftstrata.matriarch.kill | 打碎晶簇母体 | Shatter the Crystal Matriarch |
| riftstrata.matriarch.desc | 在水晶巨窟击败晶簇母体。 | Defeat the Crystal Matriarch in a crystal cavern. |
| riftstrata.matriarch.sound.warning | 晶簇警响 | Crystal warning chimes |
| riftstrata.matriarch.sound.release | 晶光迸发 | Crystalline burst |
| riftstrata.matriarch.sound.shatter | 晶壳破裂 | Crystal shell shatters |

In a clean Forge 47.3.0 server with integrated #61 and registration/sound/text, validate the feature across natural cavern seeds and all four rotations. Right-click a cluster in a normal geode and in the original #61 lake as negative controls; neither should acquire the warning slot. Use a fresh /summon and a legacy boss NBT without MatriarchNest, then strike them before their first AI ticks to catch null anchors. Apply two participants invoking the same slot; count unique active UUIDs. Place a full block in the central arena during the warning: the trial must safely cancel, not consume the shard or change blocks. Validate one attack at a time with input logs and screenshots: no hit during warning, pulse sidestep, no double hit in two zones, 18-tick sweep blocking/side, direct or reflected single hit, new block truncating first or second beam. Thin-pane regression: after beam lock put a glass pane at the traced endpoint, stand just behind it within the 0.66 tolerance, and require zero damage; move the same distance to the incident side and require normal hit if unobstructed. The offline unit test models the incident-side projection; only this Forge case validates a real glass pane. Try both ground level and a two-level edge. Test phase threshold, save during locked ray then reload and see no stale damage, save when exposed and count remaining ticks, retreat, reload an unloaded fight, Peaceful, player-attributed drop exactly once, non-player death with no special loot, chest inventory unchanged, and resume in a new cave. Run a real survival encounter in iron equipment and log elapsed time, HP loss, equipment, seed, coordinates and candidate SHA. Take multi-angle screenshots in each phase and provide a new/old save proof.

Runtime, display, audio, generation, registry, dedicated server warning/damage timings, and play route remain pending actual QA.
