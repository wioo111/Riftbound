# Optional library balcony acoustics (#68)

The stepped reading balcony now has two locally recognizable vanilla acoustic corners. Near its western rail, the spruce-backed note block produces a short low bass note when the neighboring stone pressure plate is stepped on. In the northeast reading nook, packed ice provides a contrasting higher chime. The notes originate at their own block positions. The cues are optional: entering, reading, returning downstairs, and accessing the existing barrel do not require either trigger.

Local positions in the unrotated library template:

| Cue | Note block | Pressure pad | Instrument |
|---|---|---|---|
| Near rail | (10,5,18) | (11,5,18) | spruce-backed bass, note 5 |
| Reading nook | (16,5,16) | (16,5,17) | packed-ice chime, note 12 |

The note boxes are uncovered. The pads rest on their original solid floor, and each directly borders its own box. No redstone clock, sequencer, commands, custom assets, registries, tick listener, forced chunk loads or altered loot. The edit affects only the existing third library variant. All #69 structures, start combinations, and template pools are unchanged by this follow-up commit. The inherited base from the early library preview is intentionally left alone; reconcile the library variant with the accepted #69 gate before stage.

Generator and source validation: PYTHONDONTWRITEBYTECODE=1 python tools/generate_expansion_dungeons.py. Validates both ladders, main-floor bypass, that the acoustic blocks have correct named vanilla states and backing, and that the two balcony ladders and barrel can connect without the optional pads.

Real-client acceptance remains open: start with an actually generated accessible mezzanine, note and stand on each pad, walk off then approach from the other ladder, verify the two different sounds and directions, muted ambience after stepping away, no background loop, low particles, and the same route and loot without activating either pad. Do not label static block checks as hearing either sound.
