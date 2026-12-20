# Far Rift fauna (#63)

Integration calls RiftLife.register(modEventBus) once before mod registry events. Attribute creation, spawn placements, and the client-only renderers subscribe on their own. Merge these labels into the shared language tables:

| Key | zh_cn | en_us |
|---|---|---|
| entity.riftstrata.star_deer | 星辉鹿 | Star Deer |
| entity.riftstrata.crystal_butterfly | 晶翼蝶 | Crystal Butterfly |

Star Deer uses vanilla ground navigation: look at players within 9 blocks, flee if a standing survival player approaches within 7 blocks, and panic when damaged. A crouching or spectator player does not start the flee goal. Its antlers and eyes use an independent glow mask. Four articulated legs provide walk and flee cycles.

Crystal Butterfly samples six candidate nearby air cells every 16 server ticks and favors candidates bordering emitting blocks. It stays within 12 blocks of its first loaded location, uses bounded flight velocity and swept collision checks, and does not force-load chunks. Crystal wings have mirrored upper joints and secondary tip lag.

Recreate the original box UV atlases, separately emissive pixels and editable Blockbench/GeckoLib assets with PYTHONDONTWRITEBYTECODE=1 python tools/generate_far_rift_creatures.py. No imported third-party art and no new drop tables/items.

QA after integration: verify the named biome modifiers decode and summon each creature in Far Rift. Confirm natural spawn without commands in the relevant starlit/sky/court biomes across three pinned seeds, including Peaceful; walk toward a deer, repeat crouched, then test at an island edge. Place an ordinary light near a butterfly in a dark open space and compare several bounded sampling cycles against an unlit control. Save, restart and confirm both identities/positions survive when within the normal despawn range; no exact flight target persistence expected. Capture front, rear, profile and motion. Current assets have generation/schema checks only; no game compile, performance, actual spawn or rendered claim.

| Further language key | zh_cn | en_us |
|---|---|---|
| entity.riftstrata.floating_whale | 浮空鲸 | Floating Whale |
| entity.riftstrata.rock_shell | 岩壳兽 | Rock Shell |

Floating Whale is 2.4 blocks wide, passive and registered separately from any boss. Its long ventral stripe, articulated tail and paddle fins mark a small drifting fauna shape. It cruises around a saved anchor on a 9-block horizontal track, with four corner checks for loaded chunks and blocked-rise behavior near ledges. Check that no chunks become forced, that it survives Peaceful, that a low roof blocks its movement, and that a reload preserves the anchor.

Rock Shell tucks after the first applied blow from a living attacker. While tucked (up to 35 ticks), subsequent attacker hits are scaled by 0.55; recovery lasts 75 ticks and ordinary environmental damage stays unscaled. Tucking stops ground movement, water cancels the brace, and no regeneration or new flag is stored in saves. Validate first blow versus delayed controlled blows, a fall, a swimming case, and loop animation. The art uses a layered carapace and articulated tuckable legs, beak and tail.

Run the repeatable structural check with PYTHONDONTWRITEBYTECODE=1 python tools/check_far_rift_creatures.py PATH_TO_W04_CHECKOUT. It checks atlas dimensions, nonoverlapping box UVs, glow pixels, parent order, animation channels and end values, and existence of optional W04 biome paths.

| Further language key | zh_cn | en_us |
|---|---|---|
| entity.riftstrata.rift_hound | 裂隙猎犬 | Rift Hound |
| entity.riftstrata.void_eel | 虚空鳗 | Void Eel |

Rift Hound uses normal melee navigation. A hit dealt by a visible player within ten blocks can alert up to two idle visible hounds within a six-block horizontal / three-block vertical search volume; each gets a five-second alarm cooldown and alerting does not relay. Breaking sight or exceeding thirteen blocks clears the acquired target. Test one isolated hound, three hounds, and three hounds behind a wall. Bounding, head tracking and the bite recovery are separate clips; the bite animation is a reaction to the actual melee result, not an attack telegraph.

Void Eel is an airborne gap ambusher: naturally placed beside a block face or an immediate edge, it acquires visible survival players within 4.5 blocks, draws back for 15 ticks, commits a fixed vector for up to 10 ticks, then returns home. Blocking the strike path or breaking sight cancels it; one attack per lunge then a 70-tick cooldown. The tensed coil/visible jaws distinguish its warn and strike states. Test sidestep, opaque cover, one hit, and no repeat before cooldown. Both use vanilla peaceful removal. No game claims from structural checks.

| Further language key | zh_cn | en_us |
|---|---|---|
| entity.riftstrata.lost_sentinel | 失落哨兵 | Lost Sentinel |
| entity.riftstrata.court_guard | 王庭守卫 | Court Guard |

Lost Sentinel checks one of four five-block patrol destinations around its saved post every 28 ticks while idle. Only loaded, supported destinations are requested from vanilla navigation, and the sentinel disengages when the target leaves sight or the 14-block patrol radius. Its narrow lens silhouette distinguishes it from the broad hammer guard. Test four reachable patrol stations, one blocked station, a pursued then disengaged player, and save/reload of the post.

Court Guard starts a 22-tick hammer lift within 2.5 blocks. Direction and victim lock at the beginning, so a step behind the guard or behind hard cover avoids the hit. At release, one hit can apply within 2.7 blocks and the locked forward cone, followed by 32 ticks of recovery even when the swing misses. Compare outline while crossing its path, stepping back, blocking with a vanilla shield and ducking behind blocks. Hostile sentinel and guard are removed by vanilla on Peaceful.

The completed branch includes eight scoped creatures. It adds no resources to the item economy; the passive creatures have no new drops and all creatures retain existing vanilla experience behavior. The world/structure half of #63 lives outside this branch. Compile and in-game render/movement/spawn/saves remain separate from the structural test.
