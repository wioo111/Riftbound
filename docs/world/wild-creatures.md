# #255 · Wilderness creature implementation and QA

Ten new, ordinary monsters. No boss bar, new drop material, world scan, or configurations. No change to existing monster goal selectors. Templates/spawner ownership remains with D/G: the creature module defines entity IDs but does not modify global biome weights or place extra template entities itself.

## Creature branches and expected tests

| ID | Behavior to witness | Negative control |
| --- | --- | --- |
| silent_miner | Idle pick swings; stop/turn/investigate the actual projectile landing; return and resume after a lost lead | Sneak six blocks away; shear-independent wool test and an unreachable cul-de-sac |
| bell_keeper | Run to an existing reachable bell, wait short raise, ring once; nearby existing listeners investigate | Remove bell during run; wall off its stand; local density never increases |
| iron_mask_prisoner | Arrow from front glances off; attack from behind; axe opens a 45-tick window | Frontal shot before, during and after window has distinct result |
| ash_feather_hunter | Side step, projected crossbow shot, exposed stationary reload | Break sight during telegraph; count one arrow per reload |
| acid_beetle | Short fixed acid lead followed by a brief death swelling/near splash | Stone between beetle and target blocks feed; no block damage |
| stele_bearer | Carried stone protects one side; exposed side takes normal damage | Same gear/angle from opposite side, close and arrow |
| lampless_watchman | Investigate actual newly placed vanilla torch; only chase with sight | Already-existing torches, remove line of sight, inspect torch unchanged |
| bone_stitcher | Lower silhouette at rest, loud lift, locked pounce | Dodge perpendicular; avoid second hit or path through walls |
| red_clad_ghost | Brief veil, audible reveal, vulnerability before lunge | Guard phase not permanent; salt suppresses the phase |
| corpse_dog | Investigates combat and rotten flesh; leaves every death item in world | Survival death drops copied only in disposable synthetic test |

Paths and conditions targeted by D/G must be verified on real generated seeds: count each entity per distinct bounded structure, revisit, reload, compare Peaceful, and check route/terrain viability. IDs are stable; Java queries in WildCreatureTraits serve #258 without touching Boss hitboxes. Naturally generated deployment from #257/#260 is necessary; summons are only controlled fixtures.

## Assets and reproduction

All geometry, UV, palettes, local kit silhouette, bone curves, sound computation and entity loot originate in this repository's editable `tools/wildlife_assets.py`; no downloaded visual/audio assets. Import resource Bedrock `.geo.json`, corresponding entity PNG and Gecko animation JSON into Blockbench. Four deterministic oscillator/noise tracks per creature encode with local FFmpeg (`--audio`); ordinary source regeneration retains committed Ogg masters. `python tools/check_wildlife_assets.py` checks registration/format parity and regeneration. Cues use a disjoint `tools/wildlife/sounds.json` fragment; both language fragments must be merged by Integration.

Status: isolated implementation and assets; exact Forge-mapped compile and deterministic source checks are static work. Full Forge build/history, natural deployment, actual creature behavior, sound levels/poses, integrated reload, performance and client screenshots require exact cloud candidate validation and are not represented as passing here.
