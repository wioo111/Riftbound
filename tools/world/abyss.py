"""Build the Abyss structure and its small vanilla loot tables. Standard-library only."""
from pathlib import Path
import gzip
import io
import json
import struct

import argparse
import sys
# The authoring tool also runs directly from tools/world.
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from exploration_reward_loot import with_bonus

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftstrata"
SIZE = (31, 53, 29)
BELLS = [(4, 38, 14), (12, 26, 14), (19, 18, 14), (26, 11, 14)]
WATER = "water"
LANTERN = "sea_lantern"
BRICK = "prismarine_bricks"
RETURN_LAMP = "shroomlight"
LIFT = (4, 36, 8)  # soul sand; bubble column ends one block below the buoy deck
TIDE_CORE = (25, 13, 6)
TIDE_GAP = (25, 13, 8)
THERMAL_CACHE = (27, 5, 25)
HERMITS = ((14, 24, 7),)

def state(name, **props):
    return ("minecraft:" + name, tuple(sorted(props.items())))

def frame(b, x0,x1,y0,y1,z0,z1, mat):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1):
            for z in range(z0,z1+1):
                if x in (x0,x1) or y in (y0,y1) or z in (z0,z1):
                    b.put(x,y,z,mat)

LEGACY_SIGN_LINES = {
    "surface": "01 SURFACE STOP", "light_trail":"Light trail  >",
    "wreck":"02 WRECK STOP", "city_lights":"City lights  >",
    "city":"03 CITY GATE", "return":"Return  <", "tide":"04 TIDE STATION",
    "repair_ring":"Outside: fix ring", "dust_lamp":"Dust lights lamp",
    "warm_up":"Warm lamps: up", "reef":"REEF STATION", "blue_down":"Blue lamps: down",
    "bubbles":"Bubbles: surface", "salvage":"Salvage inside",
}

def msg(line,localized_signs):
    if isinstance(line,tuple):
        key,legacy=line
        line={"translate":"riftstrata.abyss.sign."+key} if localized_signs else {"text":legacy}
    else: line={"text":line}
    return json.dumps(line,ensure_ascii=False,separators=(",",":"))

def clue(key,legacy=None):
    return (key,LEGACY_SIGN_LINES[key] if legacy is None else legacy)

class Build:
    def __init__(self,localized_signs=False): self.blocks={}; self.entities=[]; self.localized_signs=localized_signs
    def put(self,x,y,z,name,nbt=None,**props):
        if not all(0 <= n < m for n,m in zip((x,y,z),SIZE)):
            raise ValueError((x,y,z))
        self.blocks[x,y,z]=state(name,**props),nbt
    def fill(self,x0,x1,y0,y1,z0,z1,name):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1): self.put(x,y,z,name)
    def sign(self,x,y,z,lines,rotation="0"):
        txt={"messages":seq(8,*[msg(s,self.localized_signs) for s in (lines+[""]*4)[:4]]),"color":strtag("white"),"has_glowing_text":byte(1)}
        self.put(x,y,z,"spruce_sign",tagmap({"id":strtag("minecraft:sign"),"front_text":tagmap(txt),"back_text":tagmap(txt),"is_waxed":byte(1)}),rotation=rotation,waterlogged="false")
    def chest(self,x,y,z,table):
        self.put(x,y,z,"chest",tagmap({"id":strtag("minecraft:chest"),"LootTable":strtag("riftstrata:chests/abyss/"+table)}),facing="north",type="single",waterlogged="false")
    def crab(self, x,y,z):
        self.entities.append({
            "pos":seq(6, x+.5, float(y), z+.5), "blockPos":seq(3, x,y,z),
            "nbt":tagmap({"id":strtag("riftstrata:wreck_hermit"),"PersistenceRequired":byte(1)})
        })
    def write(self, variation="trench"):
        palette=sorted({v[0] for v in self.blocks.values()})
        entries=[]
        for (x,y,z),(key,be) in sorted(self.blocks.items(), key=lambda v: (v[1][1] is not None,v[0][1],v[0][0],v[0][2])):
            payload={"pos":seq(3,x,y,z),"state":integer(palette.index(key))}
            if be is not None: payload["nbt"]=be
            entries.append(payload)
        pal=[{"Name":strtag(n),**({"Properties":tagmap({k:strtag(v) for k,v in settings})} if settings else {})}
            for n,settings in palette]
        doc=tagmap({"DataVersion":integer(3465),"size":seq(3,*SIZE),"palette":seq(10,*pal),"blocks":seq(10,*entries),"entities":seq(10,*self.entities)})
        f=ROOT/f"structures/abyss/{variation}.nbt"; f.parent.mkdir(parents=True,exist_ok=True)
        f.write_bytes(gzip.compress(named("",doc),compresslevel=9,mtime=0))
        print(f"Abyss template: {len(entries)} blocks, {len(palette)} block states, {f.stat().st_size} compressed bytes")

