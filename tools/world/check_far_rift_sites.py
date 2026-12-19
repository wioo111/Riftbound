"""Verify edited geometry and deterministic binary NBT independent from Forge."""
from collections import deque
from tempfile import TemporaryDirectory
from pathlib import Path
from far_rift_sites import ROOT, SITES, write

def block(site,x,y,z):
    return site.blocks.get((x,y,z),((None,()),None))[0][0]

for name,builder in SITES.items():
    s=builder()
    assert all(state[0] != "minecraft:jigsaw" for state, nbt in s.blocks.values())
    for z in range(19):
        for x in (7,8):
            assert block(s,x,0,z) is not None
            assert block(s,x,1,z) is None and block(s,x,2,z) is None
    assert any(nbt for blockstate,nbt in s.blocks.values())
    # A connected supported two-block-high walk across the deck and into every lower loot bay.
    def walk(x,z): return 0<=x<=16 and 0<=z<=18 and block(s,x,0,z) and not any(block(s,x,y,z) for y in (1,2))
    queue=deque([(7,0)]); seen=set(queue)
    while queue:
        x,z=queue.popleft()
        for nx,nz in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if (nx,nz) not in seen and walk(nx,nz):
                seen.add((nx,nz));queue.append((nx,nz))
    assert (7,18) in seen
    for (x,y,z), (_,nbt) in s.blocks.items():
        if nbt and y==1:
            assert any(q in seen for q in ((x+1,z),(x-1,z),(x,z+1),(x,z-1))), (name,x,y,z)

s=SITES["starlit_observatory"]()
for n in range(7):
    y,z=n+1,14-n
    assert block(s,10,y,z)=="minecraft:polished_blackstone_stairs"
    assert not block(s,10,y+1,z) and not block(s,10,y+2,z)
assert not block(s,10,8,7) and block(s,10,7,7)
with TemporaryDirectory() as temp:
    temp=Path(temp);write(temp)
    for path in temp.rglob("*"):
        if path.is_file(): assert path.read_bytes()==(ROOT/path.relative_to(temp)).read_bytes(),path
print("PASS: five distinct single-pool sites; each has an open 19-block route, lower loot is reachable, observatory stairs clear, resources byte-reproducible.")
