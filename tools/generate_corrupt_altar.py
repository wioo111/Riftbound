"""Historical #69 corrupted altar shell, with a reversible surface entrance."""
from collections import deque
from pathlib import Path
from argparse import ArgumentParser
from zlib import crc32
import generate_ancient as nb
from generate_shallow_prison import matches

W,L=19,23
NAME="expansion_corrupt_altar"
NAMESPACE="riftstrata:"
BIOMES=("forest","birch_forest","old_growth_birch_forest","dark_forest","taiga",
        "old_growth_pine_taiga","old_growth_spruce_taiga","snowy_taiga")
SALT=crc32(b"riftstrata:corrupt_altar")&0x7fffffff
BARREL=(3,1,18)
LADDERS=((5,6),(13,15))
FRONTS=(5,13)
def old(arm):
    a=nb.Build((W,12,L))
    a.box((0,0,0),(W-1,11,L-1),"deepslate_tiles")
    a.box((1,1,1),(17,10,21),"air")
    x=FRONTS[arm]
    a.box((x-1,1,0),(x+1,3,0),"air")
    a.box((8,1,22),(10,3,22),"air")
    a.box((2,5,4),(16,5,17),"polished_deepslate")
    for x,z in LADDERS:
        a.put(x,5,z,"air")
        for y in range(1,7):
            a.put(x+1,y,z,"cobbled_deepslate")
            a.put(x,y,z,"ladder",{"facing":"west","waterlogged":"false"})
    a.put(9,6,10,"crying_obsidian")
    for x in (6,12):a.put(x,6,10,"redstone_torch",{"lit":"true"})
    a.put(*BARREL,"barrel",{"facing":"up","open":"false"},
          {"id":nb.T("minecraft:barrel"),"LootTable":nb.T("minecraft:chests/ruined_portal")})
    return a

def add_side_shrine(a):
    # Optional alcove on the lower deck, beyond the ritual and crypt bypass.
    cells = {(x,y,19): ("chiseled_deepslate", {}) for x in (13,15) for y in (1,2)}
    cells.update({(x,3,19): ("deepslate_bricks", {}) for x in (13,14,15)})
    cells[(14,1,19)] = ("redstone_lamp", {"lit":"false"})
    cells[(14,1,20)] = ("lever", {"face":"wall","facing":"south","powered":"false"})
    for pos,(name,props) in cells.items():
        assert a.blocks[pos] == ("air", (), None), pos
        a.put(*pos,name,props)

def upgrade(arm):
    a=old(arm); x=FRONTS[arm]; a.size=(W,17,L)
    a.box((x-1,1,0),(x+1,3,0),"deepslate_tiles")
    a.box((8,1,22),(10,3,22),"deepslate_tiles")
    a.put(x,13,0,"polished_deepslate")
    for y in (14,15,16):a.put(x,y,0,"air")
    for z in range(1,9):
        y=14-z
        a.put(x,y,z,"deepslate_brick_stairs",{"facing":"north","half":"bottom","shape":"straight","waterlogged":"false"})
        # Brace the treads; the one crossing an original ladder uses its existing side column.
        if arm==0 and z==6:
            a.put(x+1,y-1,z,"cobbled_deepslate")
            a.put(x+1,y,z,"deepslate_bricks")
        else:
            a.put(x,y-1,z,"deepslate_tiles")
        for yy in range(y+1,y+4):a.put(x,yy,z,"air")
    # Two routes into the crypt; the iron gate is optional.
    for xx in range(1,8):
        if xx!=4:a.box((xx,1,16),(xx,3,16),"chiseled_deepslate")
    for z in range(17,22):
        if z!=19:a.box((7,1,z),(7,3,z),"deepslate_bricks")
    for y,half in ((1,"lower"),(2,"upper")):
        a.put(4,y,16,"iron_door",{"half":half,"facing":"north","hinge":"left","open":"false","powered":"false"})
    a.put(4,1,15,"stone_button",{"face":"floor","facing":"north","powered":"false"})
    # Different legibility cues in the two intact rooms; no novel material or loot.
    for xx,zz in (((8,12),(10,12)) if arm==0 else ((7,9),(11,9))):
        a.put(xx,6,zz,"soul_wall_torch",{"facing":"north"})
        a.put(xx,6,zz+1,"deepslate_bricks")
    add_side_shrine(a)
    from generate_dungeon_room_variants import apply_build_room
    apply_build_room(NAME,arm,a)
    return a

