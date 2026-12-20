"""Verify the exact post-teleport recovery animation registration and asset."""
import argparse
import json
import re
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__)
p.add_argument("--root", default=".", type=Path)
root=p.parse_args().root
assets=root/"src/main/resources/assets/riftstrata"
s=(root/"src/main/java/dev/riftstrata/brain/CthulhuBrain.java").read_text(encoding="utf-8")
a=json.loads((assets/"animations/brain_of_cthulhu.animation.json").read_bytes())
g=json.loads((assets/"geo/brain_of_cthulhu.geo.json").read_bytes())
skeleton={b["name"] for model in g["minecraft:geometry"] for b in model["bones"]}
rec=a["animations"]["brain.recover"]
window=int(re.search(r"case RECOVER -> \{ if \(age>=(\d+)\) state\(EXPOSED\); \}",s).group(1))
assert abs(rec["animation_length"]*20-window)<1e-8 and rec["loop"] is False
assert "case RECOVER -> RawAnimation.begin().thenPlay(\"brain.recover\");" in s
assert "case EXPOSED -> RawAnimation.begin().thenLoop(\"brain.exposed\");" in s
for bone,tracks in rec["bones"].items():
    assert bone in skeleton
    for keyframes in tracks.values():
        assert min(map(float,keyframes))==0
        assert max(map(float,keyframes))==rec["animation_length"]
print(f"recovery command, binding, {window} ticks and {len(rec['bones'])} bones verified; no game started")
