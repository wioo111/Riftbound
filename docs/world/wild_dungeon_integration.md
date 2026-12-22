# Wilderness regional integration (#260)

Run on the integrated candidate only, after the entity and item registries are present. This branch preserves all structure IDs, placement and previously generated unopened/opened containers. Only new placements of the owned NBT source reference the additional tables.

1. Generate each upstream world template normally; to present the #259 environmental hints use `python tools/generate_wild_badlands.py --story --write`.
2. Confirm the 24 distinct item IDs are real registered items in the compiled integration and record them as a JSON list in local QA evidence. Run `python tools/wild_dungeon_loot.py --apply --verified-ids path/to/items.json`.
3. Confirm 10 entity IDs in the same compiled integration and run `python tools/wild_dungeon_residents.py --apply --verified-ids path/to/entities.json`. Apply this last so both settlement variants carry the current loot/chapter/cue data. Without `--apply` the scripts compare and report deterministic results in memory. The ID manifests are an explicit safety gate, not evidence by themselves.
4. Check exact candidate and repeat after upstream world regeneration; compare the emitted file hashes. Package only the unified build.

| Route | Natural structure | Original contents retained | Named relic |
| --- | --- | --- | --- |
| Iron cells | expansion_prison | Stronghold corridor | Iron Coffin Nail |
| Mine | expansion_mine | Abandoned mineshaft | Miner's Lamp |
| Dry chamber | expansion_sunken_palace | Shipwreck treasure; old wet barrel unchanged | Drowned Heart |
| Archives | shallow_library | Stronghold library | Blind Eye |
| Broken altar | expansion_corrupt_altar | Ruined portal | Blood Rosary |
| High skeletal site | far_rift/sites/whale_skeleton | Shipwreck supply | Rift Featherbone |
| Court | far_rift/sites/collapsed_palace | Stronghold corridor | Old King Seal |
| Observatory | far_rift/sites/starlit_observatory | Old map pool or fixed compass and spyglass | Star Fragment |
| Grave, hunter blind, tower, chapel | wild_badlands_settlement | Existing nine region-style supply tables unchanged | Ash Pocket Watch, Hunter Finger, Silent Copper Bell, Hollow Mask |

All 7 weapons and 5 consumables have separate thematic drops in the above caches; see the typed route list in the loot source. A relic is 3/5 per unopened eligible barrel and an extra 2/5 per assigned item. Every wrapper retains the entire original pool; no generic currency/mob catch-all and no edits to vanilla chests. Preserve the old deterministic compass/spyglass in the compact observatory. The three exact Far Rift validators allow the new respective loot references alongside the legacy source; their other footprint, internal block and entity filters stay intact.

One persistent resident per selected old underground archive, mine or prison template; no new resident in the palace breathing chamber or near the corruption altar's boss socket. The settlement pool picks one of two variants with three residents each; only the bell keeper appears across both. Residents are born with the first natural placement, never from a tick action, and never respawn or extend the ranges of existing biome spawns.

**Dedicated-server acceptance:** find and actually load a naturally generated site, confirm actual template floor/entrance and independently compare loot before/after entry, opening and save/reload. Cover: bell-distraction return loop; mine no-combat cache/exit; palace oxygen and return. Use at least three natural seeds. Fixture placement and dry-run byte checks do not count as actual survival. No user saves touched.