def verify(a,arm):
    def cell(x,y,z):return a.blocks.get((x,y,z),("outside",))[0]
    x=FRONTS[arm]
    assert cell(x,13,0)=="polished_deepslate"
    for z in range(1,9):
        y=14-z
        assert cell(x,y,z)=="deepslate_brick_stairs"
        if arm==0 and z==6:
            assert cell(x+1,y-1,z)=="cobbled_deepslate" and cell(x+1,y,z)=="deepslate_bricks"
            assert cell(x,y-1,z)=="air"
        else:
            assert cell(x,y-1,z)=="deepslate_tiles"
        assert all(cell(x,d,z)=="air" for d in range(y+1,y+4))
    assert cell(x,5,9)=="polished_deepslate" and cell(x,6,9)=="air"
    assert all(cell(xx,y,z)=="deepslate_tiles" for z,cols in ((0,range(x-1,x+2)),(22,range(8,11))) for xx in cols for y in (1,2,3))
    assert all(cell(xx,y,z)=="ladder" and cell(xx+1,y,z)=="cobbled_deepslate" for xx,z in LADDERS for y in range(1,7))
    # Upper deck from landing to either ladder; lower deck to both exit ladders, door and bypass.
    def reachable(start,y):
        floor_solid={"polished_deepslate","deepslate_tiles","deepslate_brick_stairs"}
        free={"air","stone_button","ladder","redstone_torch","soul_wall_torch"}
        todo=deque([start]);seen={start}
        while todo:
            a,b=todo.popleft()
            for u,v in ((a-1,b),(a+1,b),(a,b-1),(a,b+1)):
                if (u,v) not in seen and all(cell(u,yy,v) in free for yy in (y,y+1)) and (
                    cell(u,y-1,v) in floor_solid or cell(u,y,v)=="ladder"):
                    seen.add((u,v));todo.append((u,v))
        return seen
    hi=reachable((x,9),6); lo=reachable(LADDERS[0],1)
    assert set(LADDERS)<=hi and {(4,15),(7,19),(3,17),LADDERS[1]}<=lo and (4,16) not in lo
    assert {(13,20),(15,20),(14,21),(7,19)} <= lo
    assert cell(14,1,19) == "redstone_lamp" and cell(14,1,20) == "lever"
    assert a.blocks[BARREL][2]["LootTable"]==nb.T("minecraft:chests/ruined_portal")
    assert all(0<=xx<W and 0<=y<17 and 0<=z<L for xx,y,z in a.blocks)
    print(f"arm={arm} upper={len(hi)} lower={len(lo)} closed-gate independent routes, original barrel")
def plan():
    for arm in range(2):
        a=upgrade(arm);verify(a,arm)
        name=f"{NAME}_{arm}";a.write(name)
        key=NAMESPACE+"ancient/"+name
        nb.j("worldgen/template_pool/ancient/"+name+".json",{"name":key,"fallback":"minecraft:empty","elements":[{"weight":1,"element":{
            "element_type":"minecraft:single_pool_element","location":key,"processors":"minecraft:empty","projection":"rigid"}}]})
    nb.j("tags/worldgen/biome/has_structure/"+NAME+".json",{"replace":False,"values":["minecraft:"+x for x in BIOMES]})
    nb.j("worldgen/structure/"+NAME+".json",{"type":NAMESPACE+"surface_corrupt_altar","biomes":"#"+NAMESPACE+"has_structure/"+NAME,
        "step":"surface_structures","terrain_adaptation":"none","spawn_overrides":{},
        "west_pool":NAMESPACE+"ancient/"+NAME+"_0","east_pool":NAMESPACE+"ancient/"+NAME+"_1"})
    nb.j("worldgen/structure_set/"+NAME+".json",{"structures":[{"structure":NAMESPACE+NAME,"weight":1}],"placement":{
        "type":"minecraft:random_spread","spacing":46,"separation":23,"salt":SALT,
        "exclusion_zone":{"other_set":NAMESPACE+"corruption_rift","chunk_count":8}}})

if __name__=="__main__":
    if not __debug__:raise SystemExit("Altar verification requires assertions")
    cli=ArgumentParser();cli.add_argument("--write",action="store_true");args=cli.parse_args()
    for arm in range(2):
        pre={};nb._pending=pre
        try:old(arm).write(f"{NAME}_{arm}")
        finally:nb._pending=None
        exact=Path(__file__).resolve().parents[1]/"historic"/f"{NAME}_{arm}.nbt"
        if exact.exists():assert len(pre)==1 and matches(exact,exact.read_bytes(),next(iter(pre.values()))),arm
    pending={};nb._pending=pending
    try:plan()
    finally:nb._pending=None
    assert len(pending)==7
    for f,v in pending.items():
        dest=nb.ROOT/f
        try:
            same=dest.is_file() and matches(dest,dest.read_bytes(),v)
        except (ValueError,OSError,EOFError):
            same=False
        if not same and args.write:nb.write(f,v)
        elif not same:raise SystemExit(f"asset mismatch: {f}")
    print("PASS seven scoped assets; salt",SALT)
