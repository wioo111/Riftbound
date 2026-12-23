"""Rebuild the optional grounded warehouse wing; default only verifies files."""
if not __debug__:
    raise RuntimeError("Run with standard Python so the exact asset guards remain active")

from argparse import ArgumentParser
from copy import deepcopy
import gzip
from importlib.util import module_from_spec, spec_from_file_location
from hashlib import sha256
import json
import os
import stat
import sys
from tempfile import NamedTemporaryFile
from pathlib import Path
# A verification-only call must not populate source caches even without -B.
sys.dont_write_bytecode = True
TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent / "src/main/resources/data/riftstrata"
ROOT_ASSET = TOOLS / "authoring/warehouse95_original.nbt"
ROOT_ASSET_HASH = "458257e0ea385cbe078bcb4ff28e0d5fcb4bf932adc7b89310cb54fa8e24f347"
ASSET = ROOT / "structures/ancient/facility_warehouse_works.nbt"
POOL = ROOT / "worldgen/template_pool/ancient/works.json"
ENTRY = "riftstrata:ancient/facility_warehouse_works"
STOCK = "244afd0ff64b0bdb4582107331c43c66fee7a90ff50bda5b9e743416ece86fc8"
MIGRATED_EXISTING_POOL = "a1459f7e1d1790a5197cd1056af58ad17b295aa9713f77c3f0f9970fa964d88d"
WITH_OPTION = "a1459f7e1d1790a5197cd1056af58ad17b295aa9713f77c3f0f9970fa964d88d"
OLD_ASSET_HASH = "2944a28a4ea9d96871535e1b4984ae5719b7c537df492f11fa24f1102f19c7e7"
READY_ASSET_HASH = "91b70488d2d535728c1a35b75315b242dd346a7377785e7131fbbbd978844121"
ASSET_HASH = "234953ada89eeec5752ce501144a477be0040e33bc1f6942d6230ebf5960636a"

def digest(contents):
    return sha256(contents).hexdigest()

def guarded(path, missing=False):
    assert path.is_absolute() and path.resolve() == path and not path.is_symlink(), "refusing file or directory alias"
    assert path.parent.is_dir() and (path.is_file() or missing and not path.exists()), "unexpected authoring path"
    return path

def author_module(name, path):
    # Exact canonical paths also work under python -I. Refuse aliases before loading source.
    path = guarded(path)
    spec = spec_from_file_location(name, path)
    assert spec is not None and spec.loader is not None, "missing exact authoring module"
    if name in sys.modules:
        module = sys.modules[name]
        assert Path(module.__file__) == path, "unexpected already loaded authoring module"
        return module
    module = module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module

def build_wing():
    ancient = author_module("generate_ancient", TOOLS / "generate_ancient.py")
    donor = author_module("warehouse95_room", TOOLS / "authoring/warehouse95_room.py")
    raw, room, verify = donor.raw, donor.room, donor.verify
    original = room()
    verify(original)
    witness = guarded(ROOT_ASSET).read_bytes()
    assert digest(witness) == ROOT_ASSET_HASH, "original #95 source receipt"
    assert gzip.decompress(witness) == gzip.decompress(raw(original)), "original #95 room schema changed"
    wing = ancient.Build((9, 7, 11))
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
    wing.sign(2,1,3,["IN / 放这里","Hopper line","空桶，放入材料"])
    wing.sign(4,1,3,["Repair / 修复","Place hopper","对出料桶放漏斗"])
    # FACING names the input side; west reads the output barrel.
    wing.put(6, 1, 5, "comparator", {"facing":"west", "mode":"compare", "powered":"false"})
    wing.put(7, 1, 5, "redstone_lamp", {"lit":"false"})
    wing.sign(6, 1, 3, ["OUT / 取这里","Not a sorter","不分拣，不限材料","Lit / 亮灯可取"])
    return raw(wing)

def with_option():
    old = guarded(POOL).read_bytes()
    if digest(old) == MIGRATED_EXISTING_POOL:
        return old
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

def install(path, content):
    # Replace only a single named reviewed output without following a symlink; no incidental rewrite.
    mode = stat.S_IMODE(path.stat().st_mode) if path.exists() else 0o644
    with NamedTemporaryFile(prefix=".warehouse-authoring-", dir=path.parent, delete=False) as temp:
        staging = Path(temp.name)
        try:
            temp.write(content)
            temp.flush()
            os.fsync(temp.fileno())
            temp.close()
            staging.chmod(mode)
            os.replace(staging, guarded(path, missing=True))
        finally:
            staging.unlink(missing_ok=True)

def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true", help="overwrite only the two reviewed asset paths")
    args = parser.parse_args()
    wing, pool = build_wing(), with_option()
    assert digest(wing) == ASSET_HASH, "warehouse generated bytes drift"
    dst = guarded(ASSET, missing=args.write)
    before = dst.read_bytes() if dst.exists() else None
    if args.write:
        assert before is None or before == wing or digest(before) in (OLD_ASSET_HASH, READY_ASSET_HASH), "unexpected existing warehouse asset"
    else:
        assert before == wing, "warehouse asset must match generated bytes"
    current_pool = guarded(POOL).read_bytes()
    assert digest(current_pool) in (STOCK, WITH_OPTION, MIGRATED_EXISTING_POOL), "works pool changed while verifying"
    if args.write:
        if before != wing:
            install(dst, wing)
        if current_pool != pool:
            install(POOL, pool)
    assert guarded(dst).read_bytes() == wing and guarded(POOL).read_bytes() == pool
    print("Warehouse authoring PASS: exact hosted NBT and works pool")

if __name__ == "__main__":
    main()
