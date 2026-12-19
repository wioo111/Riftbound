"""Check the Abyss Stalker asset, timing and generated bell entrance exclusion contracts."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

from PIL import Image
import abyss

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/riftbound"
DATA = ROOT / "src/main/resources/data/riftbound"
JAVA = ROOT / "src/main/java/dev/riftbound/world/abyss/AbyssStalker.java"

PATHS = ("geo/abyss_stalker.geo.json", "animations/abyss_stalker.animation.json",
         "textures/entity/abyss_stalker.png", "textures/entity/abyss_stalker_glowmask.png")


def read(path):
    return json.loads(path.read_bytes())


def check():
    geo = read(ASSETS / PATHS[0])["minecraft:geometry"][0]
    clips = read(ASSETS / PATHS[1])["animations"]
    dims = Image.open(ASSETS / PATHS[2]).size
    assert dims == Image.open(ASSETS / PATHS[3]).size == (160, 160)
    assert geo["description"]["identifier"] == "geometry.abyss_stalker"
    assert len(geo["bones"]) == 9
    assert sum(len(b["cubes"]) for b in geo["bones"]) >= 22
    used, known = set(), set()
    for bone in geo["bones"]:
        assert "parent" not in bone or bone["parent"] in known
        known.add(bone["name"])
        for cube in bone["cubes"]:
            w, h, d = cube["size"]
            x, y = cube["uv"]
            cells = {(u,v) for u in range(x, x+2*(w+d)) for v in range(y, y+h+d)}
            assert cells and not used & cells
            assert max(u for u, _ in cells) < dims[0] and max(v for _, v in cells) < dims[1]
            used |= cells
    assert set(clips) == {"swim", "circle", "warning", "rush", "recover", "hurt", "death"}
    code = JAVA.read_text()
    for key in ("warning","rush"):
        ticks = int(re.search(rf"{key.upper()}_TICKS = (\d+)", code).group(1))
        assert round(clips[key]["animation_length"] * 20) == ticks
    assert "doHurtTarget(prey);\n                    retreat();" in code
    assert "level().hasChunkAt(min)" in code and "level().hasChunkAt(max)" in code
    assert "prey.isUnderWater(" not in code and "p.isUnderWater()" in code  # single gate
    assert "readyAt = tickCount + REST_TICKS" in code
    assert read(DATA / "forge/biome_modifier/abyss_stalker.json")["spawners"] == {
        "type":"riftbound:abyss_stalker","weight":2,"minCount":1,"maxCount":1}

    def read_offsets(name):
        return tuple(int(x) for x in re.search(name+r" = \{([^}]+)\}", code).group(1).split(","))
    offsets, offsets_y = read_offsets("REFUGE_XZ"), read_offsets("REFUGE_Y")
    mouths = 0
    for idx, (cx, floor, cz) in enumerate(abyss.BELLS):
        template = abyss.Build()
        abyss.bell(template, cx, floor, cz, idx)
        for x in range(cx-1, cx+2):
            for z in (cz-1, cz):
                for y in (floor, floor-1):  # mouth and immediately below it
                    blocked = 48-y < 14 or any(
                        template.blocks.get((x+dx, y+dy, z+dz), (( "minecraft:water", ()), None))[0][0]
                        != "minecraft:water" for dx in offsets for dy in offsets_y for dz in offsets)
                    assert blocked, (idx,x,y,z)
                    mouths += 1

    with TemporaryDirectory() as target:
        subprocess.run([sys.executable, str(ROOT / "tools/world/abyss_stalker.py"), "--output", target],
                       check=True, env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1"))
        assert all((ASSETS / rel).read_bytes() == (Path(target) / rel).read_bytes() for rel in PATHS)
    print(f"PASS abyss_stalker: 9 bones, 7 clips, two timings mapped and {mouths}/48 generated mouth cells excluded statically.")


if __name__ == "__main__":
    check()