def bell(b,cx,y,cz,idx):
    width=3 if idx<3 else 4
    frame(b,cx-width,cx+width,y,y+5,cz-width,cz+width,BRICK)
    # A water seal at the floor, a water vestibule one block above, dry headroom from y+2.
    b.fill(cx-width+1,cx+width-1,y+1,y+1,cz-width+1,cz+width-1,WATER)
    b.fill(cx-width+1,cx+width-1,y+2,y+4,cz-width+1,cz+width-1,"air")
    for x in (cx-1,cx,cx+1):
        for z in (cz-1,cz): b.put(x,y,z,WATER)
    for x in (cx-width,cx+width):
        for z in (cz-width,cz+width):
            for yy in range(y,y+6): b.put(x,yy,z,"dark_prismarine")
        for z in (cz-1,cz,cz+1):
            for yy in (y+2,y+3): b.put(x,yy,z,"glass")
    for z in (cz-width,cz+width):
        for x in (cx-1,cx,cx+1):
            for yy in (y+2,y+3): b.put(x,yy,z,"glass")
    for x,z in ((cx-width+1,cz-width+1),(cx+width-1,cz-width+1),(cx-width+1,cz+width-1),(cx+width-1,cz+width-1)):
        b.put(x,y,z,LANTERN)
    # Dry maintenance platforms over the flooded vestibule, with the central swim shaft left open.
    if idx<3:
        b.fill(cx-1,cx+1,y+1,y+1,cz+1,cz+2,"smooth_stone")
        b.sign(cx,y+2,cz+1,[[clue("surface"),clue("light_trail")],[clue("wreck"),clue("city_lights")],[clue("city"),clue("return")]][idx],"8")
        b.chest(cx+1,y+2,cz+2,"wreck" if idx==1 else "supply")
    else:
        b.fill(cx-3,cx+3,y+1,y+1,cz+1,cz+3,"smooth_stone")
        b.chest(cx-2,y+2,cz+2,"city_v013")
        b.sign(cx-1,y+2,cz+2,[clue("tide"),clue("repair_ring"),clue("dust_lamp"),clue("warm_up","Warm lights: up")],"8")
        b.put(cx-3,y+2,cz+2,"lever",face="floor",facing="east",powered="false")
        b.put(cx-2,y+2,cz+3,"redstone_wire",east="side",west="side",north="none",south="none",power="0")
        b.put(cx-3,y+2,cz+3,"redstone_wire",east="side",west="none",north="side",south="none",power="0")
        b.put(cx,y+2,cz+3,"redstone_lamp",lit="false")

