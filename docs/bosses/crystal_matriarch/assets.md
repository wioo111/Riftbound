# Assets: Crystal Matriarch

Editable Bedrock box geometry (Blockbench): crystal_matriarch.geo.json and crystal_matriarch_broken.geo.json. Both share the same rig hierarchy and pixel atlas; damaged geometry removes outer plates and dorsal crystal clusters, exposing the heart. The heart, two hinged carapaces, both segmented claws, six articulated legs, head diadem and rear crest all have separate pivots. UV boxes and facet tones come from the editable Python source. Purple/violet plates, dark plinth, bright heart and carefully limited glow communicate defensive state across viewpoints.

GeckoLib body keys: idle, pulse, reflect, sweep, open, broken, death. The locked sweep swings on its 18-tick damage frame, and beam/pulse ramp their shell opening across their exact 34/24 tick warning. Official client rendering is not yet captured.

Generate with PYTHONDONTWRITEBYTECODE=1 python tools/generate_crystal_matriarch.py. Add --audio to regenerate three original crystal synth cues with FFmpeg/libvorbis. Source oscillators, envelopes and seeded noise are included; mixer/codec versions can change encoded Ogg bytes. The included sounds-integration.json documents this Boss's entries in the common sounds.json; never overwrite that shared file with the fragment.
