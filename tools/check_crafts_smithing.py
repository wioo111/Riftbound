"""Static receipt for #286; intentionally makes no runtime claims."""
import json
from pathlib import Path
from crafts_smithing import ROOT, DATA, FRAG, generate

def read(p):
    return json.loads(p.read_text(encoding="utf8"))

recipes = [DATA / f"recipes/crafts/{n}.json" for n in range(76, 88)]
unlocks = [DATA / f"advancements/crafts/smithing/{n}.json" for n in range(76, 88)]
fragment = [FRAG / f for f in ("zh_cn.json", "en_us.json", "ledger.json")]
files = recipes + unlocks + fragment + [DATA/"tags/blocks/crafts/frost_mineable.json"]
before = {p: p.read_bytes() for p in files}
generate()
assert all(p.read_bytes() == content for p, content in before.items()), "Generated data drift"
zh, en, ledger = map(read, fragment)
assert set(zh) == set(en) and len(zh) == 51 and all(zh.values()) and all(en.values())
assert [r["number"] for r in ledger] == list(range(76, 88))
for row, rp, ap in zip(ledger, recipes, unlocks):
    recipe, advancement = read(rp), read(ap)
    n = row["number"]
    assert recipe["type"] == "riftstrata:crafts_imbue" and recipe["number"] == n
    assert recipe["template"] == {"item": row["template"]}
    assert recipe["base"] == {"item": row["base"]} and row["base"] == row["output"]
    assert recipe["addition"] == {"item": row["addition"]}
    assert advancement["rewards"]["recipes"] == [row["recipe"]]
    assert advancement["criteria"]["boss_material"]["conditions"]["items"] == [{"items": [row["template"]]}]
    loot = (DATA/f"loot_tables/entities/{row['source'].split(':')[1]}.json").read_text(encoding="utf8")
    assert '"' + row["template"] + '"' in loot, row
    for suffix in ("", ".detail", ".recipe", ".solvent"):
        assert f"riftstrata.crafts.smithing.{n}{suffix}" in en
assert read(recipes[8])["addition"] == {"item": "minecraft:redstone_block"}
print("12 recipes / 12 vanilla discoveries / 12 verified Boss loot links / 51 locale keys per language / regeneration identical")
