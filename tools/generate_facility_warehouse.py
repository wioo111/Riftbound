"""Original vanilla #66 warehouse branch: repair one missing hopper between two barrels."""
import base64
import gzip
import io
import sys
from collections import deque

import generate_ancient as n

SIZE=(9,6,11)
INPUT=(2,2,5)
MISSING=(4,1,5)
OUTPUT=(5,1,5)
H1=(2,1,5)
H2=(3,1,5)

def room():
    a=n.Build(SIZE)
    a.room((0,0,0),(8,5,10))
    # Two ordinary three-wide gallery mouths; no doors to operate or face-linked triggers.
    for z in (0,10):
        a.box((3,1,z),(5,3,z),"air")
    # A single conspicuous damaged plate marks the missing hopper under the ordinary line.
    a.put(4,0,5,"yellow_terracotta")
    a.put(2,0,5,"chiseled_deepslate")
    a.put(5,0,5,"chiseled_deepslate")
    barrel={"facing":"up","open":"false"}
    hopper={"facing":"east","enabled":"true"}
    a.put(*INPUT,"barrel",barrel)
    a.put(*OUTPUT,"barrel",barrel)
    a.put(*H1,"hopper",hopper)
    a.put(*H2,"hopper",hopper)
    # Both barrels and all hoppers begin empty. Existing mechanics govern actual items and persistence.
    a.sign(2,1,3,["IN / 放这里","Vanilla hopper line","空桶，放入材料"])
    a.sign(4,1,3,["Repair / 修复","Place hopper here","对出料桶放漏斗"])
    a.sign(6,1,3,["OUT / 取这里","Not a sorter","不分拣，不限材料"])
    for pos in ((1,3,2),(7,3,2),(1,3,8),(7,3,8)):
        a.put(*pos,"ochre_froglight")
    return a

def verify(a):
    assert a.size==SIZE
    def state(p): return a.blocks.get(p,("air",(),None))[0]
    def free(x,z):
        return 0<=x<SIZE[0] and 0<=z<SIZE[2] and all(
            state((x,y,z)) in {"air","spruce_sign"} for y in (1,2))
    assert state(INPUT)==state(OUTPUT)=="barrel" and state(MISSING)=="air"
    assert state((4,0,5))=="yellow_terracotta"
    assert {p for p,s in a.blocks.items() if s[0]=="hopper"}=={H1,H2}
    assert all(dict(a.blocks[p][1])=={"facing":"east","enabled":"true"} for p in (H1,H2))
    assert all(a.blocks[p][2] is None for p in (INPUT,OUTPUT,H1,H2))
    wiring={INPUT:H1,H1:H2,H2:MISSING}
    def route(w):
        p=INPUT
        for _ in range(5):
            if p not in w: return p
            p=w[p]
        raise AssertionError("unexpected routing loop")
    assert route(wiring)==MISSING and route(wiring|{MISSING:OUTPUT})==OUTPUT
    # Both barrels and the placeable gap are reachable from the same dry passage.
    seen={(4,0)}
    queue=deque(seen)
    while queue:
        x,z=queue.popleft()
        for q in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if q not in seen and free(*q):
                seen.add(q);queue.append(q)
    assert {(4,10),(2,4),(4,4),(5,4),(2,6),(4,6),(5,6)}<=seen
    assert not any(a.blocks[p][0] in {"spawner","jigsaw","command_block"} for p in a.blocks)

def raw(a):
    out=io.BytesIO()
    with gzip.GzipFile(fileobj=out,mode="wb",mtime=0) as f:
        f.write(b"\x0a\x00\x00"+n.value(10,a.to_data()))
    return out.getvalue()

def main():
    a=room();verify(a);data=raw(a)
    assert raw(room())==data
    if "--base64" in sys.argv:
        print(base64.b64encode(data).decode())
    elif "--check" in sys.argv:
        print("PASS: empty vanilla barrels, broken/repaired directional graph, both clear room exits; repeated NBT bytes match.")
    else:
        n.write("structures/ancient/facility_warehouse_repair.nbt",data)

if __name__=="__main__":
    main()
