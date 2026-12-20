"""Verify an exact narrow lighthouse template and its unchanged world safety policy."""
from collections import deque
from hashlib import sha256
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory

from coastal_lighthouse import LAMPS, ROOT, SOCKET
from coastal_lighthouse_narrow import KEY, SIZE, project, tower, write

X,Y,Z=SIZE
assert (X,Y,Z)==(11,21,15)
blocks=tower().blocks
states={p:state for p,(state,_) in blocks.items()}
AIR=(None,"minecraft:air")
def get(p):
    return states.get(p,(None,()))[0]
def walk(start,y):
    def step(p):
        x,z=p
        return (0<=x<X and 0<=z<Z and
                get((x,y-1,z)) not in AIR+("minecraft:ladder",) and
                get((x,y,z)) in AIR and get((x,y+1,z)) in AIR)
    assert step(start), (start,y)
    queue=deque([start]); seen={start}
    while queue:
        x,z=queue.popleft()
        for p in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if p not in seen and step(p):
                seen.add(p);queue.append(p)
    return seen
assert all(0<=x<X and 0<=y<Y and 0<=z<Z for x,y,z in states)
assert sum(y==0 for x,y,z in states)==X*Z
for z in (0,Z-1):
    for x in (X//2-1,X//2):
        seen=walk((x,z),2)
        assert (3,6) in seen and (x,Z-1-z) in seen
for y in range(2,16):
    assert states[2,y,6]==("minecraft:ladder",(("facing","east"),("waterlogged","false")))
    assert get((1,y,6)) not in AIR
assert get((2,16,6)) in AIR and get((2,17,6)) in AIR
assert (5,8) in walk((3,6),16)
socket=project(SOCKET)
lamps={project(p) for p in LAMPS}
assert get(socket)=="minecraft:air" and get((5,15,7))=="minecraft:cut_copper"
assert {p for p in states if get(p)=="minecraft:redstone_lamp"}==lamps
assert all(sum(abs(a-b) for a,b in zip(s,socket))==1 for s in lamps)
assert all(states[p]==("minecraft:redstone_lamp",(("lit","false"),)) for p in lamps)
assert all(get(p) not in {"minecraft:jigsaw","minecraft:redstone_block","minecraft:water"} for p in states)
for source,direction in [((4,16,7),(-1,0)),((6,16,7),(1,0)),((5,16,6),(0,-1))]:
    x,y,z=source;dx,dz=direction
    assert all(get((x+i*dx,y,z+i*dz)) in AIR for i in (1,2,3))

raw_old=ROOT/"structures/facility/coastal_lighthouse.nbt"
assert sha256(raw_old.read_bytes()).hexdigest()=="92de48388141748cc4314e0039b6c26114fdc624a67632cda24f47f457376d78"
with TemporaryDirectory() as a, TemporaryDirectory() as b:
    a,b=Path(a),Path(b);write(a);write(b)
    for p in a.rglob("*"):
        if not p.is_file():
            continue
        rel=p.relative_to(a)
        c=p.read_bytes()
        assert c==(b/rel).read_bytes(),rel
        d=(ROOT/rel).read_bytes()
        assert (gzip.decompress(c)==gzip.decompress(d) if p.suffix==".nbt" else c==d),rel
    set_data=json.loads((a/"worldgen/structure_set/coastal_lighthouse.json").read_text())
    assert set_data["placement"]=={"type":"minecraft:random_spread","spacing":31,"separation":13,"salt":116660167,"exclusion_zone":{"other_set":"minecraft:ocean_monuments","chunk_count":7}}
    host_json=json.loads((a/"tags/worldgen/biome/has_structure/facility/coastal_lighthouse.json").read_text())
    assert set(host_json["values"])=={"minecraft:beach","minecraft:snowy_beach","minecraft:stony_shore"}
    pool=json.loads((a/"worldgen/template_pool/facility/coastal_lighthouse.json").read_text())
    assert pool["elements"][0]["element"]["location"]==KEY
java=(ROOT.parents[2]/"java/dev/riftstrata/world/facilities/CoastalLighthouseStructure.java").read_text()
for rule in ("WIDTH=11, DEPTH=15, OCEAN_INSET=5","new int[]{1, WIDTH/2, WIDTH-2}",
             "new int[]{1, DEPTH/2, DEPTH-2}","new int[]{WIDTH/2-1, WIDTH/2}",
             "oceanSide(c, root, -OCEAN_INSET, sea) && approachable(c, root, DEPTH, DEPTH+1, y+1)",
             "oceanSide(c, root, DEPTH-1+OCEAN_INSET, sea) && approachable(c, root, -1, -2, y+1)",
             "&& column.getBlock(sea-2).getFluidState().is(FluidTags.WATER)","wet>=2",
             "if (!foundationColumn(column(c,world(root,x,0,z)),y)) return Optional.empty()",
             "if (!biome.is(BiomeTags.IS_OCEAN)) continue;", "if (!north && !south) return Optional.empty()"):
    assert rule in java, rule
assert "getChunk(" not in java and "getBaseColumn(" in java
print("PASS: 165 floor blocks, four entrance lane traversals, roof path, 14 supported rungs, three native lamps, original wide template sealed, two deterministic generations.")

