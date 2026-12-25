"""Strict static acceptance for Ancient NBT, Jigsaw wiring and baseline routes."""
from collections import deque
from hashlib import sha256
from pathlib import Path
import gzip
import json
import os
import re
import struct
from zipfile import ZipFile
from generate_ancient import SUBFLOOR
from exploration_reward_loot import with_bonus, PREFIX
import sys

BASE = Path("src/main/resources/data/riftstrata")
BLOCKING = {"deepslate_bricks","deepslate_tiles","cobbled_deepslate","cut_copper","dispenser",
            "barrel","bookshelf","chiseled_bookshelf","iron_door","chiseled_deepslate","ochre_froglight"}
PLAYER_HEADROOM = 2

def unpack(raw):
    data = memoryview(gzip.decompress(raw))
    idx=0
    def read(fmt):
        nonlocal idx
        result=struct.unpack_from(">"+fmt,data,idx)[0]
        idx+=struct.calcsize(fmt)
        return result
    def string():
        nonlocal idx
        n=read("H")
        r=bytes(data[idx:idx+n]).decode("utf-8")
        idx+=n
        return r
    def v(t):
        if t==1: return read("b")
        if t==3: return read("i")
        if t==8: return string()
        if t==9:
            subtype=read("B")
            return [v(subtype) for _ in range(read("i"))]
        if t==10:
            out={}
            while (tag:=read("B")):
                k=string()
                assert k not in out
                out[k]=v(tag)
            return out
        raise ValueError(t)
    assert read("B")==10 and string()==""
    result=v(10)
    assert idx==len(data), "trailing bytes"
    return result

