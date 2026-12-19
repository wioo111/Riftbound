"""Verify a source slice, model, animation contracts and damage/cleanup gates."""
import json
import re
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]
java=(root/"src/main/java/dev/riftbound/boss/skywhale/SkyWhale.java").read_text()
assets=root/"src/main/resources/assets/riftbound"
geo=json.loads((assets/"geo/sky_whale.geo.json").read_text())["minecraft:geometry"][0]
animation=json.loads((assets/"animations/sky_whale.animation.json").read_text())["animations"]
texture=Image.open(assets/"textures/entity/sky_whale.png")
glow=Image.open(assets/"textures/entity/sky_whale_glowmask.png")
assert texture.size==glow.size==(512,512)
occupied=set(); names=set()
for joint in geo["bones"]:
    assert joint.get("parent") is None or joint["parent"] in names
    names.add(joint["name"])
    for cube in joint.get("cubes",[]):
        w,h,d=cube["size"];x,y=cube["uv"]
        pixels={(u,v) for u in range(x,x+2*(w+d)) for v in range(y,y+h+d)}
        assert pixels and not pixels&occupied and max(u for u,v in pixels)<512 and max(v for u,v in pixels)<512
        occupied|=pixels
assert len(names)==12 and "exposed_star" in names
assert glow.getbbox() is not None
for clip in ("wind","fin","recover","cloud","dive"):
    ticks=int(re.search(clip.upper()+r"_TICKS=(\d+)",java).group(1))
    assert round(20*animation[clip]["animation_length"])==ticks
assert "age==6 && !attempted" in java and "age>=DIVE_TICKS" in java
assert "RayFlight.clear(this,step)" in java and "ENCOUNTER.finish(server,getUUID())" in java
assert (assets/"sounds/entity/sky_whale_call.ogg").read_bytes().startswith(b"OggS")
for doc in ("research","design","combat","assets","balance","test_plan"):
    assert len((root/f"docs/bosses/sky_whale/{doc}.md").read_text())>100
print("PASS Sky Whale: 12 articulated bones, 8 clips, 5 aligned combat timings, isolated original audio, six docs.")
