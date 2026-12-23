"""Check inventory-triggered unlocks, no new crafting IDs and preserved growth limits."""
import json
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/riftstrata"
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
    """One ordinary inventory item is sufficient; don't mistake an AND for an unlock."""
    want = f"riftstrata:{item}"
    for adv in advancements:
        if f"riftstrata:{recipe}" not in adv.get("rewards", {}).get("recipes", []):
            continue
        criteria = adv["criteria"]
        reqs = adv.get("requirements", [[k] for k in criteria])
        sufficient = set()
        for key, criterion in criteria.items():
            if criterion["trigger"] != "minecraft:inventory_changed":
                continue
            cond = criterion.get("conditions", {})
            concrete = cond.get("items", ())
            if set(cond) != {"items"} or len(concrete) != 1:
                continue
            if set(concrete[0]) == {"items"} and want in concrete[0]["items"]:
                sufficient.add(key)
        if reqs and all(sufficient.intersection(group) for group in reqs):
            return True
    return False


def negative_controls():
    condition = {"trigger": "minecraft:inventory_changed", "conditions":
                 {"items": [{"items": ["riftstrata:shadow_scale"]}]}}
    different = {"trigger": "minecraft:location"}
    a = {"criteria": {"material": condition, "other": different},
         "rewards": {"recipes": ["riftstrata:mechanical_worm"]}}
    assert not present("shadow_scale", "mechanical_worm", [a]) # default AND
    a["requirements"] = [["material", "other"]]
    assert present("shadow_scale", "mechanical_worm", [a]) # explicit OR
    condition["conditions"]["items"].append({"items": ["minecraft:redstone"]})
    assert not present("shadow_scale", "mechanical_worm", [a]) # inventory item AND
    condition["conditions"]["items"].pop()
    condition["conditions"]["items"][0]["count"] = {"min": 2}
    assert not present("shadow_scale", "mechanical_worm", [a]) # two items required


def growth_contract():
    s=(ROOT/"src/main/java/dev/riftstrata/progression/PlayerProgression.java").read_text(encoding="utf-8")
    def value(name):
        return int(re.search(r"\b"+name+r"\s*=\s*(\d+)\s*;",s).group(1))
    assert value("LIFE_LIMIT")==10 and value("MANA_LIMIT")==9 and value("UNIT")==20
    assert re.search(r"double amount\s*=\s*2\s*\*\s*lifeCrystals\s*;",s)
    assert re.search(r"baseMana\(int crystals\)\s*\{\s*return UNIT \* \(1 \+ crystals\);",s)
    spend=s.split("public static boolean tryConsumeMana(",1)[1].split("public static void restoreMana(",1)[0]
    assert "boolean creative = player.isCreative();" in spend
    assert "float available = creative ? 0 : getMana(player);" in spend
    assert "if (!creative && available < amount)" in spend
    assert spend.index("return false;",spend.index("available < amount")) < spend.index("if (!creative) data.mana = available - amount;")
    assert "if (!creative) data.mana = available - amount;" in spend
    assert "data.sync(player);" in spend
    cast=s.split("public static boolean cast(",1)[1].split("static boolean wingReady",1)[0]
    assert cast.index("!spendForCast") < cast.index("addCooldown")
    assert "!tryConsumeMana(player, castCost(item, baseCost))" in s


def main():
    negative_controls()
    growth_contract()
    advancements = [read(f) for f in (DATA / "advancements").rglob("*.json")]
    for item, recipes in UNLOCK.items():
        for recipe in recipes:
            assert (DATA / "recipes" / f"{recipe}.json").is_file(), recipe
            assert present(item, recipe, advancements), (item, recipe)
    worm = read(DATA / "recipes/mechanical_worm.json")
    assert worm["pattern"] == [" R ", "ISI", " R "]
    assert {k: v["item"] for k, v in worm["key"].items()} == {
        "I": "minecraft:iron_ingot", "R": "minecraft:redstone", "S": "riftstrata:shadow_scale"}
    assert worm["result"]["item"] == "riftstrata:mechanical_worm"
    recipes = list((DATA / "recipes").glob("*.json"))
    # The original 22 recipe identities must remain. Later approved milestones
    # intentionally add recipes: the full approved count has its own contract check.
    baseline="a14132cb1fae198c98e6d1ab09a5bbe193e9adb139554be00915f3fabeeea9f1"
    relative=(DATA/"recipes").relative_to(ROOT).as_posix()
    archived=subprocess.check_output(["git","ls-tree","-r","--name-only",baseline,"--",relative],cwd=ROOT).decode().splitlines()
    original={Path(n).name for n in archived if Path(n).parent.as_posix()==relative and n.endswith(".json")}
    assert len(original)==22 and original<={p.name for p in recipes},original-{p.name for p in recipes}
    print(f"{sum(map(len, UNLOCK.values()))} material-to-recipe checks, all 22 historical IDs retained among {len(recipes)} current root recipes; "
          "growth caps and four false-positive controls: static coverage only")

if __name__ == "__main__":
    main()
