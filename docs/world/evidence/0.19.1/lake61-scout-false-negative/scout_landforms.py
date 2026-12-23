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

AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}


def chunks(world):
    import nbtlib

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


def decode(doc, wanted, water_sources=None):
    blocks = {}
    for section in doc.get("sections", []):
        section_y = int(section["Y"]) * 16
        state = section.get("block_states")
        if not state:
            continue
        palette = [str(p["Name"]) for p in state["palette"]]
        selected = {i for i,p in enumerate(palette) if p in wanted or p in AIR}
        source_indices = {
            i for i, entry in enumerate(state["palette"])
            if palette[i] == WATER and str(entry.get("Properties", {}).get("level", "")) == "0"
        } if water_sources is not None else set()
        if not selected:
            continue
        data = state.get("data", [])
        bits = max(4, (len(palette)-1).bit_length())
        per_word = 64 // bits
        mask = (1 << bits) - 1
        for i in range(4096):
            pi = 0 if len(palette) == 1 else (int(data[i//per_word]) >> ((i%per_word)*bits)) & mask
            if pi in selected:
                pos = i & 15, section_y + (i >> 8), (i >> 4) & 15
                blocks[pos] = palette[pi]
                if pi in source_indices:
                    water_sources.add(pos)
    return blocks


# Strong multi-block signatures for historical and current generated samples.
AMETHYST = "minecraft:amethyst_block"
CLUSTER = "minecraft:amethyst_cluster"
LAMP = "minecraft:shroomlight"
WATER = "minecraft:water"
CALCITE = "minecraft:calcite"
TUFF = "minecraft:tuff"


def classify(get, y, source=None):
    if not all(get(x,y+h,11) in AIR for x in (7,8) for h in (1,2)):
        return None

    # Current UndergroundLakeMask has a distinct 5x3 pool on the sill plane.
    # Require explicit saved source levels; plain WATER and flowing water do not qualify.
    if (-40 <= y <= 12 and source is not None
            and all(get(x,y,11) == CALCITE for x in (7,8))
            and all(get(x,y+3,4) == LAMP for x in (4,11))
            and all(get(x,y+h,z) in AIR
                    for x in (7,8) for z in (12,13) for h in (1,2))
            and all(source(x,y,z) for x in range(6,11) for z in range(5,8))):
        return ("underground_lake", "sealed_pool")

    def crystal(x, z, height):
        return all(get(x,y+h,z)==AMETHYST for h in range(1,height+1)) and get(x,y+height+1,z)==CLUSTER

    if all(crystal(x,z,1) for x in (3,12) for z in (3,6,9)) and all(get(8,y+4,z)==LAMP for z in (4,9)):
        lake_cells = sum(get(x,y-1,z)==WATER for x in range(5,11) for z in range(4,9))
        if lake_cells in (0,29):
            return ("underground_lake" if lake_cells else "crystal_cavern", "legacy")

    for gallery in (True, False):
        def height(x,z):
            return 2 if not gallery and ((z == 6) == (x == 3)) else 1

        def anchored_lamp(z):
            x = 2 if gallery or z == 4 else 13
            return (get(x,y,z),get(x,y+1,z),get(x,y+2,z),get(x,y+3,z)) == (CALCITE,CALCITE,LAMP,TUFF)

        if (all(anchored_lamp(z) for z in (4,9))
                and all(crystal(x,z,height(x,z)) for x in (3,12) for z in (3,6,9))):
            return ("crystal_cavern", "vault" if gallery else "fan")
    return None


def sample(doc):
    sources = set()
    b = decode(doc, {AMETHYST, CLUSTER, LAMP, WATER, CALCITE, TUFF}, sources)
    for turn in range(4):
        def rotate(x, y, z):
            x,z = ((x,z),(15-z,x),(15-x,15-z),(z,15-x))[turn]
            return (x,y,z)

        def get(x, y, z):
            return b.get(rotate(x,y,z))

        def source(x, y, z):
            return rotate(x,y,z) in sources
        for y in range(-45,24):
            signature = classify(get,y,source)
            if signature is not None:
                kind, variant = signature
                yield {
                    "x":int(doc["xPos"])*16, "y":y, "z":int(doc["zPos"])*16,
                    "facing":turn, "kind":kind, "variant":variant,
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
