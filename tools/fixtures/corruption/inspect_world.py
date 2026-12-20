"""Read one isolated QA world after /locate and exploration; never create or change a chunk."""
import argparse
import gzip
import io
import json
import struct
import zlib
from pathlib import Path

import nbtlib

EXPECTED = {
    "riftstrata:corruption_rift": {"riftstrata:corruption_seal", "minecraft:crying_obsidian", "minecraft:ladder"},
    "riftstrata:crimson_nest": {"minecraft:spawner", "minecraft:red_mushroom_block", "minecraft:ladder"},
}


def chunk(region_folder, cx, cz):
    path = region_folder / f"r.{cx // 32}.{cz // 32}.mca"
    if not path.is_file():
        return None
    i = 4 * ((cx % 32) + 32 * (cz % 32))
    with path.open("rb") as region:
        if len(header := (region.seek(i), region.read(4))[1]) != 4:
            raise ValueError(f"Truncated header in {path.name}")
        sector = int.from_bytes(header[:3], "big")
        count = header[3]
        if not sector or not count:
            return None
        region.seek(sector * 4096)
        (n,) = struct.unpack(">I", region.read(4))
        if n <= 1 or n > count * 4096 - 4:
            raise ValueError(f"Bad chunk frame at {cx}, {cz}")
        data = region.read(n)
        if len(data) != n:
            raise ValueError(f"Truncated chunk {cx}, {cz}")
    raw = {1:gzip.decompress, 2:zlib.decompress, 3:bytes}[data[0]](data[1:])
    return nbtlib.File.parse(io.BytesIO(raw))


def main():
    p = argparse.ArgumentParser()
    p.add_argument("world", type=Path)
    p.add_argument("structure", choices=EXPECTED)
    p.add_argument("locate_x", type=int)
    p.add_argument("locate_z", type=int)
    a = p.parse_args()
    # Never infer a missing world or accept someone's normal playthrough by accident.
    world = a.world.resolve(strict=True)
    if not (world / ".riftstrata-qa").is_file():
        raise SystemExit("Only an isolated world explicitly marked with .riftstrata-qa is accepted")
    centerx, centerz = a.locate_x // 16, a.locate_z // 16
    starts, full, palettes = [], [], set()
    for cx in range(centerx - 2, centerx + 3):
        for cz in range(centerz - 2, centerz + 3):
            c = chunk(world / "region", cx, cz)
            if c is None:
                continue
            if str(c.get("Status", "")).split(":")[-1] != "full":
                continue
            full.append([cx, cz])
            matches = c.get("structures", {}).get("starts", {})
            for ident, start in matches.items():
                if str(ident) != a.structure and str(start.get("id", "")) != a.structure:
                    continue
                ps = [[int(n) for n in piece.get("BB", ())] for piece in start.get("Children", ())]
                if not ps or any(len(bbox) != 6 for bbox in ps):
                    raise ValueError("A located start lacks a valid bounded piece")
                starts.append({"chunk": [cx, cz], "boxes": ps})
            for s in c.get("sections", ()):
                palettes.update(str(b["Name"]) for b in s.get("block_states", {}).get("palette", ()))
    missing = EXPECTED[a.structure] - palettes
    print(json.dumps({"requested_structure":a.structure, "locate_xz":[a.locate_x,a.locate_z],
                      "naturally_saved_start_candidates":starts, "full_chunks_read":len(full),
                      "palette_markers_missing":sorted(missing)}, ensure_ascii=False, indent=2))
    if not starts or missing:
        raise SystemExit(1)
    print("PASS saved structure starts, full chunks and loaded palette markers; keep console receipt proving no /place.")


if __name__ == "__main__":
    main()
