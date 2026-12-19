"""Read existing FULL Anvil chunks; never starts Minecraft or loads additional chunks.

Usage: python tools/world/scout_landforms.py WORLD [WORLD ...]
Needs nbtlib. Reports conservative recognizable geometry, not placement instrumentation;
run only on untouched, newly generated saves for natural samples.
"""
import argparse
import gzip
from io import BytesIO
import json
from pathlib import Path
import struct
import zlib

import nbtlib

AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}


def chunks(world):
    for region in sorted((world / "region").glob("r.*.*.mca")):
        with region.open("rb") as f:
            offsets = f.read(4096)
            if len(offsets) != 4096:
                continue
            for n in range(0, len(offsets), 4):
                sector = int.from_bytes(offsets[n:n+3], "big")
                if sector < 2:
                    continue
                f.seek(sector * 4096)
                header = f.read(5)
                if len(header) != 5:
                    continue
                count, encoding = struct.unpack(">IB", header)
                if not 1 < count <= offsets[n+3] * 4096 - 4:
                    continue
                payload = f.read(count - 1)
                if encoding not in (1, 2, 3):
                    continue  # external and unsupported chunks not counted
                contents = {1:gzip.decompress, 2:zlib.decompress, 3:bytes}[encoding](payload)
                doc = nbtlib.File.parse(BytesIO(contents))
                if str(doc.get("Status", "")) in ("minecraft:full", "full"):
                    yield doc


def decode(doc, wanted):
    blocks = {}
    for section in doc.get("sections", []):
        section_y = int(section["Y"]) * 16
        state = section.get("block_states")
        if not state:
            continue
        palette = [str(p["Name"]) for p in state["palette"]]
        selected = {i for i,p in enumerate(palette) if p in wanted or p in AIR}
        if not selected:
            continue
        data = state.get("data", [])
        bits = max(4, (len(palette)-1).bit_length())
        per_word = 64 // bits
        mask = (1 << bits) - 1
        for i in range(4096):
            pi = 0 if len(palette) == 1 else (int(data[i//per_word]) >> ((i%per_word)*bits)) & mask
            if pi in selected:
                blocks[i & 15, section_y + (i >> 8), (i >> 4) & 15] = palette[pi]
    return blocks


# Strong multi-block signatures only for #70's two first slices. Future added classifiers
# should reference their own actual data shape and be cross-checked against vanilla controls.
def sample(doc):
    amethyst, cluster = "minecraft:amethyst_block", "minecraft:amethyst_cluster"
    lamp, water = "minecraft:shroomlight", "minecraft:water"
    b = decode(doc, {amethyst, cluster, lamp, water})
    for turn in range(4):
        def get(x, y, z):
            x,z = ((x,z),(15-z,x),(15-x,15-z),(z,15-x))[turn]
            return b.get((x,y,z))
        for y in range(-45,24):
            if not all(get(x,y+1,z)==amethyst and get(x,y+2,z)==cluster
                       for x in (3,12) for z in (3,6,9)):
                continue
            if not all(get(x,y+h,11) in AIR for x in (7,8) for h in (1,2)):
                continue
            if not all(get(8,y+4,z)==lamp for z in (4,9)):
                continue
            lake_cells = sum(get(x,y-1,z)==water for x in range(5,11) for z in range(4,9))
            if lake_cells in (0,29):
                yield {
                    "x":int(doc["xPos"])*16, "y":y, "z":int(doc["zPos"])*16,
                    "facing":turn, "kind":"underground_lake" if lake_cells else "crystal_cavern",
                }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", nargs="+", type=Path)
    options = parser.parse_args()
    for world in options.world:
        total, found = 0, []
        for chunk in chunks(world):
            total += 1
            found.extend(sample(chunk))
        print(json.dumps({"world":str(world),"full_chunks":total,"candidates":found}))


if __name__ == "__main__":
    main()
