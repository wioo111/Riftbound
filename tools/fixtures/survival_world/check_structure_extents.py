"""Reject changing dimensions of a shipped Minecraft structure-template ID.

Saved Jigsaw starts can reconstruct bounds from a current template under the
old ID. That can change existing structure metadata at load without editing a
single world block. This audit covers template sizes, not installed-world
collision, older start metadata, or behavior of same-size block edits.
"""
from argparse import ArgumentParser
from gzip import decompress
from hashlib import sha256
from io import BytesIO
from pathlib import Path
from zipfile import BadZipFile, ZipFile
import json

import nbtlib


PREFIX = "data/riftstrata/structures/"


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def read_templates(path):
    result = {}
    with ZipFile(path) as jar:
        require("dev/riftstrata/Riftstrata.class" in jar.namelist(), "Expected a Riftstrata mod JAR")
        for entry in jar.namelist():
            if not entry.startswith(PREFIX) or not entry.endswith(".nbt"):
                continue
            name = "riftstrata:" + entry[len(PREFIX):-4]
            require(name not in result, f"Duplicate template ID {name}")
            raw = jar.read(entry)
            flat = decompress(raw) if raw[:2] == bytes((31, 139)) else raw
            size = tuple(int(n) for n in nbtlib.File.parse(BytesIO(flat))["size"])
            require(len(size) == 3 and min(size) > 0, f"Invalid dimensions {name}: {size}")
            result[name] = {"size": size, "bytes_sha256": sha256(raw).hexdigest()}
    require(bool(result), "No Riftstrata structures in archive")
    return result


def main():
    p = ArgumentParser(description=__doc__)
    p.add_argument("published", type=Path)
    p.add_argument("candidate", type=Path)
    args = p.parse_args()
    try:
        base, cand = read_templates(args.published), read_templates(args.candidate)
    except (ValueError, KeyError, OSError, BadZipFile) as ex:
        p.exit(2, f"Template archive audit failed: {ex}\n")
    shared = set(base) & set(cand)
    removed = sorted(set(base) - set(cand))
    changed_extents = {
        name: {"published": base[name]["size"], "candidate": cand[name]["size"]}
        for name in sorted(shared) if base[name]["size"] != cand[name]["size"]
    }
    edited_same_size = sorted(k for k in shared if base[k] != cand[k] and k not in changed_extents)
    print(json.dumps({
        "mode": "static shipped template dimensions, does not prove actual save retention",
        "published_sha256": sha256(args.published.read_bytes()).hexdigest(),
        "candidate_sha256": sha256(args.candidate.read_bytes()).hexdigest(),
        "shared_template_ids": len(shared), "removed_ids": removed,
        "new_ids": sorted(set(cand) - set(base)), "changed_extents": changed_extents,
        "same_size_byte_changes_still_need_review": edited_same_size,
        "passed": not (removed or changed_extents),
    }, indent=2))
    return int(bool(removed or changed_extents))


if __name__ == "__main__":
    raise SystemExit(main())
