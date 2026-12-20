"""Read naturally generated life crystal placements from saved 1.20.1 Anvil regions."""
import argparse
from collections import Counter
import gzip
from io import BytesIO
import json
import math
from pathlib import Path
import struct
import zlib

import nbtlib

CRYSTAL = "riftstrata:life_crystal_block"
AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
NEIGHBORS = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)]


def chunks(world):
    for path in sorted((world / "region").glob("r.*.*.mca")):
        with path.open("rb") as file:
            offsets = struct.unpack(">1024I", file.read(4096))
            for value in offsets:
                if not value:
                    continue
                file.seek((value >> 8) * 4096)
                size, kind = struct.unpack(">IB", file.read(5))
                payload = file.read(size - 1)
                unpack = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[kind]
                chunk = nbtlib.File.parse(BytesIO(unpack(payload)))
                if str(chunk["Status"]).removeprefix("minecraft:") == "full":
                    yield chunk


def palette_index(states, index, minimum):
    palette = states["palette"]
    if len(palette) == 1:
        return 0
    bits = max(minimum, (len(palette) - 1).bit_length())
    per_long = 64 // bits
    word = int(states["data"][index // per_long])
    return (word >> ((index % per_long) * bits)) & ((1 << bits) - 1)


def collect(world):
    sections = {}
    positions = []
    generated = 0
    for chunk in chunks(world):
        generated += 1
        cx, cz = int(chunk["xPos"]), int(chunk["zPos"])
        for section in chunk["sections"]:
            if "block_states" not in section:
                continue
            sy = int(section["Y"])
            sections[cx, sy, cz] = section
            states = section["block_states"]
            names = [str(block["Name"]) for block in states["palette"]]
            if CRYSTAL not in names:
                continue
            crystal = names.index(CRYSTAL)
            positions.extend((cx * 16 + i % 16, sy * 16 + i // 256, cz * 16 + i // 16 % 16)
                             for i in range(4096) if palette_index(states, i, 4) == crystal)

    def state(x, y, z):
        section = sections.get((x // 16, y // 16, z // 16))
        if section is None:
            return None
        blocks = section["block_states"]
        return str(blocks["palette"][palette_index(blocks, (y % 16) * 256 + (z % 16) * 16 + x % 16, 4)]["Name"])

    def biome(x, y, z):
        biomes = sections[x // 16, y // 16, z // 16]["biomes"]
        offset = (y % 16 // 4) * 16 + (z % 16 // 4) * 4 + (x % 16 // 4)
        return str(biomes["palette"][palette_index(biomes, offset, 1)])

    approaches = []
    for x, y, z in positions:
        if biome(x, y, z) not in {"minecraft:lush_caves", "minecraft:dripstone_caves"}:
            continue
        for dx, dz in ((0, 2), (0, -2), (2, 0), (-2, 0)):
            px, pz = x + dx, z + dz
            if not all(state(px, head, pz) in AIR for head in (y, y + 1)):
                continue
            if state(px, y - 1, pz) in AIR | {"minecraft:water", "minecraft:lava", None}:
                continue
            if not all(state(x + dx // 2, head, z + dz // 2) in AIR for head in (y, y + 1)):
                continue
            yaw = math.degrees(math.atan2(dx, -dz))
            pitch = math.degrees(math.atan2(1.09, 2))
            approaches.append({"crystal": [x, y, z], "player": [px + .5, y, pz + .5, round(yaw, 2), round(pitch, 2)]})
            break

    faces = [sum(state(x + dx, y + dy, z + dz) in AIR for dx, dy, dz in NEIGHBORS)
             for x, y, z in positions]
    return {"full_chunks": generated, "crystals": len(positions),
            "per_100_chunks": round(100 * len(positions) / max(1, generated), 2),
            "exposed": sum(faces[i] > 0 for i in range(len(faces))),
            "at_least_three_open_faces": sum(faces[i] >= 3 for i in range(len(faces))),
            "y": [min(y for x, y, z in positions), max(y for x, y, z in positions)] if positions else [],
            "biomes": Counter(biome(*position) for position in positions),
            "approaches": approaches, "positions": sorted(positions)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("worlds", nargs="+", type=Path)
    args = parser.parse_args()
    print(json.dumps({world.parent.name: collect(world) for world in args.worlds}, indent=2))