def main():
    jar=ZipFile(sys.argv[1]) if len(sys.argv)>1 else None
    count=0
    def read(x):
        nonlocal count
        payload=(BASE/x).read_bytes()
        if jar:
            assert payload==jar.read("data/riftstrata/"+x),x
        count+=1
        return payload
    def js(x):
        return json.loads(read(x+".json"))
    def template(name):
        d=unpack(read("structures/ancient/"+name+".nbt"))
        assert d["DataVersion"]==3465 and not d["entities"]
        states=d["palette"]
        assert all(p["Name"].startswith("minecraft:") for p in states)
        blocks={}
        for raw in d["blocks"]:
            x=tuple(raw["pos"])
            assert x not in blocks and all(0<=n<m for n,m in zip(x,d["size"]))
            state=states[raw["state"]]
            blocks[x]=(state["Name"].split(":",1)[1],state.get("Properties",{}),raw.get("nbt",{}))
        return d["size"],blocks
    structure=js("worldgen/structure/ancient_waystation")
    placement=js("worldgen/structure_set/ancient_waystations")["placement"]
    biomes=js("tags/worldgen/biome/has_structure/ancient_waystation")
    assert structure["type"]=="riftstrata:ancient_waystation"
    assert structure["start_pool"]=="riftstrata:ancient/start"
    assert structure["terrain_adaptation"]=="none"
    if jar:
        assert "dev/riftstrata/world/ancient/AncientWaystationStructure.class" in jar.namelist()
    assert structure["biomes"]=="#riftstrata:has_structure/ancient_waystation"
    assert not biomes["replace"] and all("ocean" not in n and "deep_dark" not in n for n in biomes["values"])
    assert (placement["spacing"],placement["separation"],placement["salt"])==(38,14,23841021)
    assert placement["exclusion_zone"]=={"other_set":"minecraft:ancient_cities","chunk_count":8}
    # Save data stores Jigsaw template resource IDs. Reusing the released ID
    # for a bigger template changes old deserialized bounding boxes even
    # without retrogen. Lock the old bytes and reference it nowhere in pools.
    legacy=read("structures/ancient/waystation.nbt")
    # Archived pre-rename compressed asset: dcc44129e32c6f4ab9c6efa62ac58e9135fe23d5651a09c66e31443e29914f8d.
    assert sha256(legacy).hexdigest()=="37f0c084be11a985636f4e3de0ab2bc3833d7fb25d3640415b59456adcd40057"
    historic = gzip.decompress(legacy)
    def nbt_string(value):
        raw=value.encode("utf-8")
        return struct.pack(">H",len(raw))+raw
    # The pinned compressed SHA protects the exact current template. An external
    # historical namespace additionally enables byte-for-byte pre-migration replay.
    old_id = os.environ.get("RIFTSTRATA_HISTORICAL_NAMESPACE")
    if old_id is not None:
        assert re.fullmatch(r"[a-z][a-z0-9_]+", old_id) and old_id != "riftstrata"
    for path, multiplicity in (
        ("ancient/exit",2),("ancient/entry",2),("ancient/works",1),("ancient/city",1),
        ("chests/ancient/supplies",1),("chests/ancient/archive",1),
    ):
        current=nbt_string("riftstrata:"+path)
        assert historic.count(current)==multiplicity,path
        if old_id is not None:
            historic=historic.replace(current,nbt_string(old_id+":"+path))
    if old_id is not None:
        assert sha256(historic).hexdigest()=="6c78b6e1210bb0aa0400fe5602a61fcaea139bca45d6017c38b867309abbb037"
    assert unpack(legacy)["size"]==[25,25,15]
    all_tables=set()
    generated={}
    for name in ("start","works","city"):
        pool=js("worldgen/template_pool/ancient/"+name)
        assert pool["fallback"]=="minecraft:empty"
        actual_locations=[v["element"]["location"] for v in pool["elements"]]
        active_templates={
            "start":{"waystation_living_railway"},
            "works":{"rail_station","mechanical_forge","cells","facility_warehouse_works"},
            "city":{"library","tomb","lower_court_cache","library_reading_nook"},
        }[name]
        assert len(actual_locations)==len(active_templates)
        assert set(actual_locations)=={"riftstrata:ancient/"+label for label in active_templates}
        # Retained legacy roots remain readable by old saves, never active in generation.
        assert not set(actual_locations)&{"riftstrata:ancient/waystation","riftstrata:ancient/waystation_railway"}
        for item in pool["elements"]:
            elem=item["element"]
            assert elem["projection"]=="rigid" and elem["processors"]=="minecraft:empty"
            label=elem["location"].split("/")[-1]
            size,blocks=template(label)
            assert size == [25,35,15] if name=="start" else all(n<=25 for n in size)
            if name!="start":
                assert sum(b[0]=="jigsaw" and b[2].get("name")=="riftstrata:ancient/entry" for b in blocks.values())==1
                assert any(b[0]=="barrel" for b in blocks.values())
            for b in blocks.values():
                if "LootTable" in b[2]:all_tables.add(b[2]["LootTable"])
            generated[label]=blocks
    assert len(generated)==9
    for t in all_tables:
        assert t.startswith("riftstrata:chests/ancient/") or t=="riftstrata:archaeology/ancient", t
        loot=js("loot_tables/"+t.split(":")[1])
        if t=="riftstrata:archaeology/ancient":
            assert loot["type"]=="minecraft:archaeology"
            assert any(f.get("function")=="riftstrata:archaeology_reward" and f.get("site")=="ancient"
                       for pool in loot["pools"] for row in pool["entries"] for f in row.get("functions",[]))
        if t.startswith("riftstrata:chests/ancient/"):
            key=t.removeprefix("riftstrata:chests/")
            assert with_bonus(key, loot)==loot, ("approved exploration pool mismatch", t)
        for pool in loot["pools"]:
            if pool.get("name","").startswith(PREFIX):
                assert t.startswith("riftstrata:chests/ancient/") and all(row.get("type")=="minecraft:item" for row in pool["entries"]), t
                continue
            for row in pool["entries"]:
                # The existing ancient tomb includes one vanilla empty result.
                if row.get("type") == "minecraft:empty":
                    assert t == "riftstrata:chests/ancient/tomb" and row == {"type": "minecraft:empty", "weight": 4}, row
                else:
                    assert row["name"].startswith("minecraft:"), row
    assert js("advancements/ancient_waystation")["criteria"]["arrival"]["conditions"]["player"]["location"]["structure"]=="riftstrata:ancient_waystation"
    actual=generated["waystation_living_railway"]
    root={(x,y-SUBFLOOR,z):v for (x,y,z),v in actual.items() if y>=SUBFLOOR}
    def mouth_reaches_ground(height, snow):
        # Conservative local collision proxy: uncaptured snow behaves as a solid
        # cube. Test two-block clearance and single-block rise/drop only.
        # Structure data takes precedence where explicitly set, including air.
        solid=BLOCKING|{"spruce_fence","ground","snow","white_wool","yellow_wool"}
        def at(x,y,z):
            if (x,y,z) in root:return root[x,y,z][0]
            ground=height(x,z)
            return "ground" if y<ground else "snow" if y==ground and snow else "air"
        def stand(x,y,z):
            return (at(x,y,z) not in solid and at(x,y+1,z) not in solid
                    and (at(x,y-1,z) in solid or at(x,y,z)=="ladder" or at(x,y-1,z)=="ladder"))
        start=(11,20,6)
        assert stand(*start)
        seen={start}; q=deque(seen)
        while q:
            x,y,z=q.popleft()
            if z<=1 or x>=17:
                return True
            points=[(x+a,y+h,z+b) for a,b in ((1,0),(-1,0),(0,1),(0,-1)) for h in (-1,0,1)]
            if at(x,y,z)=="ladder" or at(x,y-1,z)=="ladder":
                points.extend(((x,y+1,z),(x,y-1,z)))
            for n in points:
                u,v,w=n
                if n not in seen and 8<=u<=18 and 16<=v<=24 and 1<=w<=10 and stand(*n):
                    seen.add(n)
                    q.append(n)
        return False
    terrains={
      "flat":(lambda x,z:20,False),
      "opposed inclines":(lambda x,z:20+max(-3,min(3,(6-z)//2-(x-11)//2)),False),
      "snowed incline":(lambda x,z:20+max(-3,min(3,(6-z)//2-(x-11)//2)),True)}
    for name,(height,snow) in terrains.items():
        assert mouth_reaches_ground(height,snow),f"Blocked well exit on {name}"
    assert root[11,20,6][0]=="ladder"
    for x in (11,12):
        for z,y in ((0,22),(1,22),(13,17),(14,17)):
            assert root[x,y,z][0]=="air" and root[x,y+1,z][0]=="air"
            assert root[x,y-1,z][0] in {"yellow_wool", "cobbled_deepslate"}
    assert root[11,19,6][0]=="ladder" and all(root[11,y,6][0]=="ladder" for y in range(1,20))
    assert root[15,1,6][0]=="sculk_sensor"
    assert root[15,1,7][2]["Items"]==[{"Slot":0,"id":"minecraft:arrow","Count":3}]
    assert root[17,1,7][0]=="air" and root[17,0,7][0]=="cut_copper"
    assert root[18,1,7][0]=="cut_copper" and root[19,1,7][0]=="iron_door"
    assert root[17,1,6][2]["LootTable"]=="riftstrata:chests/ancient/supplies"
    assert root[22,1,7][2]["LootTable"]=="riftstrata:chests/ancient/archive"
    def walk(goal, solid):
        q=deque([(11,19,6)]); seen=set(q)
        while q:
            x,y,z=q.popleft()
            if (x,y,z)==goal:return True
            steps=[(x-1,y,z),(x+1,y,z),(x,y,z-1),(x,y,z+1)]
            if root.get((x,y,z),("",))[0]=="ladder":
                steps += [(x,y-1,z),(x,y+1,z)]
            for p in steps:
                if p not in root or p in seen or p in solid or root[p][0] in BLOCKING:continue
                a,b,c=p
                if root.get((a,b+1,c),("air",))[0] in BLOCKING:continue
                if b>1 and (a,c)!=(11,6):continue
                q.append(p)
                seen.add(p)
        return False
    # Test both walkable legs when the core iron door is locked; turn off
    # each corridor in turn, absent wings and any optional redstone.
    assert walk((22,1,6),{(19,1,z) for z in range(1,9)})
    assert walk((22,1,6),{(19,1,z) for z in range(6,14)})
    assert not walk((22,1,6),{(19,1,z) for z in range(1,14)})
    def name(x,y,z):return actual.get((x,y,z),("unwritten",))[0]
    def prop(x,y,z,key):return actual[x,y,z][1].get(key)
    assert sum(v[0]=="powered_rail" for v in actual.values())==4
    assert name(11,2,7)=="air" and name(11,2,6)=="air"
    assert name(11,1,7)==name(11,1,6)=="yellow_terracotta"
    assert all(name(x,1,7) in {"cut_copper","yellow_terracotta"} for x in range(2,23))
    assert all(prop(x,2,7,"shape")=="east_west" and name(x,3,7)=="air" for x in range(2,23) if x!=11)
    for bumper,endpoint in ((1,2),(23,22)):
        assert name(bumper,2,7)=="deepslate_bricks" and name(endpoint,2,8)=="stone_button"
        assert prop(endpoint,2,8,"face")=="floor" and prop(endpoint,2,8,"powered")=="false"
    assert all(name(x,2,6)=="redstone_torch" and prop(x,2,7,"powered")=="true" for x in (6,17))
    assert prop(2,2,7,"powered")==prop(22,2,7,"powered")=="false"
    for first,d in ((2,1),(22,-1)):
        for j in range(10):
            u,y=first+d*j,11-j
            for v in (12,13):
                assert name(u,y-1,v)=="cobbled_deepslate"
                assert all(name(u,y+h,v)=="air" for h in (0,1,2))
    assert all(name(x,2,z)==name(x,3,z)=="air" for x in range(2,23) for z in (9,10))
    assert name(15,2,3)=="sculk_sensor" and name(16,2,3)=="redstone_lamp"
    assert name(22,3,5)=="hopper" and prop(22,3,5,"facing")=="down"
    assert name(22,2,5)=="barrel" and prop(22,2,5,"facing")=="up"
    assert all(name(22,y,6)=="air" for y in (2,3,4)), "Walk and sightline unobstructed south of unloader"
    assert name(22,2,7)=="powered_rail" and name(22,3,7)==name(22,4,7)=="air"
    supply=js("loot_tables/chests/ancient/rail_repair")
    assert [p["entries"][0]["name"] for p in supply["pools"]]==["minecraft:powered_rail","minecraft:redstone_torch","minecraft:minecart"]
    print("PASS Ancient railway: issued repair parts, two terminal buttons, ordinary rails, two stairs and room, independent sculk/lamp, loading hopper")
    print(f"PASS Ancient: {count} checked resources, 8 templates including released bytes, both door-free routes, 3 well-terrain cases, finite arrow trap, placement guard.")
    if jar:jar.close()

if __name__=="__main__":
    main()
