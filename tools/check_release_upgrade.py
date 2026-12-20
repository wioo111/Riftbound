"""Audit stable Riftstrata data paths between two production archives.

This is static evidence only: counts of resource keys are not counts of
registered items, validated worldgen, or successful save upgrades.
"""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
from zipfile import BadZipFile, ZipFile
import json
from release_payload_paths import is_denied


FAMILIES = (
    ("recipes", "data/riftstrata/recipes/", ".json"),
    ("advancements", "data/riftstrata/advancements/", ".json"),
    ("loot_tables", "data/riftstrata/loot_tables/", ".json"),
    ("structures", "data/riftstrata/structures/", ".nbt"),
    ("worldgen_structures", "data/riftstrata/worldgen/structure/", ".json"),
    ("worldgen_structure_sets", "data/riftstrata/worldgen/structure_set/", ".json"),
    ("template_pools", "data/riftstrata/worldgen/template_pool/", ".json"),
    ("registered_biome_data", "data/riftstrata/worldgen/biome/", ".json"),
    ("item_model_resources_not_item_registry", "assets/riftstrata/models/item/", ".json"),
)
PERSISTENT = {family[0] for family in FAMILIES if not family[0].startswith("item_model")}
LOCALE_KEYS = ("en_us", "zh_cn")


def inventory(archive):
    names = archive.namelist()
    if len(names) != len(set(names)):
        raise ValueError("Archive has duplicate entry names")
    if "dev/riftstrata/Riftstrata.class" not in names:
        raise ValueError("Not a Riftstrata production archive")
    if any(is_denied(n) for n in names):
        raise ValueError("Production archive contains a test probe")
    if archive.testzip():
        raise ValueError("Archive CRC verification failed")
    check = {}
    for family, prefix, suffix in FAMILIES:
        check[family] = {
            "riftstrata:" + name[len(prefix):-len(suffix)]: archive.read(name)
            for name in names if name.startswith(prefix) and name.endswith(suffix)
        }
    for language in LOCALE_KEYS:
        path = f"assets/riftstrata/lang/{language}.json"
        strings = json.loads(archive.read(path).decode("utf-8-sig"))
        if not isinstance(strings, dict) or not strings:
            raise ValueError(f"Missing or invalid locale: {language}")
        check[f"translations_{language}"] = strings
    return check


def compare(old, new):
    changes = {}
    for family, prev in old.items():
        cur = new[family]
        additions = sorted(set(cur) - set(prev))
        removals = sorted(set(prev) - set(cur))
        edits = []
        for key in sorted(set(prev) & set(cur)):
            a, b = prev[key], cur[key]
            if isinstance(a, bytes) and isinstance(b, bytes) and a != b:
                if a[:2] != b"\x1f\x8b" and b[:2] != b"\x1f\x8b":
                    try:
                        same = json.loads(a) == json.loads(b)
                    except (UnicodeError, ValueError):
                        same = False
                    if same:
                        continue
            if a != b:
                edits.append(key)
        changes[family] = {"old": len(prev), "new": len(cur),
                           "added": additions, "removed": removals, "changed": edits}
    violations = {family: info["removed"] for family, info in changes.items()
                  if family in PERSISTENT and info["removed"]}
    return changes, violations


def main():
    p = ArgumentParser(description=__doc__)
    p.add_argument("baseline", type=Path)
    p.add_argument("candidate", type=Path)
    args = p.parse_args()
    try:
        with ZipFile(args.baseline) as baseline, ZipFile(args.candidate) as candidate:
            changes, violations = compare(inventory(baseline), inventory(candidate))
    except (BadZipFile, OSError, KeyError, ValueError) as exc:
        p.exit(2, f"Archive audit failed: {exc}\n")
    print(json.dumps({
        "mode": "static production archive resource keys only",
        "baseline_sha256": sha256(args.baseline.read_bytes()).hexdigest(),
        "candidate_sha256": sha256(args.candidate.read_bytes()).hexdigest(),
        "families": changes, "removed_persistent_ids": violations, "passed": not violations,
    }, indent=2, ensure_ascii=False))
    return 1 if violations else 0


if __name__ == "__main__":
    raise SystemExit(main())
