"""Exact reused observatory compass and bidirectional navigation fixture."""
from collections import deque
from pathlib import Path
from tempfile import TemporaryDirectory
from far_rift_sites import ROOT, SITES, write

tower=SITES["starlit_observatory"]()
b={p:s for p,(s,e) in tower.blocks.items()}
def dry(p):return p not in b or b[p][0] in ("minecraft:air","minecraft:spruce_sign")
def walk(p):
    x,y,z=p
    return (3<=x<=13 and 4<=z<=13 and y==8 and not dry((x,7,z))
            and dry(p) and dry((x,y+1,z)))
def reachable(start):
    assert walk(start)
    q=deque([start]); seen=set(q)
    while q:
        x,y,z=q.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1)):
            if p not in seen and walk(p):seen.add(p);q.append(p)
    return seen
set_a=reachable((10,8,7))
fixtures=((4,8,11),(8,8,11),(7,8,5))
assert set(fixtures)<=set_a
for p in fixtures: assert (10,8,7) in reachable(p)  # no holding a map, one-way opening or item requirement
assert b[8,8,12][0]=="minecraft:lodestone" and sum(s[0]=="minecraft:lodestone" for s in b.values())==1
assert all(b[x,0,1][0]=="minecraft:calcite" and b[x,0,17][0]=="minecraft:oxidized_cut_copper" for x in (7,8))
for n in range(7):
    z=14-n;y=n+1
    assert b[10,y,z][0]=="minecraft:polished_blackstone_stairs"
    assert dry((10,y+1,z)) and dry((10,y+2,z))
for z in range(19):
    for x in (7,8):
        assert not dry((x,0,z)) and dry((x,1,z)) and dry((x,2,z))
cache=tower.blocks[(4,8,12)][1]
assert cache[0]==10 and "LootTable" not in cache[1]
contents=cache[1]["Items"]
assert contents[0]==9 and {entry["id"][1] for entry in contents[1][1]}=={"minecraft:compass","minecraft:spyglass"}
assert all(entry["Count"][1]==1 for entry in contents[1][1])
with TemporaryDirectory() as temp:
    temp=Path(temp);write(temp)
    for f in temp.rglob("*"):
        if f.is_file():assert f.read_bytes()==(ROOT/f.relative_to(temp)).read_bytes()
print("PASS original observatory: 7 clear stair steps, round-trip optics/anchor/compass, one local lodestone, both ground exits and fixed vanilla stock.")
