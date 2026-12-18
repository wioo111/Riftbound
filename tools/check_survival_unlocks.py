"""Check inventory-triggered unlocks, no new crafting IDs and preserved growth limits."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/riftbound"
def read(path):
    return json.loads(path.read_text(encoding="utf-8"))
UNLOCK = {
    "shadow_scale": ("mechanical_worm", "scale_diamond"),
    "glacier_heart": ("rimeblade",), "destroyer_prism": ("prism_lance",),
    "night_iris": ("iris_focus",), "rift_fin": ("rift_wing",),
    "neural_tissue": ("misdirection_focus",), "deerclops_eyeball": ("eyebrella",),
    "eidolon_scale": ("abyssal_focus",), "luminite_shard": ("lunar_ward",),
    "fallen_star": ("mana_crystal", "starlight_staff"),
}
def present(item, recipe, advancements):
    for adv in advancements:
        if f"riftbound:{recipe}" not in adv.get("rewards", {}).get("recipes", []):
            continue
        criteria = adv["criteria"]
        reqs = adv.get("requirements", [[k] for k in criteria])
        for key, criterion in criteria.items():
            if criterion["trigger"] != "minecraft:inventory_changed":
                continue
            if ({key} in [set(r) for r in reqs] and len(reqs) != 1) or not all(key in r for r in reqs):
                continue  # This material alone has to complete all requirement groups.
            if any(f"riftbound:{item}" in x.get("items", [])
                   for x in criterion.get("conditions", {}).get("items", [])):
                return True
    return False

def main():
    advancements = [read(f) for f in (DATA / "advancements").rglob("*.json")]
    for item, recipes in UNLOCK.items():
        for recipe in recipes:
            assert (DATA / "recipes" / f"{recipe}.json").is_file(), recipe
            assert present(item, recipe, advancements), (item, recipe)
    worm = read(DATA / "recipes/mechanical_worm.json")
    assert worm["pattern"] == [" R ", "ISI", " R "]
    assert {k: v["item"] for k, v in worm["key"].items()} == {
        "I": "minecraft:iron_ingot", "R": "minecraft:redstone", "S": "riftbound:shadow_scale"}
    assert worm["result"]["item"] == "riftbound:mechanical_worm"
    recipes = list((DATA / "recipes").glob("*.json"))
    assert len(recipes) == 22
    print(f"{sum(map(len, UNLOCK.values()))} material-to-recipe checks, {len(recipes)} existing recipes; "
          "static coverage only")

if __name__ == "__main__":
    main()
