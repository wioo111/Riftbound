"""Compare saved Forge registry names after isolated build/runtime tests.

The Forge snapshot is authoritative only for registries it serializes. It is
not a substitute for checks of worldgen datapacks, slot contents or migration.
"""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
import json

import nbtlib


RUNTIMES = {"minecraft": "1.20.1", "forge": "47.3.0", "geckolib": "4.8.6"}
REQUIRED = ("minecraft:item", "minecraft:block", "minecraft:entity_type",
            "minecraft:enchantment", "minecraft:mob_effect", "minecraft:potion",
            "minecraft:sound_event")
BOSSES = {
    "froststone_guardian", "rift_ray", "eye_of_cthulhu", "eater_of_worlds",
    "deerclops", "king_slime", "brain_of_cthulhu", "the_destroyer",
    "eidolon_wyrm", "moon_lord",
}


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def read_snapshot(path, version):
    world = nbtlib.load(path)
    archive = world["fml"]
    mod_ids = [str(m["ModId"]) for m in archive["LoadingModList"]]
    require(len(mod_ids) == len(set(mod_ids)), "Duplicate mod IDs in Forge snapshot")
    versions = {str(m["ModId"]): str(m["ModVersion"]) for m in archive["LoadingModList"]}
    for mod, expected in (RUNTIMES | {"riftstrata": version}).items():
        require(versions.get(mod) == expected, f"{mod} expected {expected}, saved: {versions.get(mod)}")
    selected = {}
    all_registries = archive["Registries"]
    for reg in REQUIRED:
        names = [str(x["K"]) for x in all_registries[reg]["ids"]]
        ours = {name for name in names if name.startswith("riftstrata:")}
        require(len(names) == len(set(names)), f"Duplicate names in {reg}")
        require(ours, f"Missing Riftstrata keys in {reg}")
        selected[reg] = ours
    biome_registry = all_registries.get("minecraft:worldgen/biome", {})
    return {
        "level_dat_sha256": sha256(path.read_bytes()).hexdigest(),
        "seed": int(world["Data"]["WorldGenSettings"]["seed"]),
        "versions": versions, "keys": selected,
        "dynamic_biome_snapshot_entries": len(biome_registry.get("ids", ())),
    }


def compare(baseline, candidate):
    changes = {}
    for reg, old in baseline["keys"].items():
        new = candidate["keys"][reg]
        changes[reg] = {"old": len(old), "new": len(new), "added": sorted(new-old), "removed": sorted(old-new)}
    expected = {"riftstrata:" + item for item in BOSSES}
    return changes, sorted(expected-candidate["keys"]["minecraft:entity_type"])


def unchanged(changes, missing_bosses):
    # This release permits two data-driven biomes, not new entries in these
    # seven saved registries. Any future exception must be reviewed explicitly.
    return not missing_bosses and all(
        not change["removed"] and not change["added"] for change in changes.values()
    )


def main():
    p = ArgumentParser(description=__doc__)
    p.add_argument("baseline_level_dat", type=Path)
    p.add_argument("candidate_level_dat", type=Path)
    p.add_argument("--baseline-version", default="0.12.0")
    p.add_argument("--version", required=True, help="Expected candidate ModVersion from the actual save")
    args = p.parse_args()
    try:
        base = read_snapshot(args.baseline_level_dat, args.baseline_version)
        cand = read_snapshot(args.candidate_level_dat, args.version)
        changes, missing_bosses = compare(base, cand)
    except (ValueError, KeyError, OSError) as ex:
        p.exit(2, f"Registry snapshot audit failed: {ex}\n")
    clean = unchanged(changes, missing_bosses)
    print(json.dumps({
        "mode": "persisted Forge registry name comparison; numeric IDs are not a persistence contract",
        "baseline": {k: v for k, v in base.items() if k != "keys"},
        "candidate": {k: v for k, v in cand.items() if k != "keys"},
        "changes": changes, "missing_boss_entity_ids": missing_bosses,
        "dynamic_biomes": "validate separately in actual FULL chunk palettes",
        "passed": clean,
    }, indent=2))
    return 0 if clean else 1


if __name__ == "__main__":
    raise SystemExit(main())
