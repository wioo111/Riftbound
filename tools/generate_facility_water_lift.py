"""Vanilla #66 local water lift assembly. No world registrations or root templates."""
import base64
import gzip
import io
import sys
from pathlib import Path

import generate_ancient as n

SIZE=(9,12,9)
WATER={(4,y,4) for y in range(2,10)}
BASE=(4,1,4)
ACCESS=(4,2,3)

def lift(*, live_signs=False):
    a=n.Build(SIZE)
    a.room((0,0,0),(8,11,8))
    # Vertical tank, opaque sill and glazed structure walls. Leave the top one block open
    # inside the same column for surfacing, and a separate safe dry ladder beside it.
    for y in range(1,11):
        for x,z in ((3,4),(5,4),(4,5),(4,3)):
            a.put(x,y,z,"glass" if y>=2 else "deepslate_tiles")
    for y in range(2,10):
        a.put(4,y,4,"water",{"level":"0"})
    a.put(*BASE,"cracked_deepslate_bricks")
    a.put(4,10,4,"air")
    # Use vanilla signs as thin, noncolliding flood-stops held by the western post.
    for y in (2,3,9,10):
        a.put(3,y,3,"deepslate_bricks")
        a.put(4,y,3,"warped_wall_sign",{"facing":"east","waterlogged":"false"})
    # One step up from the lower threshold; the old floor at y0 stops transient drainage
    # while the visible cracked replacement cell at y1 is removed.
    a.put(4,1,2,"deepslate_tiles")
    a.box((3,1,0),(5,3,0),"air")
    for x in range(1,9):
        for z in (1,2):
            a.put(x,8,z,"deepslate_tiles")
    a.put(4,8,3,"deepslate_tiles")
    a.box((8,9,1),(8,10,2),"air")
    for y in range(1,11):
        a.put(1,y,5,"ladder",{"facing":"east","waterlogged":"false"})
    for z in range(2,5):
        a.put(1,8,z,"deepslate_tiles")
    a.sign(2,1,2,["Water lift / 水梯",("Use soul sand" if live_signs else "Replace cracked base"),"底座换灵魂沙","Ladder / 梯可绕行"])
    a.sign(6,9,2,["Lift / 水梯",("Ladder / 下行" if live_signs else "Ladder down / 下行")])
    for p in ((2,3,1),(6,3,1),(7,10,1)):
        a.put(*p,"ochre_froglight")
    return a

def verify(a):
    def block(p):
        return a.blocks.get(p,("",None,None))[0]
    def okay_floor(p):
        return block(p) in {"deepslate_bricks","deepslate_tiles","cracked_deepslate_bricks"}
    assert a.size==SIZE and block(BASE)=="cracked_deepslate_bricks"
    assert {p for p,s in a.blocks.items() if s[0]=="water"}==WATER
    assert all(dict(a.blocks[p][1])=={"level":"0"} for p in WATER)
    assert block((4,10,4))=="air" and okay_floor((4,0,4))
    assert block((4,1,2))=="deepslate_tiles"
    for y in (2,3,9,10):
        p=(4,y,3)
        assert block(p)=="warped_wall_sign" and okay_floor((3,y,3))
        assert dict(a.blocks[p][1])=={"facing":"east","waterlogged":"false"}
    # All possible vanilla outward/downward flow contacts, including a temporary empty base.
    columns=WATER|{BASE}
    boundary=set()
    for x,y,z in columns:
        for a1,b1,c1 in ((1,0,0),(-1,0,0),(0,-1,0),(0,0,1),(0,0,-1)):
            p=(x+a1,y+b1,z+c1)
            if p not in columns: boundary.add(p)
    assert all(okay_floor(p) or block(p) in {"glass","warped_wall_sign"} for p in boundary)
    assert all(block((1,y,5))=="ladder" and okay_floor((0,y,5)) for y in range(1,11))
    for z in range(2,5):
        assert block((1,9,z))=="air" and block((1,10,z))=="air" and okay_floor((1,8,z))
    assert all(block((x,9,2)) in {"air","spruce_sign"} and block((x,10,2))=="air"
               and okay_floor((x,8,2)) for x in range(1,9))
    assert all(block((4,1,z)) in {"air","deepslate_tiles"} for z in (0,1,2,3))
    assert not any(s[0]=="jigsaw" or (s[0] in {"command_block","spawner"} and s[2])
                   for s in a.blocks.values())
    return len(boundary)

def raw_nbt(a):
    out=io.BytesIO()
    with gzip.GzipFile(fileobj=out,mode="wb",mtime=0) as f:
        f.write(b"\x0a\x00\x00"+n.value(10,a.to_data()))
    return out.getvalue()

def main():
    a=lift()
    wall=verify(a)
    data=raw_nbt(a)
    assert raw_nbt(lift())==data
    if "--base64" in sys.argv:
        print(base64.b64encode(data).decode())
    elif "--check" in sys.argv:
        print(f"PASS: 8 level-0 sources, {wall} protected neighbors, replaceable sealed base, dry ladder and upper path.")
    else:
        n.write("structures/ancient/facility_water_lift.nbt",data)

if __name__=="__main__":
    main()
