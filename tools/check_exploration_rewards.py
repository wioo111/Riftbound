"""Static checks for exact authored exploration reward composition and route IDs."""
import gzip
import json
from pathlib import Path

from exploration_reward_loot import ROOT, REWARDS, NEW_BASES, PREFIX, products
from wild_dungeon_loot import CACHES, pools, barrels

RES = ROOT.parents[3]
REG = RES / "assets/riftstrata"
DATA = RES / "data/riftstrata"
languages = [json.loads((REG/"lang"/(lang+".json")).read_bytes()) for lang in ("zh_cn","en_us")]

for target, expected in products():
    assert target.read_bytes()==expected, target
    itemized = [p for p in json.loads(expected)["pools"] if p.get("name","").startswith(PREFIX)]
    assert itemized and len({p["name"] for p in itemized})==len(itemized), target
    for p in itemized:
        assert p["rolls"]==1
        assert p["entries"]
        for e in p["entries"]:
            assert e["type"]=="minecraft:item" and e.get("weight",1)>0
            if e["name"].startswith("riftstrata:"):
                item=e["name"].split(":",1)[1]
                assert (REG/"models/item"/(item+".json")).is_file(), (target,item)
                assert all(any(prefix+".riftstrata."+item in lang for prefix in ("item","block")) for lang in languages), (target,item)
            for f in e.get("functions",[]):
                assert f["function"]=="minecraft:set_count"
                n=f["count"]
                if isinstance(n,int): assert 1<=n<=14
                else: assert n["type"]=="minecraft:uniform" and 1<=n["min"]<=n["max"]<=14
        for c in p.get("conditions",[]):
            assert c["condition"]=="minecraft:random_chance" and 0<c["chance"]<=.65

num=0
for c in CACHES:
    if c.structure=="wild_badlands_settlement":continue
    for fixed in (False,True) if c.key=="star" else (False,):
        key="star_compact" if fixed else c.key
        actual=json.loads((ROOT/"wilderness"/(key+".json")).read_bytes())["pools"]
        previous=[p for p in actual if not p.get("name")]
        assert previous==pools(c,fixed),key
        assert sum(1 for p in previous if len(p["entries"])==1 and p["entries"][0].get("name")=="riftstrata:"+c.relic and p["rolls"]==1)==1,key
        num+=1

for template,keys in {
    "ancient/expansion_ice_temple_0": ("wilderness/full_ice_temple",),
    "ancient/expansion_ice_temple_1": ("wilderness/full_ice_temple",),
    "far_rift/sites/lost_shipyard_compact": ("wilderness/shipyard_supply","wilderness/shipyard_treasure"),
    "far_rift/sites/lost_shipyard_ruptured": ("wilderness/shipyard_supply","wilderness/shipyard_treasure"),
}.items():
    path=DATA/"structures"/(template+".nbt")
    found=tuple(n.get("LootTable",(None,None))[1] for n in barrels(gzip.decompress(path.read_bytes())))
    assert set(found)=={"riftstrata:chests/"+k for k in keys} and len(found)==len(keys), (template,found)
print(f"PASS {len(REWARDS)} source-exact reward tables, {len(NEW_BASES)} new scoped tables, {num} guaranteed dungeon/far-rift relics and four active template redirects. No live chest generation claimed.")
