"""Static audit for model quality and non-destructive scavenger boundaries."""
import json
from pathlib import Path
import re
import tempfile
from PIL import Image
import ruin_scavenger as make

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/riftbound"
NAMES = ("geo/ruin_scavenger.geo.json", "animations/ruin_scavenger.animation.json",
         "textures/entity/ruin_scavenger.png")


def check():
    java = (ROOT / "src/main/java/dev/riftbound/world/ancient/RuinScavenger.java").read_text()
    cube_model = json.loads((ASSETS / NAMES[0]).read_bytes())["minecraft:geometry"][0]
    clips = json.loads((ASSETS / NAMES[1]).read_bytes())["animations"]
    assert set(clips) == set(re.findall(r'then(?:Loop|Play)\("(scavenger\.[a-z]+)"\)', java))
    assert len(clips) == 6
    names = set()
    regions = []
    for bone in cube_model["bones"]:
        assert bone["name"] not in names
        assert "parent" not in bone or bone["parent"] in names
        names.add(bone["name"])
        for cube in bone["cubes"]:
            x, y = cube["uv"]
            w, h, d = cube["size"]
            assert min(w, h, d) > 0 and min(x, y) >= 0
            end_x, end_y = x + 2 * (w + d), y + d + h
            assert end_x <= 128 and end_y <= 128
            assert all(not (x < q and p < end_x and y < t and s < end_y) for p, s, q, t in regions)
            regions.append((x, y, end_x, end_y))
    assert (len(names), len(regions)) == (8, 24)
    for anim in clips.values():
        for bone, tracks in anim["bones"].items():
            assert bone in names
            for track in tracks.values():
                assert max(map(float, track)) <= anim["animation_length"]
                if anim["loop"]:
                    assert list(track.values())[0] == list(track.values())[-1]
    with Image.open(ASSETS / NAMES[2]) as img:
        assert img.size == (128, 128)
        assert len(img.getcolors(16384)) > 50
    with tempfile.TemporaryDirectory() as temp:
        make.write(Path(temp))
        for name in NAMES:
            a, b = ASSETS / name, Path(temp) / name
            assert a.read_bytes() == b.read_bytes(), name
    assert "public boolean canPickUpLoot()" in java and "setCanPickUpLoot(false)" in java
    assert "if (!world.hasChunkAt(soil)) return false" in java
    assert "for (int i = 0; i < FOOD_OFFSETS.length; i++)" in java
    assert java.count("getEntitiesOfClass(") == 1 and "getEntitiesOfClass(Player.class" in java
    assert all(bad not in java for bad in ("Container", "BlockEntity", "ItemEntity", "destroyBlock(",
                                           "setBlock(", "doHurtTarget(", "setTarget(", "getChunk("))
    print("PASS ruin scavenger: deterministic original assets; read-only food/hazard and entity scope")


if __name__ == "__main__":
    check()