def geology(b):
    for x in range(2,29):
        floor=max(3,29-(x-2))
        half=6+(x%5==0)
        for z in range(14-half,15+half):
            edge=abs(z-14)
            rim=35 if edge <= 4 or edge>=half-1 else min(35, floor+4+max(0,edge-3)*4)
            for y in range(floor,rim+1):
                if y==floor:
                    b.put(x,y,z,"deepslate_tiles" if (x+2*z)%9==0 else "cobbled_deepslate")
                elif edge>=half-1:
                    b.put(x,y,z,"tuff" if (x+y+z)%3==0 else "cobbled_deepslate")
                else:
                    b.put(x,y,z,WATER)
            if edge in (3,half-1) and x%4==0: b.put(x,floor,z,LANTERN)
    # Route lighting marks descending columns, not a sealed tunnel.
    for x,y,z in [(4,46,10),(4,43,10),(4,40,10),(8,35,10),(12,29,10),(16,24,10),(19,19,10),(23,14,10),(27,9,10)]:
        b.put(x,y,z,LANTERN)
        b.put(x,y-1,z,"dark_prismarine")
    # Two underwater terraces with living kelp and reed-like glow flora beyond the route.
    for x,z,y,h in [(7,8,25,5),(9,18,22,6),(17,8,16,4),(22,18,11,5)]:
        b.put(x,y-1,z,"gravel")
        for yy in range(y,y+h+1): b.put(x,yy,z,WATER)
        for yy in range(y,y+h): b.put(x,yy,z,"kelp" if yy==y+h-1 else "kelp_plant",**({"age":"15"} if yy==y+h-1 else {}))
    # Non-harmful thermal vents: an original basalt chimney; no magma pull along the main swim line.
    for x,z,y in [(23,7,9),(26,21,6),(28,8,6)]:
        for i in range(3+(x%3)): b.put(x,y+i,z,"polished_basalt",axis="y")
        b.put(x+1,y,z,"smooth_basalt")
        b.put(x-1,y,z,"blackstone")
        b.put(x,y+2,z+1,LANTERN)

def buoy(b):
    for x in range(2,7):
        for z in range(12,17):
            if (x,z)!=(4,14) and not (x in (2,6) and z in (12,16)):
                b.put(x,48,z,"spruce_planks" if x%2 else "stripped_spruce_log",**({"axis":"x"} if not x%2 else {}))
    for y in (49,50,51): b.put(2,y,14,"dark_oak_fence",north="false",east="false",south="false",west="false",waterlogged="false")
    b.put(2,52,14,LANTERN)
    b.put(6,49,14,"red_wool"); b.put(6,50,14,"white_wool")
    b.sign(4,49,13,[clue("reef"),clue("blue_down"),clue("bell_under","Under bell, rise"),clue("bubbles")],"0")

def wreck(b):
    # A snapped, visibly open hull and the first dry salvage stop east of the break.
    for x in range(9,18):
        y=23 + int(x<11 or x>15)
        for z in range(4,10):
            if (x in (9,17) and z in (4,9)) or (x in (13,14) and z in (8,9)): continue
            b.put(x,y,z,"dark_oak_planks")
            for yy in range(y+1,28):
                b.put(x,yy,z,"stripped_dark_oak_log",axis="x") if z in (4,9) and (x+yy)%3 else b.put(x,yy,z,WATER)
        b.put(x,y+1,6,"spruce_trapdoor",facing="north",half="bottom",open="true",powered="false",waterlogged="true")
    for y in range(24,32): b.put(11,y,7,"stripped_spruce_log",axis="y")
    for x,y in [(11,30),(12,30),(12,29),(13,29),(16,27)]: b.put(x,y,7,"white_wool")
    b.fill(13,14,25,28,8,10,WATER)
    b.put(15,26,8,LANTERN)

def city(b):
    for x in range(21,30):
        for z in range(9,20):
            b.put(x,4,z,"dark_prismarine" if (x+z)%7==0 else BRICK)
    for x,z,h in [(22,9,8),(22,19,9),(28,9,7),(28,19,11),(29,11,6),(29,17,8)]:
        for yy in range(5,h+1): b.put(x,yy,z,"prismarine" if yy%3==0 else BRICK)
        b.put(x,h+1,z,LANTERN)
    for x in (22,28):
        for z in range(10,19):
            if z not in (13,14,15): b.put(x,7,z,"polished_deepslate")
            b.put(x,10,z,BRICK)
    # Open arched gateways and a low broken street with deliberate swimming openings.
    for x,z in [(23,10),(24,10),(25,10),(27,10),(28,10),(23,18),(25,18),(27,18),(28,18)]:
        b.put(x,5,z,"chiseled_stone_bricks")
        b.put(x,6,z,"prismarine_wall",up="true",north="none",east="none",south="none",west="none",waterlogged="true")
    b.put(29,5,14,LANTERN)

