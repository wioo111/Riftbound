"""Abyss static checks; optionally inspect a naturally saved production Forge structure start."""
import argparse
from collections import deque
import gzip
import hashlib
import io
import json
from pathlib import Path
import struct
import sys
import tempfile
import zlib

import abyss
from exploration_reward_loot import with_bonus, PREFIX

SWIM = {"air","water","bubble_column","kelp","kelp_plant","spruce_sign"}
DIR = [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]
POS = [(4,47,14)]+[(x,y+2,z) for x,y,z in abyss.BELLS]

def check_geometry(thermal):
    model=abyss.generate(thermal)
    def cell(x,y,z):
        if not (0<=x<31 and 0<=z<29 and 0<=y<51):return "barrier"
        record=model.blocks.get((x,y,z))
        if record:return record[0][0].split(":")[1]
        # Conservative constructed high seabed, not sampled terrain or a runtime water simulation.
        return "water" if 31<=y<=47 else "stone"
    def route(a,b):
        q=deque([(a,0)]);seen={a}
        while q:
            p,n=q.popleft()
            if p==b:return n
            for v in DIR:
                t=tuple(i+j for i,j in zip(p,v))
                if t not in seen and cell(*t) in SWIM:
                    seen.add(t);q.append((t,n+1))
        raise AssertionError(f"No route {a}->{b}")
    for i,(x,y,z) in enumerate(abyss.BELLS):
        w=3 if i<3 else 4
        assert all(cell(x,yy,z) in ({"water"} if yy<=y+1 else {"air"}) for yy in range(y,y+5))
        assert cell(x,y+5,z)=="prismarine_bricks"
        for yy in (y+2,y+3,y+4):
            for delta in range(-w,w+1):
                assert cell(x-w,yy,z+delta) not in SWIM
                assert cell(x+w,yy,z+delta) not in SWIM
                assert cell(x+delta,yy,z-w) not in SWIM
                assert cell(x+delta,yy,z+w) not in SWIM
    for idx,(x,y,z) in enumerate(abyss.BELLS):
        sx=x+(idx<3)
        assert cell(sx,y+2,z+1)==cell(sx,y+3,z+1)=="air"
        assert cell(sx,y+1,z+1)=="smooth_stone"
        assert cell(x-2,y,z)==cell(x-2,y,z-1)==abyss.RETURN_LAMP
        assert cell(x+2,y,z)==cell(x+2,y,z-1)==abyss.LANTERN
        assert route((x,y,z),(sx,y+2,z+1))<=4
    x,y,z=abyss.LIFT
    assert cell(x,y,z)=="soul_sand"
    assert all(cell(x,yy,z)=="bubble_column" and cell(x,yy,z+1)=="water" for yy in range(y+1,48))
    assert cell(x,48,z)=="water"
    assert route((x,47,z),POS[1])<=24
    x,y,z=abyss.TIDE_CORE
    assert model.blocks[(x,y,z)][0]==abyss.state("conduit",waterlogged="true")
    assert all(cell(x+dx,y+dy,z+dz)=="water" for dx in (-1,0,1) for dy in (-1,0,1)
               for dz in (-1,0,1) if (dx,dy,dz)!=(0,0,0))
    valid={"prismarine","prismarine_bricks","sea_lantern","dark_prismarine"}
    # Every outer-frame position in the three perpendicular vanilla squares.
    frame_set={(x+dx,y+dy,z+dz) for dx in range(-2,3) for dy in range(-2,3) for dz in range(-2,3)
               if max(abs(dx),abs(dy),abs(dz))==2 and (dx==0 or dy==0 or dz==0)}
    supports={p for p in frame_set if cell(*p) in valid}
    expected={(x+dx,y,z+dz) for dx in range(-2,3) for dz in range(-2,3)
              if max(abs(dx),abs(dz))==2} - {abyss.TIDE_GAP}
    assert supports==expected and cell(*abyss.TIDE_GAP)=="water",(supports-expected,expected-supports)
    paths=[route(a,b) for a,b in zip(POS,POS[1:])]
    assert all(0<n<=31 for n in paths), paths
    assert [route(b,a) for a,b in zip(POS,POS[1:])]==paths
    assert route(POS[2],(13,26,7)) <=18 # through the open wreck break, from bell 02
    assert route(POS[4],(26,6,14))<=12 # street and service room are open from below
    assert cell(25,13,17)=="air" and cell(26,13,17)=="redstone_lamp"
    assert cell(24,13,17)=="redstone_wire" and cell(23,13,16)=="lever"
    assert cell(24,13,16)=="chest"
    if thermal:
        assert route((26,6,14),(26,6,23))<=14
        assert cell(23,7,24)=="bubble_column"
        assert cell(*abyss.THERMAL_CACHE)=="chest"
    else:
        assert cell(*abyss.THERMAL_CACHE)!="chest"
    return paths

def nbt_lite(raw):
    f=io.BytesIO(raw)
    def readnum(fmt):
        return struct.unpack(fmt,f.read(struct.calcsize(fmt)))[0]
    def string():
        return f.read(readnum(">H")).decode("utf-8")
    def payload(t):
        if t in (1,2,3,4,5,6):return readnum({1:">b",2:">h",3:">i",4:">q",5:">f",6:">d"}[t])
        if t==8:return string()
        if t==9:
            el=readnum(">B");n=readnum(">i")
            if n<0:raise ValueError("Negative NBT array")
            return [payload(el) for _ in range(n)]
        if t==10:
            out={};k=readnum(">B")
            while k:
                name=string()
                out[name]=payload(k);k=readnum(">B")
            return out
        if t in (7,11,12):
            n=readnum(">i"); b=f.read(n*{7:1,11:4,12:8}[t])
            if t==7:return b
            return list(struct.unpack(f">{n}"+{11:"i",12:"q"}[t],b))
        raise ValueError(f"NBT type {t}")
    actual=readnum(">B");string()
    return payload(actual)

