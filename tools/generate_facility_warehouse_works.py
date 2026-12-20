"""Rebuild the optional grounded warehouse wing; default only verifies files."""
if not __debug__:
    raise RuntimeError("Run with standard Python so the exact asset guards remain active")

from argparse import ArgumentParser
from copy import deepcopy
import gzip
from hashlib import sha256
import json
from pathlib import Path
from generate_ancient import Build
from generate_facility_warehouse import raw, room, verify

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/riftbound"
ROOT_ASSET = ROOT / "structures/ancient/facility_warehouse_repair.nbt"
ASSET = ROOT / "structures/ancient/facility_warehouse_works.nbt"
POOL = ROOT / "worldgen/template_pool/ancient/works.json"
ENTRY = "riftbound:ancient/facility_warehouse_works"
STOCK = "28e2f08efffd8615150bbbeff251d8e95bbd6c2e687c8c4ab4628a2cea7756d6"
WITH_OPTION = "2b83dfc42baa78869b863e46398c7c210fb04f848c7e5be547fa650c9d143af2"
ASSET_HASH = "35d2aad6021f912c7b08417bfdf2c1d16fe80f076313a915ad2a0e6a202754fc"

def digest(contents):
    return sha256(contents).hexdigest()

def build_wing():
    original = room()
    verify(original)
    assert gzip.decompress(ROOT_ASSET.read_bytes()) == gzip.decompress(raw(original))
    wing = Build((9, 7, 11))
    wing.blocks = dict(original.blocks)
    for x in range(9):
        for z in range(11):
            wing.put(x, 6, z, "deepslate_bricks")
    for z in (0, 10):
        for x in (3, 4, 5):
            for y in (1, 2, 3):
                if z == 10 and x == 4 and y in (1, 2):
                    continue
                wing.put(x, y, z, "deepslate_bricks")
    wing.jigsaw(4, 1, 10, "south_up", name="entry")
    return raw(wing)

def with_option():
    old = POOL.read_bytes()
    assert digest(old) in (STOCK, WITH_OPTION), "unexpected existing works pool"
    pool = json.loads(old)
    if digest(old) == STOCK:
        assert len(pool["elements"]) == 3 and all(e["weight"] == 1 for e in pool["elements"])
        child = deepcopy(pool["elements"][0])
        child["element"]["location"] = ENTRY
        pool["elements"].append(child)
    out = (json.dumps(pool, indent=2) + "\n").encode()
    assert digest(out) == WITH_OPTION
    return out

def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true", help="overwrite only the two reviewed asset paths")
    args = parser.parse_args()
    wing, pool = build_wing(), with_option()
    assert digest(wing) == ASSET_HASH
    if args.write:
        ASSET.write_bytes(wing)
        POOL.write_bytes(pool)
    else:
        assert ASSET.read_bytes() == wing and POOL.read_bytes() == pool

if __name__ == "__main__":
    main()
