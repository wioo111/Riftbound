"""Check authored Copper Sentinel asset bindings and deterministic regeneration."""
import json
import re
import tempfile
from pathlib import Path
from PIL import Image

import copper_sentinel as make

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/riftbound"
ID = "copper_sentinel"
NAMES = [f"geo/{ID}.geo.json", f"animations/{ID}.animation.json",
         f"textures/entity/{ID}.png", f"textures/entity/{ID}_glowmask.png"]


def check():
    geom = json.loads((ASSETS / NAMES[0]).read_bytes())["minecraft:geometry"][0]
    anim = json.loads((ASSETS / NAMES[1]).read_bytes())["animations"]
    java = (ROOT / "src/main/java/dev/riftbound/world/ancient/CopperSentinel.java").read_text()
    ids = set(re.findall(r'(?:thenLoop|thenPlay)\("(sentinel\.[a-z]+)"\)', java))
    assert ids == set(anim)
    assert len(ids) == 7
    assert all(geom["description"][key] == 256 for key in ("texture_width", "texture_height"))
    names = set()
    boxes = []
    for bone in geom["bones"]:
        assert bone["name"] not in names
        assert "parent" not in bone or bone["parent"] in names
        names.add(bone["name"])
        for cube in bone["cubes"]:
            x, y = cube["uv"]
            w, h, d = cube["size"]
            assert min(w, h, d) > 0 and min(x, y) >= 0
            assert x + 2 * (w + d) <= 256 and y + h + d <= 256
            boxes.append((x, y, x + 2 * (w + d), y + h + d))
    for i, (ax, ay, bx, by) in enumerate(boxes):
        assert not any(ax < dx and cx < bx and ay < dy and cy < by
                       for cx, cy, dx, dy in boxes[:i])
    assert len(boxes) == 39 and len(names) == 9
    for animation in anim.values():
        assert all(bone in names for bone in animation["bones"])
        for data in animation["bones"].values():
            for track in data.values():
                assert all(float(t) <= animation["animation_length"] for t in track)
                if animation["loop"]:
                    assert list(track.values())[0] == list(track.values())[-1]
    piston = anim["sentinel.swing"]["bones"]["piston"]["position"]
    hit_tick = int(re.search(r"HIT_TICK = (\d+)", java).group(1))
    assert piston[str(hit_tick / 20)] == [0, 0, -3]
    assert java.count("doHurtTarget(quarry)") == 1
    assert "home.closerToCenterThan(quarry.position(), 8.0) && hasLineOfSight(quarry)" in java
    assert "setPersistenceRequired" not in java
    assert len(re.findall(r"world\.sendParticles\(", java)) == 1
    with Image.open(ASSETS / NAMES[2]) as texture, Image.open(ASSETS / NAMES[3]) as glow:
        assert texture.size == glow.size == (256, 256)
        glow_pixels = list(glow.getdata())
        skin_pixels = list(texture.getdata())
        emitted = [i for i, pixel in enumerate(glow_pixels) if pixel[3]]
        assert emitted and all(skin_pixels[i] == glow_pixels[i]
                               for i in emitted)
    with tempfile.TemporaryDirectory() as temporary:
        output = Path(temporary)
        make.write(output)
        for name in NAMES:
            assert (ASSETS / name).read_bytes() == (output / name).read_bytes(), name
    print("PASS copper sentinel: deterministic geometry, UV, glow, seven bound animations, timed strike")


if __name__ == "__main__":
    check()