def static():
    def data(rel):
        return json.loads((abyss.ROOT/rel).read_text(encoding="utf-8"))
    st=data("worldgen/structure_set/abyss_trench.json")["placement"]
    assert (st["spacing"],st["separation"],st["salt"])==(40,15,23841063)
    assert st["exclusion_zone"]=={"other_set":"minecraft:ocean_monuments","chunk_count":7}
    tag=data("tags/worldgen/biome/has_structure/abyss_trench.json")
    assert set(tag["values"])=={"minecraft:deep_ocean","minecraft:deep_cold_ocean","minecraft:deep_lukewarm_ocean"}
    for name,thermal in (("trench",False),("thermal",True)):
        path=abyss.ROOT/f"structures/abyss/{name}.nbt"
        doc=nbt_lite(gzip.decompress(path.read_bytes()))
        model=abyss.generate(thermal)
        assert doc["size"]==list(abyss.SIZE) and doc["DataVersion"]==3465
        assert not doc["entities"]
        expected={xyz:(kind,be is not None) for xyz,(kind,be) in model.blocks.items()}
        palette=[(b["Name"],tuple(sorted(b.get("Properties",{}).items()))) for b in doc["palette"]]
        observed={tuple(b["pos"]):(palette[b["state"]],"nbt" in b) for b in doc["blocks"]}
        assert observed==expected and len(doc["blocks"])==len(expected)
        assert not any("structure_block" in kind[0] for kind,be in expected.values())
        boxes={tuple(b["pos"]):b["nbt"]["LootTable"] for b in doc["blocks"]
               if "LootTable" in b.get("nbt",{})}
        assert boxes.get((24,13,16))=="riftstrata:chests/abyss/city_v013"
        assert "riftstrata:chests/abyss/city" not in boxes.values()
        assert list(boxes.values()).count("riftstrata:chests/abyss/city_v013")==1
        print(name, len(observed), "blocks; conservative synthetic swim moves",check_geometry(thermal),
              "each way; SHA256",hashlib.sha256(path.read_bytes()).hexdigest())
    legacy_city=data("loot_tables/chests/abyss/city.json")
    canonical=json.dumps(legacy_city,sort_keys=True,separators=(",",":")).encode("utf-8")
    assert hashlib.sha256(canonical).hexdigest()=="6be13a397ddfa063dbf629f3266b64d19a5cae60958eace32cdd564da5e0e121"
    city=data("loot_tables/chests/abyss/city_v013.json")
    assert [city["pools"][0],city["pools"][2]]==legacy_city["pools"]
    assert with_bonus("abyss/city_v013",city)==city
    assert city.get("type")==legacy_city.get("type")
    assert city["pools"][0]["entries"][0]["name"]=="minecraft:redstone"
    assert all(name not in json.dumps(city) for name in ("heart_of_the_sea","command_block"))
    assert all(p["entries"][0]["name"].startswith("minecraft:") for p in city["pools"] if not p.get("name","").startswith(PREFIX))
    assert [p["entries"][0]["name"] for p in city["pools"][:2]]==["minecraft:redstone","minecraft:prismarine"]
    hot=data("loot_tables/chests/abyss/thermal.json")
    assert all(n not in json.dumps(hot) for n in ("heart_of_the_sea","command_block"))
    assert with_bonus("abyss/thermal",hot)==hot
    assert all(p["entries"][0]["name"].startswith("minecraft:") for p in hot["pools"] if not p.get("name","").startswith(PREFIX))
    print("Abyss registration, NBT, dry ledges, routes, warm return/blue descent markers, conduit geometry and original vanilla reward constraints passed.")
    print("Constructed occupancy only; fluid ticks, breath timing, runtime generation and player experience are not claimed.")

def world(dir,anchor_x,anchor_z):
    region=Path(dir)/"region"
    matches=[]
    cx,cz=anchor_x//16,anchor_z//16
    for x in range(cx-2,cx+3):
        for z in range(cz-2,cz+3):
            f=region/f"r.{x//32}.{z//32}.mca"
            if not f.is_file():continue
            i=(x%32+32*(z%32))*4
            with f.open("rb") as data:
                data.seek(i);entry=data.read(4)
                sector=int.from_bytes(entry[:3],"big")
                if not sector:continue
                data.seek(sector*4096);length,kind=struct.unpack(">IB",data.read(5)); raw=data.read(length-1)
            if kind==1: raw=gzip.decompress(raw)
            elif kind==2: raw=zlib.decompress(raw)
            elif kind!=3:continue
            chunk=nbt_lite(raw)
            st=chunk.get("structures",{}).get("starts",{}).get("riftstrata:abyss_trench")
            if st and st.get("id")!="INVALID":
                boxes=[child["BB"] for child in st.get("Children",[])]
                assert len(boxes)==1 and all(len(b)==6 for b in boxes),boxes
                assert [boxes[0][i+3]-boxes[0][i]+1 for i in range(3)]==list(abyss.SIZE),boxes
                matches.append((x,z,boxes[0]))
    if not matches:raise SystemExit("No natural Abyss structure start saved near the reported coordinates")
    for x,z,box in matches:print("Natural saved structure start at",x,z,"chunk; bounding box",box)
    return matches

if __name__=="__main__":
    a=argparse.ArgumentParser()
    a.add_argument("--world");a.add_argument("--x",type=int);a.add_argument("--z",type=int)
    p=a.parse_args()
    if p.world:
        if p.x is None or p.z is None:a.error("--world requires --x and --z")
        world(p.world,p.x,p.z)
    else:static()
