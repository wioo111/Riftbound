"""Read the pinned W06 court asset in another checkout. No block or saved-world writes."""
import argparse
import hashlib
from pathlib import Path

import nbtlib

cli = argparse.ArgumentParser()
cli.add_argument("template", type=Path)
args = cli.parse_args()
actual = hashlib.sha256(args.template.read_bytes()).hexdigest()
expected = "ef1e141a04747040cb023e00ab683aa5bd11eb5aa823511881171f42a598c51f"
if actual != expected:
    raise SystemExit(f"Different W06 fixture: {actual}; re-audit, don't silently proceed")
nbt = nbtlib.load(args.template)
blocks = {
    tuple(map(int, entry["pos"])): str(nbt["palette"][int(entry["state"])]["Name"])
    for entry in nbt["blocks"]
}
walk = (
    [(8, 1, z) for z in range(3)]
    + [(x, 1, 2) for x in range(9, 12)]
    + [(11, 1, z) for z in range(3, 17)]
    + [(x, 1, 16) for x in range(10, 7, -1)]
    + [(8, 1, z) for z in range(17, 19)]
)
assert len(walk) == len(set(walk)) == 25
assert walk[0] == (8, 1, 0) and walk[-1] == (8, 1, 18)
assert all(sum(abs(b - a) for a, b in zip(before, after)) == 1 for before, after in zip(walk, walk[1:]))
assert not any(x == 8 and 6 <= z <= 12 for x, _, z in walk)
assert (11, 1, 2) in walk and (11, 1, 16) in walk
for x, y, z in walk:
    assert blocks[x, y - 1, z] in ("minecraft:polished_blackstone_bricks", "minecraft:smooth_basalt")
    for dy in (0, 1):
        assert blocks.get((x, y + dy, z), "unwritten") in ("unwritten", "minecraft:air")
print(f"PASS pinned asset {actual}; 25 edge-connected floor-supported headspace-unwritten cells")