def thermal_extension(b):
    # Additional dry-lookout shell reached through a flooded arch; the main oxygen route stays unchanged.
    for x,z in [(21,22),(24,23),(27,22),(29,24)]:
        for yy in range(5,10+(x%4)):
            b.put(x,yy,z,"polished_basalt",axis="y")
        b.put(x,10+(x%4),z,LANTERN)
        b.put(x+1,5,z,"smooth_basalt")
    for x in range(20,30):
        for z in range(22,26):
            b.put(x,4,z,"deepslate_bricks" if x%3 else "blackstone")
            for y in range(5,9): b.put(x,y,z,WATER)
    for x in (20,24,29):
        for z in (22,25):
            for y in range(5,9): b.put(x,y,z,"polished_basalt",axis="y")
        for z in range(22,26): b.put(x,9,z,"polished_blackstone_bricks")
    for x in range(19,31):
        for y in range(5,10): b.put(x,y,26,"polished_blackstone_bricks")
    for z in range(22,26):
        for y in range(5,10):
            b.put(19,y,z,"polished_blackstone_bricks")
            b.put(30,y,z,"polished_blackstone_bricks")
    for z in range(19,23):
        for y in range(5,8): b.put(26,y,z,WATER)
    # #121 static gate markers: these are full-block jamb substitutions,
    # not fluid/clearance/loot changes. Carry the same seats to the living root.
    for x,y,block in ((25,6,LANTERN),(27,6,LANTERN),(25,7,RETURN_LAMP)):
        b.put(x,y,21,block)
    b.chest(*THERMAL_CACHE,"thermal")
    b.put(27,6,25,WATER)
    b.put(28,5,25,LANTERN)
    b.put(23,5,24,"soul_sand")
    for y in (6,7,8): b.put(23,y,24,"bubble_column",drag="false")

def navigation(b):
    # Open-water bubbles point from the last few cells of the approach back toward daylight.
    x,y,z=LIFT
    b.put(x,y,z,"soul_sand")
    for yy in range(y+1,48):
        b.put(x,yy,z,"bubble_column",drag="false")
        # Preserve the upward column and leave a full water exit to its bell-facing side.
        b.put(x,yy,z+1,WATER)
    b.put(x,48,z,WATER)
    b.put(x,47,z-1,LANTERN)
    for yy in (38,42,46):
        b.put(x-1,yy,z,RETURN_LAMP)
    # Paired warm lights mark the underside of each station facing the shallower route.
    # Keep all six mouth cells and the side dry ledge untouched.
    for cx,by,cz in BELLS:
        b.put(cx-2,by,cz-1,RETURN_LAMP)
        b.put(cx-2,by,cz,RETURN_LAMP)
        b.put(cx+2,by,cz-1,LANTERN)
        b.put(cx+2,by,cz,LANTERN)

def tide_frame(b):
    # A 5x5 horizontal vanilla conduit ring needs all sixteen blocks to activate.
    # The central 3x3x3 water envelope includes the waterlogged conduit.
    cx,cy,cz=TIDE_CORE
    b.fill(cx-2,cx+2,cy-1,cy+1,cz-2,cz+2,WATER)
    for dx in range(-2,3):
        for dz in range(-2,3):
            if max(abs(dx),abs(dz))==2 and (cx+dx,cy,cz+dz)!=TIDE_GAP:
                b.put(cx+dx,cy,cz+dz,"prismarine")
    b.put(cx,cy,cz,"conduit",waterlogged="true")
    # Off-plane guide; avoid giving the conduit a sixteenth qualifying frame block.
    b.put(cx,cy-1,cz+2,RETURN_LAMP)
    b.put(cx,cy-1,cz+3,BRICK)

def wreck_salvage_screen(b):
    # Hide the view *from outside* the living wreck bell. Keep the existing
    # dry-side loot, opening, platform and water seal exactly where they are.
    # The two cells were already full glass blocks behind the existing chest.
    x, floor, z = BELLS[1]
    for y in (floor+2, floor+3):
        assert b.blocks[x+1,y,z+3] == (state("glass"), None)
        b.put(x+1,y,z+3,"dark_oak_planks")
    b.sign(x,floor+2,z+1,[clue("wreck"),clue("city_lights"),clue("salvage")],"8")


