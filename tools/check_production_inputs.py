"""Verify the installed archive against production classes and vanilla recipe limits."""
from pathlib import Path
import json
import sys
import zipfile

def check(classes: Path, jar: Path) -> None:
    expected = {file.relative_to(classes).as_posix() for file in classes.rglob("*.class")}
    if not expected:
        raise ValueError("No production classes found")
    failures = []
    recipes = 0
    with zipfile.ZipFile(jar) as archive:
        bad_crc = archive.testzip()
        if bad_crc:
            failures.append(f"Invalid CRC: {bad_crc}")
        names = archive.namelist()
        actual = {name for name in names if name.endswith(".class")}
        for name in sorted(expected - actual):
            failures.append(f"Missing compiled class: {name}")
        for name in sorted(actual - expected):
            failures.append(f"Unexpected class: {name}")
        for name in sorted(actual):
            if "Probe" in name.rsplit("/", 1)[-1]:
                failures.append(f"Development probe in installed archive: {name}")
        for name in names:
            if not name.startswith("data/riftstrata/recipes/") or not name.endswith(".json"):
                continue
            data = json.loads(archive.read(name))
            kind = data.get("type", "").removeprefix("minecraft:")
            if kind == "crafting_shaped":
                recipes += 1
                rows = data.get("pattern")
                if (not isinstance(rows, list) or not 1 <= len(rows) <= 3
                        or not all(isinstance(row, str) and 1 <= len(row) <= 3 for row in rows)
                        or len({len(row) for row in rows}) != 1):
                    failures.append(f"Invalid vanilla shaped recipe rows: {name}: {rows!r}")
                    continue
                symbols = set("".join(rows)) - {" "}
                keys = data.get("key")
                if not symbols or not isinstance(keys, dict) or set(keys) != symbols:
                    failures.append(f"Vanilla shaped recipe key/pattern mismatch: {name}")
            elif kind == "crafting_shapeless":
                recipes += 1
                ingredients = data.get("ingredients")
                if not isinstance(ingredients, list) or not 1 <= len(ingredients) <= 9:
                    failures.append(f"Invalid vanilla shapeless recipe ingredient count: {name}")
    if failures:
        raise SystemExit("\n".join(failures))
    print(f"PASS production class inventory ({len(expected)}) and vanilla recipe shapes ({recipes})")

if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: check_production_inputs.py <compiled-class-root> <production.jar>")
    check(Path(sys.argv[1]), Path(sys.argv[2]))
