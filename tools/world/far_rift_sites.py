"""Rebuild five vanilla-block Far Rift structures, resource JSON and editable geometry."""
from pathlib import Path
import gzip
import json

from abyss import named, tagmap, strtag, seq, integer, byte

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftbound"
SIZE = (17, 14, 19)
BIOMES = {
    "suspended_village": ["sky_isles","starlit_woods"],
    "starlit_observatory": ["sky_isles","starlit_woods"],
    "collapsed_palace": ["shattered_court"],
    "whale_skeleton": ["void_wastes","sky_isles"],
    "lost_shipyard": ["shattered_court","void_wastes"],
}

class Site:
    def __init__(self, deck, trim):
        self.blocks = {}
        self.rect(0,0,0,16,0,18,deck)
        for x in (0,16):
            self.rect(x,1,0,x,1,18,trim)
        for z in (0,18):
            self.rect(0,1,z,6,1,z,trim)
            self.rect(9,1,z,16,1,z,trim)
        for z in (2,8,14,16):
            self.put(6,1,z,"sea_lantern")

    def put(self,x,y,z,block,nbt=None,**props):
        assert 0<=x<SIZE[0] and 0<=y<SIZE[1] and 0<=z<SIZE[2]
        self.blocks[x,y,z] = (("minecraft:"+block,tuple(sorted(props.items()))),nbt)

    def rect(self,x,y,z,X,Y,Z,block,**props):
        for a in range(x,X+1):
            for b in range(y,Y+1):
                for c in range(z,Z+1): self.put(a,b,c,block,**props)

    def cache(self,x,y,z,loot):
        self.put(x,y,z,"barrel",tagmap({"id":strtag("minecraft:barrel"),
            "LootTable":strtag("minecraft:chests/"+loot)}),facing="up",open="false")

    def sighting_supplies(self,x,y,z):
        # Explicit starter stock avoids the shipwreck treasure-map structure query in this realm.
        inventory=[{"Slot":byte(i),"id":strtag("minecraft:"+item),"Count":byte(1)}
                   for i,item in enumerate(("compass","spyglass"))]
        self.put(x,y,z,"barrel",tagmap({"id":strtag("minecraft:barrel"),"Items":seq(10,*inventory)}),
                 facing="up",open="false")

    def sign(self,x,y,z,lines,rotation):
        texts=[json.dumps({"text":t},ensure_ascii=False,separators=(",",":")) for t in lines]
        face=tagmap({"messages":seq(8,*texts),"color":strtag("black"),"has_glowing_text":byte(0)})
        self.put(x,y,z,"spruce_sign",tagmap({"id":strtag("minecraft:sign"),"front_text":face,
            "back_text":face,"is_waxed":byte(1)}),rotation=rotation,waterlogged="false")

    def stairs(self,x,y,z,count):
        for n in range(count):
            for dy in range(1+y,n+1+y):
                self.put(x,dy,z-n,"polished_blackstone")
            self.put(x,y+n+1,z-n,"polished_blackstone_stairs",facing="north",half="bottom",
                     shape="straight",waterlogged="false")

    def encode(self):
        palette = sorted({state for state,nbt in self.blocks.values()})
        return gzip.compress(named("",tagmap({
            "DataVersion":integer(3465), "size":seq(3,*SIZE), "entities":seq(10),
            "palette":seq(10,*[{"Name":strtag(name),**({"Properties":tagmap({k:strtag(v) for k,v in props})}
                           if props else {})} for name,props in palette]),
            "blocks":seq(10,*[{"pos":seq(3,*p),"state":integer(palette.index(state)),
                       **({"nbt":nbt} if nbt else {})} for p,(state,nbt) in sorted(self.blocks.items())])
        })),mtime=0)


def village():
    s=Site("spruce_planks","dark_oak_fence")
    for start,z in ((2,2),(10,3),(2,11),(10,12)):
        for x in (start,start+4):
            for zz in (z,z+4): s.rect(x,1,zz,x,5,zz,"stripped_spruce_log")
        for x in range(start,start+5):
            h=4+min(x-start,start+4-x)
            s.rect(x,h,z,x,h,z+4,"spruce_planks")
        s.rect(start,1,z,start,3,z+4,"spruce_planks")
        s.rect(start+4,1,z,start+4,3,z+4,"spruce_planks")
        s.rect(start+1,1,z+4,start+3,3,z+4,"spruce_planks")
        s.put(start+2,2,z+3,"lantern",hanging="false",waterlogged="false")
        s.put(start+2,1,z+3,"spruce_planks")
    for x,z in ((5,6),(12,15)): s.cache(x,1,z,"village/village_plains_house")
    return s