def deep_beast_relic(b):
    """Original submerged vertebrae, ribs and hollow jaw in an off-route basin."""
    bones = {}
    def bone(x, y, z, axis="y"):
        bones[(x,y,z)] = ("bone_block", {"axis":axis})
    # A two-cell-thick broken spine follows the natural eastward drop.
    for x in range(13,22):
        floor = 31-x
        bone(x,floor+2,18,"x")
        bone(x,floor+3,18,"x")
    # Three distinct ribs rise from the sloped floor; their undersides stay open.
    for x in (13,15,18):
        floor = 31-x
        for y,z,axis in ((1,15,"y"),(2,15,"y"),(2,16,"z"),(3,16,"y"),(3,17,"z"),(4,17,"y"),(3,18,"z")):
            bone(x,floor+y,z,axis)
    # Broad pale brow, lower jaw and cheeks, leaving a flooded two-wide gap.
    for z in range(15,19):
        bones[(21,11,z)] = ("calcite", {})
        bones[(21,15,z)] = ("calcite", {})
    for z in (15,18):
        for y in range(12,15):
            bones[(21,y,z)] = ("calcite", {})
    for z in range(16,19):
        bones[(20,15,z)] = ("calcite", {})
    # Keep the sculpture on the opposite off-route shelf in authored space;
    # reflect across the trench spine to leave the original bell corridor clear.
    bones={(x,y,28-z):value for (x,y,z),value in bones.items()}
    for pos,(material,props) in sorted(bones.items()):
        if b.blocks.get(pos) != (state(WATER),None):
            raise ValueError(("relic can replace only authored source water",pos,b.blocks.get(pos)))
        b.put(*pos,material,**props)
    return bones


# At the side wall, leave the central blue/warm sight lines and all bell mouths open.
# Trench: one descending ribbon on the south shelf. Thermal: a shallower fan and
# separated lower pockets, with gaps and no kelp over the hot gallery or vent.
KELP_SHELF = ((10,22,18,6), (11,21,18,8), (12,20,18,7), (14,18,18,9),
              (15,17,18,7), (16,16,18,7), (17,15,18,8), (18,14,18,6))
KELP_THERMAL = ((4,28,18,5), (5,27,18,7), (5,27,19,5), (6,26,18,8),
                (7,25,18,7), (8,24,18,6), (10,22,19,6), (15,17,19,7), (18,14,18,8))

def living_kelp_shelf(b, thermal):
    stems = KELP_THERMAL if thermal else KELP_SHELF
    anchor = {(state("deepslate_tiles"),None),(state("cobbled_deepslate"),None)}
    water = (state(WATER),None)
    if len(stems)>9 or len({(x,z) for x,y,z,h in stems})!=len(stems):
        raise ValueError("only one bounded kelp strand per shelf column")
    # Reject changes to the substrate or any non-water cell before touching the template.
    for x,y,z,h in stems:
        if not (5<=h<=9 and z in (18,19) and 4<=x<=25
                and b.blocks.get((x,y-1,z)) in anchor
                and all(b.blocks.get((x,y+q,z))==water for q in range(h+1))):
            raise ValueError(("kelp shelf must stay on its authored wet stone terraces",x,y,z,h))
    for x,y,z,h in stems:
        for yy in range(y,y+h-1):
            b.put(x,yy,z,"kelp_plant")
        # Mature caps stop vanilla random-tick growth before it can change the descent sightlines.
        b.put(x,y+h-1,z,"kelp",age="25")


def generate(thermal=False, living=False):
    b=Build(localized_signs=living)
    geology(b)
    city(b)
    wreck(b)
    if thermal: thermal_extension(b)
    for i,p in enumerate(BELLS): bell(b,*p,i)
    buoy(b)
    navigation(b)
    tide_frame(b)
    if living:
        if not thermal: wreck_salvage_screen(b)
        for x,y,z in HERMITS: b.crab(x,y,z)
        deep_beast_relic(b)
        living_kelp_shelf(b,thermal)
    return b

def loot(pool):
    return {"type":"minecraft:chest","pools":pool}
def item(name,lo=1,hi=1,weight=1):
    d={"type":"minecraft:item","name":"minecraft:"+name,"weight":weight}
    if (lo,hi)!=(1,1): d["functions"]=[{"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":lo,"max":hi}}]
    return d
