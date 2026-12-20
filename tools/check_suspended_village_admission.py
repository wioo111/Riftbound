"""Offline admission contract for the exact original suspended-village NBT.

Usage: python tools/check_suspended_village_admission.py village.nbt [terrain.json]
Terrain JSON: {"columns":[[relative_x,relative_y,relative_z,"minecraft:block"], ...]}.
Columns are an explicit finite snapshot relative to the candidate template origin.
Missing cells fail closed. A pass is a geometry check, not natural generation.
"""
import argparse
from collections import deque
import gzip
import hashlib
import io
import json
import re
from pathlib import Path
import struct

ORIGINAL = "f4ead639326af0f5cdcda2e709f3b2d17e0d9764768ffffb8fee10b4250ba9c2"
GROUND = {"minecraft:end_stone", "minecraft:smooth_basalt", "minecraft:moss_block"}
AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}


def read_template(path):
    blob = path.read_bytes()
    git_blob = hashlib.sha256(f"blob {len(blob)}\0".encode() + blob).hexdigest()
    if git_blob != ORIGINAL:
        raise ValueError("wrong source template")
    f = io.BytesIO(gzip.decompress(blob))

    def num(code):
        return struct.unpack(">" + code, f.read(struct.calcsize(">" + code)))[0]

    def string():
        return f.read(num("H")).decode("utf-8")

    def value(tag):
        if tag in (1, 2, 3, 4, 5, 6):
            return num({1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}[tag])
        if tag == 8:
            return string()
        if tag == 9:
            element, count = num("B"), num("i")
            if not 0 <= count <= 4000:
                raise ValueError("NBT list bound")
            return [value(element) for _ in range(count)]
        if tag == 10:
            row = {}
            while (kind := num("B")):
                name = string()
                if name in row:
                    raise ValueError("duplicate NBT field")
                row[name] = value(kind)
            return row
        raise ValueError(f"unsupported NBT tag {tag}")

    if num("B") != 10 or string():
        raise ValueError("expected unnamed compound")
    data = value(10)
    if f.read() or data["size"] != [17, 14, 19] or data["entities"]:
        raise ValueError("unexpected template dimensions/entities")
    blocks = {}
    for row in data["blocks"]:
        p = tuple(row["pos"])
        name = data["palette"][row["state"]]["Name"]
        if p in blocks or name == "minecraft:jigsaw":
            raise ValueError("duplicate block or jigsaw connector")
        blocks[p] = (name, row.get("nbt"))
    return blocks


def rotate(point, rotation):
    x, y, z = point
    rx, rz = ((x, z), (-z, x), (-x, -z), (z, -x))[rotation]
    return (rx, y, rz)


def requirements(blocks, rotation):
    foundation = {rotate((x, -1, z), rotation) for x, y, z in blocks if y == 0}
    # The y=0 deck and all exact above-deck placements may replace dry air only.
    air = {rotate(p, rotation) for p in blocks}
    # Include untouched cells in the entire original two-lane walking route.
    for x in (7, 8):
        for z in range(-2, 21):
            for y in (1, 2):
                air.add(rotate((x, y, z), rotation))
        for z in (-2, -1, 19, 20):
            foundation.add(rotate((x, 0, z), rotation))
    return foundation, air


def admission(blocks, rotation, terrain):
    foundation, dry = requirements(blocks, rotation)
    return (all(terrain.get(p) in GROUND for p in foundation)
            and all(terrain.get(p) in AIR for p in dry))


def route(blocks, rotation):
    walking = set()
    for x, y, z in blocks:
        if y == 0 and not any((x, h, z) in blocks for h in (1, 2)):
            walking.add(rotate((x, 1, z), rotation))
    start = rotate((7, 1, 0), rotation)
    if start not in walking:
        raise ValueError("blocked start")
    seen, todo = {start}, deque([start])
    while todo:
        x, y, z = todo.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1)):
            if p in walking and p not in seen:
                seen.add(p)
                todo.append(p)
    if not all(rotate((x,1,z),rotation) in seen for x in (7,8) for z in range(19)):
        raise ValueError("through route blocked")
    barrels = [pos for pos,(block,tag) in blocks.items()
               if block == "minecraft:barrel" and tag
               and tag["LootTable"] == "minecraft:chests/village/village_plains_house"]
    if len(barrels) != 2:
        raise ValueError("original loot barrels missing")
    for x,y,z in barrels:
        if not any(rotate((x+dx,y,z+dz),rotation) in seen
                   for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):
            raise ValueError("unreachable barrel")
    return len(seen)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("template", type=Path)
    cli.add_argument("terrain", type=Path, nargs="?")
    cli.add_argument("--rotation", type=int, choices=range(4), help="0=none, 1=CW90, 2=180, 3=CCW90; origin-relative snapshot")
    args = cli.parse_args()
    if args.rotation is not None and args.terrain is None:
        cli.error("--rotation requires a terrain snapshot")
    blocks = read_template(args.template)
    supplied = None
    if args.terrain:
        try:
            obj = json.loads(args.terrain.read_text(encoding="utf-8"))
            if not isinstance(obj, dict) or set(obj) != {"columns"}:
                raise ValueError("expected exactly the columns field")
            cells = obj["columns"]
            if not isinstance(cells, list) or len(cells) > 50_000:
                raise ValueError("expected a bounded column list")
            supplied = {}
            for row in cells:
                if (not isinstance(row, list) or len(row) != 4
                        or any(type(value) is not int or abs(value) > 128 for value in row[:3])
                        or not isinstance(row[3], str)
                        or re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", row[3]) is None):
                    raise ValueError("each row must be [relative integer x, y, z, block ID]")
                p = tuple(row[:3])
                if p in supplied:
                    raise ValueError("duplicate terrain cell")
                supplied[p] = row[3]
        except (ValueError, OSError) as exc:
            cli.error(f"invalid terrain snapshot: {exc}")
    rows = []
    for rotation in range(4):
        foundation, dry = requirements(blocks, rotation)
        if foundation & dry or len(foundation) != 331:
            raise ValueError("invalid footprint")
        mock = dict.fromkeys(foundation, "minecraft:end_stone") | dict.fromkeys(dry, "minecraft:air")
        if not admission(blocks, rotation, mock):
            raise ValueError("valid control rejected")
        failures = 0
        for targets, wrong in ((foundation, "minecraft:air"), (dry, "minecraft:water")):
            for cell in targets:
                for invalid in (wrong, None):
                    prior = mock[cell]
                    if invalid is None:
                        del mock[cell]
                    else:
                        mock[cell] = invalid
                    if admission(blocks,rotation,mock):
                        raise ValueError(f"admitted missing/unsafe cell {cell}")
                    mock[cell] = prior
                    failures += 1
        rows.append({"rotation":rotation,"walkable_original":route(blocks,rotation),
                     "required_ground":len(foundation),"required_air":len(dry),
                     "synthetic_rejects":failures,
                     "supplied_terrain_pass":None if supplied is None
                     else admission(blocks,rotation,supplied)})
    print(json.dumps(rows))
    if supplied is not None:
        tested = rows if args.rotation is None else [rows[args.rotation]]
        if not any(row["supplied_terrain_pass"] for row in tested):
            raise SystemExit(1)


if __name__ == "__main__":
    main()
