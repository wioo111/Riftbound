"""Authored exploration cache rewards, all using existing items and loot functions.

Guaranteed practical items are small stacks. Premium extras are independent one-roll
pools with explicit ceilings. No boss-exclusive summons/materials, permanent growth,
new registries, or global vanilla loot changes. Keep original pools and record rolls.
"""
from pathlib import Path
import argparse
import json

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/riftstrata/loot_tables/chests"
M = "minecraft:"
R = "riftstrata:"
PREFIX = "riftstrata_exploration_"


def item(name, low=1, high=1, weight=1):
    value = {"type": M+"item", "name": name if ":" in name else M+name}
    if weight != 1:
        value["weight"] = weight
    if low != 1 or high != 1:
        count = low if low == high else {"type": M+"uniform", "min": low, "max": high}
        value["functions"] = [{"function": M+"set_count", "count": count}]
    return value


def pool(key, suffix, *entries, chance=1.0):
    p = {"name": PREFIX+key.replace("/", "_")+"_"+suffix, "rolls": 1, "entries": list(entries)}
    if chance < 1:
        p["conditions"] = [{"condition": M+"random_chance", "chance": chance}]
    return p


# Existing caches: resource bundles and optional premiums chosen by the route.
# Avoid modifying exact mechanism supplies (rail repair, crimson spine, etc.).
REWARDS = {
    "corruption_cache": [("provisions", [item(R+"hunter_stew"), item("bread",4,6), item("golden_carrot",2,3)],1),
                         ("arrows", [item("arrow",8,14)],1)],
    "corruption_core": [("star", [item(R+"fallen_star",1,2)],1),
                        ("treasure", [item("golden_apple"),item("diamond"),item("emerald",3,5)],.55),
                        ("restoration", [item(R+"star_apple",2,3)],1)],
    "crimson_cache": [("provisions", [item(R+"honey_venison",2,3)],1),
                      ("defence", [item(R+"armor_piercing_arrow",3,5),item(R+"holy_salt_bottle"),item("shield")],1)],
    "crimson_core": [("wards", [item(R+"ward_candle",2,3)],1),
                     ("treasure", [item("golden_apple"),item("diamond"),item("gold_ingot",4,7)],.60),
                     ("alchemist", [item(R+"corrosion_bottle",1,2),item(R+"holy_salt_bottle",1,2)],1)],
    "abyss/supply": [("air", [item(R+"abyss_fish_soup")],1)],
    "abyss/wreck": [("salvage", [item("iron_ingot",3,6),item("gold_ingot",2,4),item("emerald",2,4)],1),
                   ("air", [item(R+"abyss_fish_soup")],1)],
    "abyss/city_v013": [("shell", [item("nautilus_shell")],1),
                        ("treasure", [item("diamond"),item("emerald",3,5),item("golden_apple")],.65),
                        ("recovery", [item(R+"crab_chowder")],1)],
    "abyss/thermal": [("mineral", [item("amethyst_shard",4,7),item("gold_ingot",2,4),item("redstone",5,9)],1),
                      ("treasure", [item("diamond"),item("nautilus_shell")],.4)],
    "ancient/archive": [("scribe", [item("lapis_lazuli",6,10),item("experience_bottle",2,4),item("book",3,5)],1)],
    "ancient/works": [("salvage", [item(R+"rusted_iron_parts",2,4),item(R+"scrap_copper_parts",3,5)],1),
                      ("tool", [item("iron_pickaxe"),item("iron_ingot",3,5),item("redstone_block")],.5)],
    "ancient/tomb": [("treasure", [item("emerald",2,4),item("golden_apple"),item("gold_ingot",3,5)],1),
                     ("wards", [item(R+"ward_candle",1,2)],.5)],
    "facility/abandoned_farm": [("harvest", [item(R+"cooked_venison",2,4),item("carrot",3,5),item("potato",3,5)],1)],
    "facility/shallow_supply": [("air", [item(R+"abyss_fish_soup")],1)],
    "long_night/cartographer": [("survey", [item("compass")],1)],
    "long_night/blacksmith": [("salvage", [item(R+"rusted_iron_parts",2,4),item("iron_ingot",2,4)],1)],
    "long_night/henhouse": [("provisions", [item(R+"hunter_stew"),item(R+"smoked_rabbit",2,3)],1)],
    "long_night/crypt": [("wards", [item(R+"ward_candle",1,2)],1),
                         ("treasure", [item("golden_apple"),item("emerald",2,3)],.4)],
    "crafts/ice_temple_record": [("winter", [item(R+"frost_bottle"),item("golden_carrot",2,3)],1)],
    # Separate supply alcoves, each one additional chest, no recursive base table.
    "wilderness/iron_gallery_supply": [("ammo", [item(R+"armor_piercing_arrow",2,5)],1),
                                         ("repair", [item("iron_ingot",2,4)],1),
                                         ("healing", [item("golden_apple")],.3)],
    "wilderness/palace_reliquary_supply": [("air", [item(R+"abyss_fish_soup")],1),
                                            ("salvage", [item("gold_ingot",2,4),item("ender_pearl",1,2)],1),
                                            ("gem", [item("diamond")],.25)],
    "wilderness/full_ice_temple": [("winter", [item(R+"frost_bottle")],1),
                                    ("recovery", [item("golden_apple"),item(R+"hunter_stew")],1),
                                    ("treasure", [item("diamond"),item("emerald",2,4)],.45)],
    "wilderness/shipyard_supply": [("rest", [item(R+"hunter_stew"),item(R+"dried_mutton",2,3)],1),
                                    ("return", [item("ender_pearl",1,2)],1)],
    "wilderness/shipyard_treasure": [("salvage", [item("iron_ingot",3,5),item("gold_ingot",2,4)],1),
                                      ("treasure", [item("diamond"),item(R+"fallen_star",1,2)],.60)],
}
NEW_BASES = {
    "wilderness/iron_gallery_supply": None,
    "wilderness/palace_reliquary_supply": None,
    "wilderness/full_ice_temple": M+"chests/igloo_chest",
    "wilderness/shipyard_supply": M+"chests/shipwreck_supply",
    "wilderness/shipyard_treasure": M+"chests/shipwreck_treasure",
}


