"""Check the actual versioned original trench NBT. Requires nbtlib 2.x."""
import re
from pathlib import Path

import nbtlib

root = Path(__file__).resolve().parents[2]
source = (root / "src/main/java/dev/riftstrata/encounter/TideHint.java").read_text()
keys = ("WRECK_CHEST", "APPROACH")
markers = {}
for key in keys:
    match = re.search(rf"{key} = new BlockPos\((\d+), (\d+), (\d+)\)", source)
    assert match, key
    markers[key] = tuple(map(int, match.groups()))

for name in ("trench", "thermal"):
    template = nbtlib.load(root / f"src/main/resources/data/riftstrata/structures/abyss/{name}.nbt")
    blocks = {tuple(map(int, block["pos"])): block for block in template["blocks"]}
    chest, approach = (blocks[markers[key]] for key in keys)
    palette = template["palette"]
    assert palette[int(chest["state"])]["Name"] == "minecraft:chest", name
    assert chest["nbt"]["LootTable"] == "riftstrata:chests/abyss/wreck", name
    assert palette[int(approach["state"])]["Name"] == "minecraft:water", name
    print(f"PASS existing {name}: wreck loot marker and actual adjacent wet approach")