def observatory():
    s=Site("polished_deepslate","polished_blackstone_wall")
    for x in (3,13):
        for z in (4,13): s.rect(x,1,z,x,7,z,"polished_blackstone")
    s.rect(3,7,4,13,7,13,"polished_blackstone")
    for x in (3,13): s.rect(x,8,4,x,8,13,"polished_blackstone_wall")
    s.rect(4,8,4,12,8,4,"polished_blackstone_wall")
    s.rect(4,8,13,12,8,13,"polished_blackstone_wall")
    for z in range(9,14):
        s.blocks.pop((10,7,z))
        for x in (9,11): s.put(x,8,z,"polished_blackstone_wall")
    s.stairs(10,0,14,7)
    for dy in range(1,8): s.put(9,dy,15-dy,"polished_blackstone_wall")
    for x,z in ((6,7),(11,6),(8,5),(8,10)):
        s.put(x,8,z,"amethyst_block")
    s.rect(8,8,7,8,9,7,"polished_basalt",axis="y")
    s.rect(8,10,6,8,10,10,"copper_block")
    s.put(8,10,5,"tinted_glass")
    s.put(8,10,10,"amethyst_block")
    s.sighting_supplies(4,8,12)
    s.put(8,8,12,"lodestone")
    s.sign(7,8,12,["锚定 / ANCHOR","罗盘右键磁石","Compass on stone","Same realm only"],"8")
    s.sign(5,8,5,["白石口↔铜口","WHITE / COPPER","先看回程落脚","Scope the landing"],"0")
    s.rect(7,0,1,8,0,1,"calcite")
    s.rect(7,0,17,8,0,17,"oxidized_cut_copper")
    # Two upper sightline tabs use the same local colours, independent of placement rotation.
    s.put(7,7,5,"calcite")
    s.put(7,7,12,"oxidized_cut_copper")
    return s


def palace():
    s=Site("polished_blackstone_bricks","polished_blackstone_wall")
    for i,(x,z) in enumerate(((3,4),(13,4),(3,14),(13,14),(3,9),(13,9))):
        s.rect(x,1,z,x,3+i%3,z,"cracked_polished_blackstone_bricks")
        s.rect(x+(-1 if x>8 else 1),1,z,x+(-1 if x>8 else 1),1,z,"tuff")
    for z in (4,14): s.rect(4,4,z,12,4,z,"chiseled_polished_blackstone")
    s.rect(5,0,6,11,0,12,"smooth_basalt")
    s.cache(12,1,13,"stronghold_corridor")
    return s


def skeleton():
    s=Site("end_stone","end_stone_brick_wall")
    for z in (4,7,10,13):
        s.rect(3,1,z,3,4,z,"bone_block",axis="y")
        s.rect(13,1,z,13,4,z,"bone_block",axis="y")
        s.rect(4,5,z,12,5,z,"bone_block",axis="x")
        for x in (4,12): s.put(x,4,z,"bone_block",axis="x")
    s.rect(8,6,3,8,6,14,"bone_block",axis="z")
    s.cache(4,1,10,"shipwreck_supply")
    return s


def shipyard():
    s=Site("stripped_dark_oak_wood","dark_oak_fence")
    for z in (3,7,11,15):
        for x in (2,14):
            s.rect(x,1,z,x,5,z,"stripped_spruce_log")
        s.rect(2,5,z,14,5,z,"stripped_spruce_log",axis="x")
        s.put(8,4,z,"chain",axis="y",waterlogged="false")
    for z in range(4,14):
        for x in (4,12): s.put(x,1,z,"spruce_planks")
        if z>=8:
            s.put(5,2,z,"spruce_planks")
            s.put(11,2,z,"spruce_planks")
    s.cache(5,1,15,"shipwreck_supply")
    s.cache(11,1,5,"shipwreck_treasure")
    return s

SITES = dict(zip(BIOMES,(village,observatory,palace,skeleton,shipyard)))


def write(root=ROOT):
    def put(path,contents):
        dst=root/path
        dst.parent.mkdir(parents=True,exist_ok=True)
        dst.write_bytes(contents if isinstance(contents,bytes) else
                        (json.dumps(contents,indent=2)+"\n").encode())
    prefix="far_rift/sites/"
    for name,build in SITES.items():
        key="riftbound:"+prefix+name
        put("structures/"+prefix+name+".nbt",build().encode())
        put("worldgen/template_pool/"+prefix+name+".json",{
            "name":key, "fallback":"minecraft:empty", "elements":[{"weight":1,"element":{
                "element_type":"minecraft:single_pool_element", "location":key,
                "processors":"minecraft:empty", "projection":"rigid"}}]})
        put("tags/worldgen/biome/has_structure/"+prefix+name+".json",{
            "replace":False,"values":["riftbound:far_rift_"+b for b in BIOMES[name]]})
        put("worldgen/structure/"+prefix+name+".json",{
            "type":"riftbound:far_rift_site", "biomes":"#riftbound:has_structure/"+prefix+name,
            "step":"surface_structures","terrain_adaptation":"none","spawn_overrides":{},
            "start_pool":key})
    put("worldgen/structure_set/far_rift_sites.json",{
        "structures":[{"structure":"riftbound:"+prefix+n,"weight":1} for n in SITES],
        "placement":{"type":"minecraft:random_spread","salt":116630107,"spacing":22,"separation":9}})

if __name__=="__main__":
    write()
