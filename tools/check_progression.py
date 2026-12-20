"""Check progression data and production packaging independently of Minecraft probes."""
import json
from pathlib import Path
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
DATA = ROOT / "data/riftstrata"


def data(path):
    return json.loads((DATA / (path + ".json")).read_bytes())


def verify(jar):
    for name in ("mana_crystal", "amethyst_staff", "starlight_staff", "rift_wing", "iris_focus"):
        recipe = data("recipes/" + name)
        assert recipe["result"]["item"] == "riftstrata:" + name
        advancement = data("advancements/recipes/" + name)
        assert advancement["rewards"]["recipes"] == ["riftstrata:" + name]
        assert recipe.get("ingredients") or recipe.get("pattern")
    recipe = data("recipes/mana_crystal")
    assert sum(ingredient["item"] == "riftstrata:fallen_star" for ingredient in recipe["ingredients"]) == 3
    loot = data("loot_tables/blocks/life_crystal_block")["pools"][0]
    variants = loot["entries"][0]["children"]
    assert loot["rolls"] == 1 and len(variants) == 2
    assert variants[0]["name"] == "riftstrata:life_crystal_block"
    assert variants[1]["name"] == "riftstrata:life_crystal"
    assert "fortune" not in json.dumps(loot)
    for key in ("life_crystal", "deep_life_crystal", "lush_life_crystal"):
        assert data("forge/biome_modifier/" + key)["features"] == "riftstrata:" + key
        assert data("worldgen/placed_feature/" + key)["feature"] == "riftstrata:life_crystal"
    with zipfile.ZipFile(jar) as archive:
        assert not archive.testzip()
        entries = set(archive.namelist())
        assert "dev/riftstrata/progression/PlayerProgression.class" in entries
        assert "dev/riftstrata/client/ManaOverlay.class" in entries
        assert "assets/riftstrata/textures/gui/mana_stars.png" in entries
        assert all("ProgressionProbe" not in name for name in entries)
        for directory in ("worldgen", "loot_modifiers", "forge", "advancements/recipes"):
            for file in (DATA / directory).rglob("*.json"):
                assert json.loads(archive.read(file.relative_to(ROOT).as_posix())) == json.loads(file.read_bytes())
    print("PASS progression recipes, unlocks, loot, biome wiring, and production archive")


if __name__ == "__main__":
    verify(sys.argv[1])
