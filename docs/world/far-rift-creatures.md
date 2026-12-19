# Far Rift fauna (#63)

Integration calls RiftLife.register(modEventBus) once before mod registry events. Attribute creation, spawn placements, and the client-only renderers subscribe on their own. Merge these labels into the shared language tables:

| Key | zh_cn | en_us |
|---|---|---|
| entity.riftbound.star_deer | 星辉鹿 | Star Deer |
| entity.riftbound.crystal_butterfly | 晶翼蝶 | Crystal Butterfly |

Star Deer uses vanilla ground navigation: look at players within 9 blocks, flee if a standing survival player approaches within 7 blocks, and panic when damaged. A crouching or spectator player does not start the flee goal. Its antlers and eyes use an independent glow mask. Four articulated legs provide walk and flee cycles.

Crystal Butterfly samples six candidate nearby air cells every 16 server ticks and favors candidates bordering emitting blocks. It stays within 12 blocks of its first loaded location, uses bounded flight velocity and swept collision checks, and does not force-load chunks. Crystal wings have mirrored upper joints and secondary tip lag.

Recreate the original box UV atlases, separately emissive pixels and editable Blockbench/GeckoLib assets with PYTHONDONTWRITEBYTECODE=1 python tools/generate_far_rift_creatures.py. No imported third-party art and no new drop tables/items.

QA after integration: verify the named biome modifiers decode and summon each creature in Far Rift. Confirm natural spawn without commands in the relevant starlit/sky/court biomes across three pinned seeds, including Peaceful; walk toward a deer, repeat crouched, then test at an island edge. Place an ordinary light near a butterfly in a dark open space and compare several bounded sampling cycles against an unlit control. Save, restart and confirm both identities/positions survive when within the normal despawn range; no exact flight target persistence expected. Capture front, rear, profile and motion. Current assets have generation/schema checks only; no game compile, performance, actual spawn or rendered claim.

| Further language key | zh_cn | en_us |
|---|---|---|
| entity.riftbound.floating_whale | 浮空鲸 | Floating Whale |
| entity.riftbound.rock_shell | 岩壳兽 | Rock Shell |

Floating Whale is 2.4 blocks wide, passive and registered separately from any boss. Its long ventral stripe, articulated tail and paddle fins mark a small drifting fauna shape. It cruises around a saved anchor on a 9-block horizontal track, with four corner checks for loaded chunks and blocked-rise behavior near ledges. Check that no chunks become forced, that it survives Peaceful, that a low roof blocks its movement, and that a reload preserves the anchor.

Rock Shell tucks after the first applied blow from a living attacker. While tucked (up to 35 ticks), subsequent attacker hits are scaled by 0.55; recovery lasts 75 ticks and ordinary environmental damage stays unscaled. Tucking stops ground movement, water cancels the brace, and no regeneration or new flag is stored in saves. Validate first blow versus delayed controlled blows, a fall, a swimming case, and loop animation. The art uses a layered carapace and articulated tuckable legs, beak and tail.

Run the repeatable structural check with PYTHONDONTWRITEBYTECODE=1 python tools/check_far_rift_creatures.py PATH_TO_W04_CHECKOUT. It checks atlas dimensions, nonoverlapping box UVs, glow pixels, parent order, animation channels and end values, and existence of optional W04 biome paths.