def json_file(path,contents):
    f=ROOT/path;f.parent.mkdir(parents=True,exist_ok=True)
    if path.startswith("loot_tables/chests/"):
        contents=with_bonus(path.removeprefix("loot_tables/chests/").removesuffix(".json"),contents)
    f.write_text(json.dumps(contents,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
def data(living=True):
    json_file("worldgen/structure/abyss_trench.json",{"type":"riftstrata:abyss_trench","biomes":"#riftstrata:has_structure/abyss_trench",
          "step":"surface_structures","spawn_overrides":{},"terrain_adaptation":"none"})
    json_file("worldgen/structure_set/abyss_trench.json",{"structures":[{"structure":"riftstrata:abyss_trench","weight":1}],
          "placement":{"type":"minecraft:random_spread","salt":23841063,"spacing":40,"separation":15,
                       "exclusion_zone":{"other_set":"minecraft:ocean_monuments","chunk_count":7}}})
    json_file("tags/worldgen/biome/has_structure/abyss_trench.json",{"replace":False,"values":["minecraft:deep_ocean","minecraft:deep_cold_ocean","minecraft:deep_lukewarm_ocean"]})
    json_file("worldgen/template_pool/abyss/trench.json",{"name":"riftstrata:abyss/trench","fallback":"minecraft:empty",
        "elements":[{"weight":w,"element":{"element_type":"minecraft:single_pool_element","location":f"riftstrata:abyss/{variant}","processors":"minecraft:empty","projection":"rigid"}} for variant,w in (("trench_living" if living else "trench",2),("thermal_living" if living else "thermal",1))]})
    json_file("loot_tables/chests/abyss/supply.json",loot([{"rolls":2,"entries":[item("cooked_cod",1,3,4),item("dried_kelp",2,5,5),item("copper_ingot",1,3,2)]}]))
    json_file("loot_tables/chests/abyss/wreck.json",loot([{"rolls":3,"entries":[item("iron_ingot",1,3,3),item("prismarine_shard",2,5,4),item("cooked_cod",2,4,4),item("nautilus_shell",1,1,1)]}]))
    # Legacy city.json is intentionally static; old saved chests retain that key.
    json_file("loot_tables/chests/abyss/city_v013.json",loot([{"rolls":1,"entries":[item("redstone",3,5)]},{"rolls":1,"entries":[item("prismarine")]},{"rolls":3,"entries":[item("prismarine_crystals",2,6,7),item("copper_ingot",2,4,6),item("nautilus_shell",1,1,2),item("gold_ingot",1,3,3)]}]))

    json_file("loot_tables/chests/abyss/thermal.json",loot([{"rolls":2,"entries":[item("prismarine_shard",2,5,4),item("prismarine_crystals",2,4,4),item("nautilus_shell",1,1,1),item("cooked_cod",1,2,2)]}]))

def integer(x): return 3,x
def byte(x): return 1,x
def strtag(s): return 8,s
def tagmap(s): return 10,s
def seq(t,*v): return 9,(t,v)
def utf(s):
    data=s.encode("utf-8")
    if "\x00" in s:raise ValueError("NBT template strings must not contain NUL")
    return struct.pack(">H",len(data))+data
def named(n,v): return bytes([v[0]])+utf(n)+payload(*v)
def payload(t,v):
    if t==1:return struct.pack(">b",v)
    if t==3:return struct.pack(">i",v)
    if t==6:return struct.pack(">d",v)
    if t==8:return utf(v)
    if t==9:
        item_type,items=v
        out=io.BytesIO()
        out.write(struct.pack(">Bi",item_type,len(items)))
        for item in items:out.write(payload(item_type,item))
        return out.getvalue()
    if t==10:return b"".join(named(n,tag) for n,tag in v.items())+b"\x00"
    raise ValueError(f"Unsupported NBT tag {t}")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy",action="store_true",help="rebuild historical entity-free template binaries only")
    parser.add_argument("--thermal-only",action="store_true",help="rebuild only active living thermal marker root")
    args=parser.parse_args()
    if args.legacy and args.thermal_only:
        parser.error("choose one rebuild scope")
    if args.thermal_only:
        generate(thermal=True,living=True).write("thermal_living")
    elif args.legacy:
        generate().write()
        generate(thermal=True).write("thermal")
    else:
        generate(living=True).write("trench_living")
        generate(thermal=True,living=True).write("thermal_living")
        data()
