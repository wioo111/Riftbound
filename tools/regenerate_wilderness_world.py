"""Compose the reviewed wilderness data layers only after source registries are wired."""
import json
import re
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory

import wild_dungeon_loot
import wild_dungeon_residents

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / "tools"
JAVA = ROOT / "src/main/java/dev/riftstrata"

def read(name):
    return (JAVA / name).read_text(encoding="utf-8")

def run(name, *args):
    subprocess.run([sys.executable, "-B", str(TOOLS / name), *map(str,args)], check=True, cwd=ROOT)

def main():
    relic = read("world/relics/WildRelics.java")
    weapon = read("world/wildweapons/WildWeapons.java")
    creatures = read("world/wildlife/WildCreatures.java")
    entrance = read("Riftstrata.java")
    if any(f"{module}.register(bus);" not in entrance for module in
           ("WildRelics","WildWeapons","WildCreatures","LocalSound")):
        raise ValueError("wilderness registries are not in the mod entry point")
    if "ITEMS.register(relic.id," not in relic or "ITEMS.register(id," not in weapon or "TYPES.register(id," not in creatures:
        raise ValueError("wilderness registry declarations changed without review")
    items = {f"riftstrata:{name}" for name in
             re.findall(r'(?m)^\s*[A-Z0-9_]+\("([a-z_]+)"\)[,;]', relic)
             + re.findall(r'= item\("([a-z_]+)"', weapon)}
    entities = {f"riftstrata:{name}" for name in re.findall(r'\btype\("([a-z_]+)"', creatures)}
    if items != wild_dungeon_loot.ITEMS or entities != wild_dungeon_residents.REGISTRY:
        raise ValueError(f"registration/loot mismatch items={items ^ wild_dungeon_loot.ITEMS} entities={entities ^ wild_dungeon_residents.REGISTRY}")
    # Keep transient manifests inside the isolated A-drive integration checkout.
    with TemporaryDirectory(prefix=".wild-registry-",dir=ROOT) as tmp:
        i, e = Path(tmp)/"items.json", Path(tmp)/"entities.json"
        i.write_text(json.dumps(sorted(items)),encoding="utf-8")
        e.write_text(json.dumps(sorted(entities)),encoding="utf-8")
        run("generate_wild_badlands.py","--story","--write")
        run("wild_old_dungeon_cues.py","--apply")
        run("wild_dungeon_loot.py","--apply","--verified-ids",i)
        run("wild_dungeon_residents.py","--apply","--verified-ids",e)
        # Resident generation now composes all reviewed settlement overlays.
        # The library-only Watchman route remains a separate authored overlay.
        run("immersion_watchman/route.py")
        # Optional expanded prison inherits the fully layered compact assets.
        run("generate_prison_annex.py","--write")

if __name__ == "__main__":
    main()

