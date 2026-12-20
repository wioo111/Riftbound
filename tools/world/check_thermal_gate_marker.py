"""Compare pinned original and updated templates without opening a world."""
import argparse
import gzip
import hashlib
import math
from pathlib import Path
import subprocess

from check_abyss import nbt_lite

ROOT = Path(__file__).resolve().parents[2]
STRUCTURES = Path("src/main/resources/data/riftbound/structures/abyss")
BASE = "614e66d5066bf1f945b1b7cbee435bb7983151639b832998e901468d10273b7b"
ORIGINAL_SHA = {
    "thermal.nbt": "00f554e281efe2cd82a990dea7c4d644ca077bd426d957ab8aff7d3c1b229e7e",
    "trench.nbt": "c58fe2149b250e4ed0f2c1ebc3828e2cf8b2e3e543046706cde61c1d57e63472",
}
CHANGES = {
    (25, 6, 21): ("blackstone", "sea_lantern"),
    (27, 6, 21): ("smooth_basalt", "sea_lantern"),
    (25, 7, 21): ("cobbled_deepslate", "shroomlight"),
}


def original(file, reference_dir):
    if reference_dir is None:
        raw = subprocess.check_output(
            ["git", "-C", str(ROOT), "show", f"{BASE}:{STRUCTURES / file}"],
            stderr=subprocess.PIPE,
        )
    else:
        raw = (reference_dir / file).read_bytes()
    if hashlib.sha256(raw).hexdigest() != ORIGINAL_SHA[file]:
        raise ValueError(f"Wrong original template: {file}")
    return raw


def read(raw):
    root = nbt_lite(gzip.decompress(raw))
    palette = root.pop("palette")
    blocks = root.pop("blocks")
    mapped = {tuple(b["pos"]): (palette[b["state"]], b.get("nbt")) for b in blocks}
    assert len(mapped) == len(blocks) == 8263
    return root, mapped


def voxels_between(source, end):
    # Test every non-zero segment between consecutive voxel-face crossings.
    cuts = {0.0, 1.0}
    for a, b in zip(source, end):
        if a == b:
            continue
        for plane in range(math.ceil(min(a, b)), math.floor(max(a, b)) + 1):
            t = (plane - a) / (b - a)
            if 0 < t < 1:
                cuts.add(t)
    cuts = sorted(cuts)
    return {
        tuple(math.floor(a + (b - a) * (lo + hi) / 2) for a, b in zip(source, end))
        for lo, hi in zip(cuts, cuts[1:])
    }


def clear_views(states):
    count = 0
    turns = (
        lambda x, y, z: (x, y, z),
        lambda x, y, z: (-z, y, x),
        lambda x, y, z: (-x, y, -z),
        lambda x, y, z: (z, y, -x),
    )
    for turn in turns:
        # Shift continuous coordinates to the same cell centers as block rotation.
        def point(p):
            return tuple(v + 0.5 for v in turn(*(v - 0.5 for v in p)))

        rotated = {turn(*k): v[0]["Name"] for k, v in states.items()}
        for x, y, z in CHANGES:
            face = (x + (0.999999 if x < 26 else 0.000001), y + 0.5, z + 0.5)
            reverse_face = (x + 0.5, y + 0.5, z + 0.999999)
            target = turn(x, y, z)
            for origin, end in (((26.5, 6.75, 20.75), face), ((26.5, 6.75, 23.25), reverse_face)):
                seen = voxels_between(point(origin), point(end))
                assert target in seen
                assert all(rotated.get(v) == "minecraft:water" for v in seen - {target}), seen
                count += 1
    assert count == 24


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument(
        "--reference-dir", type=Path,
        help="Exact original thermal.nbt and trench.nbt for shallow checkouts; hashes are verified",
    )
    args = cli.parse_args()
    try:
        old_root, original_states = read(original("thermal.nbt", args.reference_dir))
        original_trench = original("trench.nbt", args.reference_dir)
    except (OSError, subprocess.CalledProcessError, ValueError) as exc:
        cli.error(f"{exc}; use a clone containing {BASE} or supply --reference-dir")

    raw = (ROOT / STRUCTURES / "thermal.nbt").read_bytes()
    new_root, new_states = read(raw)
    assert old_root == new_root and original_states.keys() == new_states.keys()
    assert {k for k in new_states if new_states[k] != original_states[k]} == set(CHANGES)
    for k, (before, after) in CHANGES.items():
        assert original_states[k] == ({"Name": f"minecraft:{before}"}, None)
        assert new_states[k] == ({"Name": f"minecraft:{after}"}, None)
    assert (ROOT / STRUCTURES / "trench.nbt").read_bytes() == original_trench
    clear_views(new_states)
    print("PASS 3/8263 solid changes, byte-identical trench, 24 paired-view rotation rays:",
          hashlib.sha256(raw).hexdigest())


if __name__ == "__main__":
    main()