def with_bonus(key, table):
    if key not in REWARDS:
        return table
    existing = [p for p in table["pools"] if not p.get("name","").startswith(PREFIX)]
    extra = [pool(key, suffix, *entries, chance=chance) for suffix, entries, chance in REWARDS[key]]
    # Craft record rolls are composed after owner-specific loot, including when run separately.
    index = next((i for i,p in enumerate(existing) if p.get("name","").startswith("riftstrata_crafts_")),len(existing))
    return {**table, "pools": existing[:index]+extra+existing[index:]}


def new_table(key):
    base = NEW_BASES[key]
    old = [] if base is None else [{"rolls":1,"entries":[{"type":M+"loot_table","name":base}]}]
    return with_bonus(key, {"type":M+"chest","pools":old})


def serialize(value):
    return (json.dumps(value,ensure_ascii=False,indent=2)+"\n").encode("utf-8")


def products(root=ROOT):
    for key in REWARDS:
        target=root/(key+".json")
        if key in NEW_BASES:
            value=new_table(key)
        else:
            value=with_bonus(key,json.loads(target.read_bytes()))
        yield target, serialize(value)


if __name__ == "__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--apply",action="store_true")
    args=cli.parse_args()
    for p,data in products():
        if args.apply:
            p.parent.mkdir(parents=True,exist_ok=True)
            p.write_bytes(data)
        elif not p.is_file() or p.read_bytes()!=data:
            raise SystemExit("exploration reward source differs: "+str(p))
    print(f"Exploration reward source: {len(REWARDS)} route-specific tables, deterministic overlay")
