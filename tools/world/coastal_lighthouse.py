"""Rebuild an original coast lighthouse with a real vanilla redstone lamp socket."""
from pathlib import Path
import gzip
import json
from abyss import named, tagmap, strtag, seq, integer, byte

ROOT=Path(__file__).resolve().parents[2]/"src/main/resources/data/riftstrata"
KEY="riftstrata:facility/coastal_lighthouse"
SIZE=(17,21,19)
SOCKET=(8,16,9)
LAMPS={(7,16,9),(9,16,9),(8,16,8)}

class Tower:
    def __init__(self):
        self.blocks={}
        self.rect(0,0,0,16,0,18,"cobblestone")
        self.rect(1,1,0,15,1,18,"mossy_cobblestone")
        self.rect(7,1,0,9,1,18,"polished_andesite")
        for x in (1,15):
            for z in (0,18):
                self.rect(x,1,z,x,2,z,"stripped_spruce_log",axis="y")
                self.put(x,3,z,"spruce_fence")
        for y in range(2,15):
            for x in range(4,13):
                for z in range(5,14):
                    if x not in (4,12) and z not in (5,13): continue
                    if x in (7,8,9) and z in (5,13) and y<=4: continue
                    mat=("cut_copper" if y in (7,12) else "stone_bricks")
                    if x in (4,12) and z in (5,13): mat="chiseled_stone_bricks"
                    if x in (4,12) and z==10 and y in (6,10): mat="glass"
                    self.put(x,y,z,mat)
        # Ladder east-facing on the solid west backing. A closed shaft other than its walk-out at deck level.
        for y in range(2,16):
            self.put(4,y,8,"stone_bricks")
            self.put(5,y,8,"ladder",facing="east",waterlogged="false")
        for x in range(3,14):
            for z in range(4,15):
                if (x,z)!=(5,8): self.put(x,15,z,"polished_andesite")
                if x in (3,13) or z in (4,14): self.put(x,16,z,"stone_brick_wall")
        self.put(5,15,8,"ladder",facing="east",waterlogged="false")
        for x,z in ((5,6),(11,6),(5,12),(11,12)):
            self.rect(x,16,z,x,19,z,"oxidized_cut_copper")
        self.rect(5,19,6,11,19,12,"oxidized_cut_copper")
        self.rect(6,20,7,10,20,11,"copper_block")
        # Leave an accessible socket to the south; a redstone block directly powers all three cardinal neighbours.
        self.put(*SOCKET,"air")
        self.put(8,15,9,"cut_copper")
        for p in LAMPS: self.put(*p,"redstone_lamp",lit="false")
        self.put(8,17,9,"air")
        self.sign(10,16,11,["灯台 / BEACON","3 盏均灭","Place redstone","block in socket"],"8")
        self.sign(6,2,4,["灯塔 / TOWER","沿墙上梯","Repair at top","Keep shore in sight"],"0")
        # Navigational silhouette, perch and mooring edges, never waterlogged source or custom ticking block.
        for x,z in ((3,1),(13,1),(3,17),(13,17)):
            self.put(x,2,z,"spruce_fence")

    def put(self,x,y,z,block,entity=None,**props):
        assert all(0<=n<m for n,m in zip((x,y,z),SIZE))
        self.blocks[x,y,z]=(("minecraft:"+block,tuple(sorted(props.items()))),entity)
    def rect(self,x,y,z,X,Y,Z,block,**props):
        for a in range(x,X+1):
            for b in range(y,Y+1):
                for c in range(z,Z+1): self.put(a,b,c,block,**props)
    def sign(self,x,y,z,lines,rotation):
        text=[json.dumps({"text":t},ensure_ascii=False,separators=(",",":")) for t in lines]
        face=tagmap({"messages":seq(8,*text),"color":strtag("black"),"has_glowing_text":byte(0)})
        self.put(x,y,z,"oak_sign",tagmap({"id":strtag("minecraft:sign"),"front_text":face,
                 "back_text":face,"is_waxed":byte(1)}),rotation=rotation,waterlogged="false")
    def encode(self, size=SIZE):
        palette=sorted({s for s,e in self.blocks.values()})
        return gzip.compress(named("",tagmap({
            "DataVersion":integer(3465),"size":seq(3,*size),"entities":seq(10),
            "palette":seq(10,*[{"Name":strtag(n),**({"Properties":tagmap({k:strtag(v) for k,v in props})} if props else {})}
                               for n,props in palette]),
            "blocks":seq(10,*[{"pos":seq(3,*p),"state":integer(palette.index(state)),**({"nbt":nbt} if nbt else {})}
                              for p,(state,nbt) in sorted(self.blocks.items())])
        })),mtime=0)

def write(root=ROOT, *, element_location=KEY, write_wide=True):
    def out(path,contents):
        target=root/path
        target.parent.mkdir(parents=True,exist_ok=True)
        target.write_bytes(contents if isinstance(contents,bytes) else (json.dumps(contents,ensure_ascii=False,indent=2)+"\n").encode())
    if write_wide:
        out("structures/facility/coastal_lighthouse.nbt",Tower().encode())
    out("worldgen/structure/facility/coastal_lighthouse.json",{"type":"riftstrata:coastal_lighthouse",
        "biomes":"#riftstrata:has_structure/facility/coastal_lighthouse","step":"surface_structures",
        "terrain_adaptation":"none","start_pool":KEY,"spawn_overrides":{}})
    out("worldgen/template_pool/facility/coastal_lighthouse.json",{"name":KEY,"fallback":"minecraft:empty",
        "elements":[{"weight":1,"element":{"element_type":"minecraft:single_pool_element","location":element_location,
            "processors":"minecraft:empty","projection":"rigid"}}]})
    out("worldgen/structure_set/coastal_lighthouse.json",{"structures":[{"structure":KEY,"weight":1}],
        "placement":{"type":"minecraft:random_spread","spacing":31,"separation":13,"salt":116660167,
            "exclusion_zone":{"other_set":"minecraft:ocean_monuments","chunk_count":7}}})
    out("tags/worldgen/biome/has_structure/facility/coastal_lighthouse.json",{"replace":False,
        "values":["minecraft:beach","minecraft:snowy_beach","minecraft:stony_shore"]})
if __name__=="__main__": write()
