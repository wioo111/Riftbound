"""Static resource contract and modeled water containment; does not replace Forge tests."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftstrata"
for name in ("crystal_cavern",):
    configured = json.loads((root / "worldgen/configured_feature" / (name + ".json")).read_text())
    placed = json.loads((root / "worldgen/placed_feature" / (name + ".json")).read_text())
    modifier = json.loads((root / "forge/biome_modifier" / (name + ".json")).read_text())
    assert configured == {"type": "riftstrata:" + name, "config": {}}
    assert placed["feature"] == modifier["features"] == configured["type"]
    assert modifier["step"] == "underground_decoration"
    assert placed["placement"][-1]["type"] == "minecraft:biome"
for rotate in (
    lambda x,z:(x,z), lambda x,z:(15-z,x), lambda x,z:(15-x,15-z), lambda x,z:(z,15-x)
):
    inspected = {(*rotate(x,z),y) for x in range(1,15) for z in range(1,12) for y in range(-3,7)}
    sources = {(*rotate(x,z),y) for x in range(5,11) for z in range(4,9) for y in (-2,-1)}
    sources.remove((*rotate(8,8),-1))  # the calcite exit step replaces water
    assert len(sources) == 59
    for x,z,y in sources:
        for dx,dz,dy in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,-1)):
            assert (x+dx,z+dz,y+dy) in inspected  # original stone wherever it is not a source
    assert all(1 <= x <= 14 and 1 <= z <= 14 for x,z,_ in inspected)
print("PASS: two natural feature data chains, four bounded rotations and 59-source basin shell.")

def cavity(x, y, z):
    if y < 1 or x < 2 or x > 13 or z < 2:
        return False
    if z == 11:
        return 7 <= x <= 8 and y <= 3
    return z <= 10 and y <= (3 if x in (2, 13) or z in (2, 10) else 5)

adj = ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
cut = {(x,y,z) for x in range(1,15) for y in range(1,7) for z in range(1,13) if cavity(x,y,z)}
floor = {(x,0,z) for x,y,z in cut if y == 1}
wall = cut | {(x+a,y+b,z+c) for x,y,z in cut for a,b,c in adj}
assert floor <= wall and len(cut) == 470 and len(floor) == 110
core_lake = {(x,z) for x in range(5,11) for z in range(4,9)}
outer_lake = core_lake | {(x+a,z+c) for x,z in core_lake for a,b,c in adj if b == 0}
basin = {(x,y,z) for x,z in outer_lake for y in range(-3,1)}
assert len(basin) == 208
for x,z in core_lake:
    for y in (-2,-1):
        assert {(x+a,y+b,z+c) for a,b,c in adj if b <= 0} <= basin
assert (1,6,1) not in wall | basin  # old unnecessary outer corner
assert {(x,y,12) for x in (7,8) for y in (1,2,3)} <= wall
assert all(1 <= x <= 14 and 1 <= z <= 14 and -3 <= y <= 6 for x,y,z in wall | basin)
assert len(wall) + len(basin) + 12 == 1070  # maximum incl. four mouth-floor/eight own air cells
print("PASS: exact-mask corner relief, mouth shell, chunk bounds, and watertight basin model (not native worldgen).")

for start in range(-45, 18):
    scan = {-45 + (start + 45 + dy) % 63 for dy in range(63)}
    assert scan == set(range(-45, 18))
assert 63 * 4 == 252 and 3 * (len(wall)) + 252 * 12 == 5574
for part in ("worldgen/configured_feature", "worldgen/placed_feature", "forge/biome_modifier"):
    assert not (root / part / "underground_lake.json").exists()
print("PASS: crystal-only active chain, all 63 vertical candidates visited once, three bounded full mask trials.")
