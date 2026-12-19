"""Source/geometry QA for #66; no Minecraft launch or altered saved world."""
from collections import deque
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from abandoned_farm import Farm, ROOT, KEY, write

build=Farm(); b={p:s[0] for p,(s,e) in build.blocks.items()}
ground=b.get
def clear(p):
    return ground(p) in (None,"minecraft:air")

def supported(p):
    x,y,z=p
    return not clear((x,y-1,z)) and ground((x,y-1,z))!="minecraft:water"

for x in (7,8,9):
    for z in range(19):
        assert supported((x,2,z)) and clear((x,2,z)) and clear((x,3,z))
assert all(s!="minecraft:jigsaw" for s in b.values())

# Both repair cells are empty before the player's refill. Existing well is the only prefilled water.
targets=((4,1,9),(12,1,9))
assert [p for p,s in b.items() if s=="minecraft:water"]==[(12,1,3)]
assert all(clear(p) for p in targets)
for x,y,z in ((12,1,3),*targets):
    assert not clear((x,y-1,z))
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        assert not clear((x+dx,y,z+dz))
    if (x,y,z) in targets:
        assert all(max(abs(px-x),abs(pz-z))<=4 for px in range(x-2,x+3) for pz in range(5,14))
assert sum(ground((x,1,z)) in {"minecraft:dirt","minecraft:farmland"}
           for cx in (4,12) for x in range(cx-2,cx+3) for z in range(5,14))>=80

# Traverse to each basin from both ends along actual template geometry without stepping in a water cell.
def walk(x,z):
    return 0<=x<=16 and 0<=z<=18 and supported((x,2,z)) and clear((x,2,z)) and clear((x,3,z))
for entry in ((8,0),(8,18)):
    q=deque([entry]); seen={entry}
    while q:
        x,z=q.popleft()
        for v in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if v not in seen and walk(*v):
                seen.add(v);q.append(v)
    for x,_,z in (*targets,(12,1,3)):
        assert any(p in seen for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)))
    assert (8,18 if entry[1]==0 else 0) in seen
with TemporaryDirectory() as temp:
    temp=Path(temp)
    write(temp)
    for p in temp.rglob("*"):
        if p.is_file():
            assert p.read_bytes()==(ROOT/p.relative_to(temp)).read_bytes(),p
    configured=json.loads((temp/"worldgen/structure/facility/abandoned_farm.json").read_text())
    sets=json.loads((temp/"worldgen/structure_set/abandoned_farm.json").read_text())
    assert configured["start_pool"]==KEY==sets["structures"][0]["structure"]
java=ROOT.parents[2]/"java/dev/riftbound/world/facilities/AbandonedFarmStructure.java"
src=java.read_text()
assert "Optional.empty(), 1, start" in src and "pieces.size() != 1" in src
assert "getBaseColumn" in src and "getChunkNow" not in src and "getChunk(" not in src
print("PASS abandoned farm: 3×19 open main path, both entrances reach both empty basins and well, sealed water at all 3 sites, >=80 irrigable blocks, connector-free positive-depth root, deterministic NBT/data.")
