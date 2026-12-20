"""Standalone template checks: both arrivals, supported ladder, socket and vanilla root."""
from collections import deque
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from coastal_lighthouse import LAMPS, ROOT, SOCKET, Tower
from coastal_lighthouse_narrow import write

tower=Tower()
blocks={p:s for p,(s,e) in tower.blocks.items()}
AIR=(None,"minecraft:air")
def block(p):
    return blocks.get(p,(None,()))[0]
def step(x,y,z):
    return (0<=x<=16 and 0<=z<=18
            and block((x,y-1,z)) not in (None,"minecraft:air","minecraft:ladder")
            and block((x,y,z)) in AIR and block((x,y+1,z)) in AIR)
def walk(start,y):
    queue=deque([start]); seen={start}
    while queue:
        x,z=queue.popleft()
        for p in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if p not in seen and step(p[0],y,p[1]):
                seen.add(p);queue.append(p)
    return seen

for z in (0,18):
    seen=walk((8,z),2)
    assert (8,18-z) in seen and (6,8) in seen
for y in range(2,16):
    assert blocks[5,y,8]==("minecraft:ladder",(("facing","east"),("waterlogged","false")))
    assert block((4,y,8)) not in AIR
assert block((5,16,8)) in AIR and block((5,17,8)) in AIR
assert (8,10) in walk((6,8),16)
assert block(SOCKET)=="minecraft:air" and block((8,15,9))=="minecraft:cut_copper"
assert {p for p,s in blocks.items() if s[0]=="minecraft:redstone_lamp"}==LAMPS
assert all(sum(abs(a-b) for a,b in zip(p,SOCKET))==1 for p in LAMPS)
for p in LAMPS:
    assert blocks[p]==("minecraft:redstone_lamp",(("lit","false"),))
assert all(s[0] not in {"minecraft:jigsaw","minecraft:redstone_block","minecraft:water"} for s in blocks.values())
# West/east/north lamp-facing cells have an unoccluded horizontal air aperture to their roof edges.
for source,direction in [((7,16,9),(-1,0)),((9,16,9),(1,0)),((8,16,8),(0,-1))]:
    x,y,z=source;dx,dz=direction
    assert all(block((x+i*dx,y,z+i*dz)) in AIR for i in (1,2,3))
with TemporaryDirectory() as temp:
    temp=Path(temp);write(temp)
    for path in temp.rglob("*"):
        if path.is_file():
            generated=path.read_bytes()
            committed=(ROOT/path.relative_to(temp)).read_bytes()
            # gzip headers and compressed bytes can differ across zlib implementations.
            if path.suffix=='.nbt':
                assert gzip.decompress(generated)==gzip.decompress(committed), path
            else:
                assert generated==committed, path
    sets=json.loads((temp/"worldgen/structure_set/coastal_lighthouse.json").read_text())
    assert sets["placement"]["exclusion_zone"]=={"other_set":"minecraft:ocean_monuments","chunk_count":7}
    host=json.loads((temp/"tags/worldgen/biome/has_structure/facility/coastal_lighthouse.json").read_text())
    assert set(host["values"])=={"minecraft:beach","minecraft:snowy_beach","minecraft:stony_shore"}
java=ROOT.parents[2]/"java/dev/riftstrata/world/facilities/CoastalLighthouseStructure.java"
src=java.read_text()
assert "Optional.empty(), 1, start" in src and "pieces.size() != 1" in src
assert "getBaseColumn" in src and "getChunk(" not in src and "BiomeTags.IS_OCEAN" in src
print("PASS coastal lighthouse: two ground entrances, 14 supported ladder rungs, open repair route, three initially dark directly adjacent lamps, ocean/monument guards and deterministic NBT.")
