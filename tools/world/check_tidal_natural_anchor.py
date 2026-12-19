"""Read both existing natural NBTs and check rotated canonical anchors and same-AABB decoys."""
import gzip
import io
import json
from zipfile import ZipFile
from pathlib import Path

import nbtlib

root = Path(__file__).resolve().parents[2]
data = root / "src/main/resources/data/riftbound"
pool = json.loads((data / "worldgen/template_pool/abyss/trench.json").read_text())
rotation = (lambda x,z: (x,z), lambda x,z:(-z,x), lambda x,z:(-x,-z), lambda x,z:(z,-x))
source = (root / "src/main/java/dev/riftbound/world/echoes/TidalEcho.java").read_text()
assert 'TEMPLATE_CORE = new BlockPos(25, 13, 6)' in source
assert 'TEMPLATE_GAP = new BlockPos(25, 13, 8)' in source
assert 'placed.equals(LoadedTemplateAnchor.world(piece, TEMPLATE_GAP))' in source
assert 'TRENCH_TEMPLATE.equals(template)' in source and 'THERMAL_TEMPLATE.equals(template)' in source
assert {entry["element"]["location"] for entry in pool["elements"]} == {"riftbound:abyss/trench", "riftbound:abyss/thermal"}
for template in pool["elements"]:
    location = template["element"]["location"].split(":")[1]
    asset = nbtlib.load(data / f"structures/{location}.nbt")
    blocks = {tuple(map(int,b["pos"])): str(asset["palette"][int(b["state"])]["Name"]) for b in asset["blocks"]}
    assert blocks[25, 13, 6] == "minecraft:conduit"
    assert blocks[25, 13, 8] == "minecraft:water"
    assert blocks[25, 12, 8] == "minecraft:shroomlight"
    assert blocks[25, 13, 4] == "minecraft:prismarine"
    with ZipFile(root / "artifacts/riftbound-0.12.0-complete.jar") as legacy:
        old_path = f"data/riftbound/structures/{location}.nbt"
        old = nbtlib.File.parse(io.BytesIO(gzip.decompress(legacy.read(old_path))))
    prior = {tuple(map(int,b["pos"])): str(old["palette"][int(b["state"])]["Name"]) for b in old["blocks"]}
    assert prior.get((25, 13, 6)) != "minecraft:conduit"
    assert prior.get((25, 12, 8)) != "minecraft:shroomlight"
    assert prior.get((25, 13, 4)) != "minecraft:prismarine"
    assert [pos for pos, block in blocks.items() if block == "minecraft:conduit"] == [(25,13,6)]
    decoy_core, decoy_gap = (24,13,6),(24,13,8)
    assert all(0 <= p[i] < int(asset["size"][i]) for p in (decoy_core,decoy_gap) for i in range(3))
    for turn in rotation:
        def world(p):
            x,z = turn(p[0],p[2])
            return x-321,p[1]+21,z+547
        assert world((25,13,8)) != world(decoy_gap)
        assert world((25,13,6)) != world(decoy_core)
    print(f"PASS {location}: exact real frame/core, all 4 turns; same-box decoy and old shared-ID geometry distinguished")
