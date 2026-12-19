"""Read the actual natural template; a static fixture check, not a native repair trial."""
from pathlib import Path

import nbtlib

root = Path(__file__).resolve().parents[2]
structures = root / "src/main/resources/data/riftbound/structures/ancient"
fresh = nbtlib.load(structures / "waystation_railway.nbt")
legacy = nbtlib.load(structures / "waystation.nbt")
assert int(fresh["size"][1]) == 35 and int(legacy["size"][1]) < 35
states = {tuple(map(int, b["pos"])): fresh["palette"][int(b["state"])] for b in fresh["blocks"]}
for x in (2, 22):
    button = states[x, 2, 8]
    assert button["Name"] == "minecraft:stone_button" and button["Properties"]["powered"] == "false"
for x in range(2, 23):
    data = states[x, 2, 7]
    if x == 11:
        assert data["Name"] == "minecraft:air"
        continue
    expected = "minecraft:powered_rail" if x in (2, 6, 17, 22) else "minecraft:rail"
    assert data["Name"] == expected
    assert data["Properties"]["shape"] == "east_west" and data["Properties"]["waterlogged"] == "false"
    if expected.endswith("powered_rail"):
        assert data["Properties"]["powered"] == ("true" if x in (6, 17) else "false")
print("PASS natural railway and legacy template distinction; 21 line positions and both button anchors")
