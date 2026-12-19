"""Check authored geometry and exact canonical NBT. No world or client launch."""
from collections import deque
from itertools import product
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import abyss
from abyss_wreck_pocket import CACHE, CACHE_APPROACH, HATCH_X, POCKET_MIN, POCKET_MAX, RID
from check_abyss import nbt_lite

ROOT = abyss.ROOT
WATER = "minecraft:water"

def unpack(what):
    d=nbt_lite(gzip.decompress((ROOT/f"structures/abyss/{what}.nbt").read_bytes()))
    result={tuple(p["pos"]):(d["palette"][p["state"]],p.get("nbt")) for p in d["blocks"]}
    assert len(d["blocks"])==len(result) and d["size"]==list(abyss.SIZE)
    assert d["DataVersion"]==3465 and not d["entities"]
    return result

def rotate(x,y,z,r):
    a,b=((x,z),(-z,x),(-x,-z),(z,-x))[r]
    return a,y,b

def prove_paths(blocks,r):
    model={rotate(*p,r):s[0]["Name"] for p,s in blocks.items()}
    region={rotate(x,y,z,r) for x,y,z in product(range(9,18),range(24,30),range(0,6))}
    def free(p):
        x,y,z=p
        return p in region and (x,y+1,z) in region and model.get(p)==WATER and model.get((x,y+1,z))==WATER
    def bfs(a,b):
        a=rotate(*a,r); b=rotate(*b,r)
        assert free(a) and free(b)
        todo=deque([a]); steps={a:0}
        while todo:
            p=todo.popleft()
            if p==b:return steps[b]
            for d,dx in product(range(3),(-1,1)):
                c=list(p);c[d]+=dx;c=tuple(c)
                if c not in steps and free(c):todo.append(c);steps[c]=steps[p]+1
        raise AssertionError((a,b))
    a,b=[(x,27,5) for x in HATCH_X]
    assert model[rotate(11,28,3,r)]=="minecraft:sea_lantern"
    assert model[rotate(*CACHE,r)]=="minecraft:barrel"
    return [bfs(a,CACHE_APPROACH),bfs(CACHE_APPROACH,a),bfs(b,CACHE_APPROACH),bfs(CACHE_APPROACH,b),bfs(a,b)]

def checks():
    stock=unpack("trench")
    custom=unpack(RID)
    assert all(custom[p]==v for p,v in stock.items())
    added=custom.keys()-stock.keys()
    box=set(product(*(range(a,b+1) for a,b in zip(POCKET_MIN,POCKET_MAX))))
    halo={(x,28,z) for x,z in product(HATCH_X,(4,5))}
    assert added==box|halo and len(added)==220
    boundary={p for p in box if any(n==a or n==b for n,a,b in zip(p,POCKET_MIN,POCKET_MAX))}
    mouths={(x,y,3) for x,y in product(HATCH_X,(27,28))}
    assert {p for p in boundary if custom[p][0]["Name"]==WATER}==mouths
    assert {p for p in added if custom[p][1]}=={CACHE}
    assert custom[CACHE][1]["LootTable"]=="riftbound:chests/abyss/supply"
    assert all(custom[p][0]["Name"] in (WATER,"minecraft:dark_oak_planks","minecraft:stripped_dark_oak_log","minecraft:barrel","minecraft:sea_lantern") for p in added)
    # All original oxygen stations, city/tide cells, daylight path and rewards are byte-decoded identical.
    assert not any(p[2]>=6 for p in added)
    results=[prove_paths(custom,r) for r in range(4)]
    assert all(row==results[0] for row in results)
    p=ROOT/"worldgen/template_pool/abyss/trench.json"
    d=json.loads(p.read_text())
    assert [(e["element"]["location"],e["weight"]) for e in d["elements"]]==[
        ("riftbound:abyss/trench",2),("riftbound:abyss/thermal",1)]
    with TemporaryDirectory() as tmp:
        old=abyss.ROOT
        try:
            abyss.ROOT=Path(tmp)
            abyss.generate(wreck_pocket=True).write(RID)
            abyss.trench_pool()
            fresh=abyss.ROOT/f"structures/abyss/{RID}.nbt"
            assert fresh.read_bytes()==(ROOT/f"structures/abyss/{RID}.nbt").read_bytes()
            assert (abyss.ROOT/p.relative_to(ROOT)).read_bytes()==p.read_bytes()
        finally: abyss.ROOT=old
    print(f"PASS: all {len(stock)} original authored cells intact, {len(added)} isolated flooded pocket cells, exits/return under 4 rotations: {results[0]} adjacent moves (two approaches, two returns, pass-through).")

if __name__=="__main__":checks()
