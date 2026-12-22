"""Source-level regression: numbered recipes and strictly bounded geology."""
from argparse import ArgumentParser
from collections import Counter
from pathlib import Path
import gzip
import json
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools"))
from crafts_stonework_veins import STONES, int_value, read_nbt

RES = ROOT / "src/main/resources"
DATA = RES / "data/riftstrata"
ASSETS = RES / "assets/riftstrata"
arguments=ArgumentParser(description=__doc__)
arguments.add_argument("base", nargs="?", default="90a00a8")
arguments.add_argument("--after-archaeology", action="store_true",
                       help="Reproduce overlapping #288 changes in the control before comparing the #283 delta")
args=arguments.parse_args()
if args.after_archaeology:
    from generate_crafts_archaeology import SITES, overlay as archaeology_overlay


def load(path):
    return json.loads(path.read_bytes())

def names(blob):
    _,root = read_nbt(gzip.decompress(blob))
    palette = root[b"palette"][1][1]
    named = {}
    for block in root[b"blocks"][1][1]:
        name = tuple(map(int_value,block[b"pos"][1][1]))
        named[name] = (palette[int_value(block[b"state"][1])],block.get(b"nbt"))
    return {key:root[key] for key in (b"entities",b"size",b"DataVersion")},named

recipes={int(p.name[:3]):load(p) for p in (DATA/"recipes/crafts/stonework").glob("*.json")}
expected={42,43,44,45,50,51,52,53,*range(88,108)}
assert recipes.keys()==expected
expected_inputs=(
    {"minecraft:stone":4,"minecraft:ice":2,"minecraft:snow_block":2},
    {"minecraft:deepslate":6,"minecraft:rotten_flesh":1,"riftstrata:shadow_scale":1},
    {"minecraft:red_terracotta":4,"minecraft:deepslate":3,"minecraft:redstone":1},
    {"minecraft:deepslate":4,"minecraft:prismarine":2,"riftstrata:rock_shell_fragment":2},
)
families=("frost_rock","corruption_rock","crimson_rock","abyss_rock")
mine=load(RES/"data/minecraft/tags/blocks/mineable/pickaxe.json")
walls=load(RES/"data/minecraft/tags/blocks/walls.json")
lang=load(ROOT/"tools/crafts_stonework_lang.json")
assert not mine["replace"] and not walls["replace"]
for i, family in enumerate(families):
    base="riftstrata:"+family
    cooked="riftstrata:polished_"+family
    craft,smelt=recipes[42+i],recipes[50+i]
    assert craft["type"]=="minecraft:crafting_shapeless"
    assert Counter(x["item"] for x in craft["ingredients"])==Counter(expected_inputs[i])
    assert craft["result"]=={"item":base,"count":8}
    assert (smelt["ingredient"]["item"],smelt["result"],smelt["cookingtime"])==(base,cooked,200)
    outputs=[family+"_bricks",family+"_brick_stairs",family+"_brick_slab",family+"_brick_wall","chiseled_"+family]
    for j,s in enumerate(outputs):
        recipe=recipes[88+5*i+j]
        assert recipe=={"type":"minecraft:stonecutting","ingredient":{"item":cooked if j==4 else base},
                        "result":"riftstrata:"+s,"count":2 if j==2 else 1}
    assert "riftstrata:"+outputs[3] in walls["values"]
    assert len(load(ASSETS/f"blockstates/{outputs[1]}.json")["variants"])==40
    assert len(load(ASSETS/f"blockstates/{outputs[3]}.json")["multipart"])==9
    slab=load(DATA/f"loot_tables/blocks/{outputs[2]}.json")["pools"][0]["entries"][0]["functions"]
    assert slab[0]["count"]==2 and slab[0]["conditions"][0]["properties"]=={"type":"double"}
    for item in [family,"polished_"+family,*outputs]:
        assert f"riftstrata:{item}" in mine["values"]
        assert (ASSETS/f"models/item/{item}.json").exists()
        assert all(f"block.riftstrata.{item}" in l for l in lang.values())
        assert load(DATA/f"loot_tables/blocks/{item}.json")["pools"][0]["entries"][0]["name"]=="riftstrata:"+item
for path in (DATA/"recipes/crafts/stonework").glob("*.json"):
    advancement=load(DATA/"advancements/recipes/crafts/stonework"/path.name)
    assert advancement["rewards"]["recipes"]==["riftstrata:crafts/stonework/"+path.stem]
changed=0
for (pattern,variants),(stone,hosts,positions) in STONES.items():
    for variant in variants:
        p=DATA/"structures"/(pattern.format(variant)+".nbt")
        old=subprocess.check_output(["git","show",f"{args.base}:{p.relative_to(ROOT).as_posix()}"],cwd=ROOT)
        if args.after_archaeology:
            key=pattern.format(variant)
            if key in SITES:
                old=gzip.compress(archaeology_overlay(gzip.decompress(old),key,SITES[key]),mtime=0)
        a,first=names(old); b,second=names(p.read_bytes())
        assert a==b and first.keys()==second.keys()
        assert set(positions)=={pos for pos in first if first[pos]!=second[pos]}
        for pos in positions:
            assert first[pos][0][b"Name"][1].decode() in {"minecraft:"+native for native in hosts}
            assert second[pos][0][b"Name"][1].decode()=="riftstrata:"+stone and second[pos][1] is None
        changed+=len(positions)
print(f"#283 source PASS: {len(recipes)} exact recipes, 28 unlocks, 28 loot/item models; {changed} substitutions across 8 unchanged footprints")
