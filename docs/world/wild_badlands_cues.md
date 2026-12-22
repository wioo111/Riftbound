# Badlands sightline checks (#259)

This branch owns the settlement cue layer only. In the combined candidate, the #257 generator calls `wild_badlands_story.decorate` and `verify` before serialization. The original vanilla bell provides the bell sound; no counterfeit ambient mining loop runs in an empty mine. The miner's real action sound belongs to its creature implementation. All 11 marking sets have non-audio affordances; no new GUI, item, quest or language key is necessary for them.

Use a fresh game: choose a natural settlement, start at ground level facing the tower, then record a daylight, night, mute and low-particle route. Verify that clues lead to the real bell, rear lane and stepped mine without commands, and that the clue blocks do not obstruct the inn's back door, hunter sight lines, the mine stairs or the two ladder exits. Ore/loot/sound below ground must match the actual build. The script verifies only authored block positions and does not certify native visibility or player behavior.
## Existing dungeons

After the upstream generation and before #260 loot/resident overlays, run `python tools/wild_old_dungeon_cues.py --apply` from the combined checkout. Both variants of the existing mine, prison, library, palace and altar receive exact solid-floor changes. Two sea lanterns mark a confirmed dry palace ledge without replacing any water or air. No sound, item or objective is invented.
