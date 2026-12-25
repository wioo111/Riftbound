"""Original farm source. All fillable basins and routes are ordinary vanilla blocks."""
from pathlib import Path
import gzip
import json
from abyss import named, tagmap, strtag, seq, integer, byte
from exploration_reward_loot import with_bonus

ROOT=Path(__file__).resolve().parents[2]/"src/main/resources/data/riftstrata"
KEY="riftstrata:facility/abandoned_farm"
SIZE=(17,8,19)

class Farm:
    def __init__(self):
        self.blocks={}
        self.rect(0,0,0,16,0,18,"cobblestone")
        self.rect(0,1,0,16,1,18,"grass_block",snowy="false")
        self.rect(7,1,0,9,1,18,"cobblestone")
        for z in (2,16):
            self.rect(1,1,z,6,1,z,"gravel")
            self.rect(10,1,z,15,1,z,"gravel")
        for x in (0,16):
            self.rect(x,2,3,x,2,15,"mossy_cobblestone_wall")
        for x in (4,12):
            # Farmland hydration checks up to four blocks, including diagonals, at the same water Y.
            for xx in range(x-2,x+3):
                for z in range(5,14):
                    self.put(xx,1,z,"dirt")
                    if (xx+z)%7==0:
                        self.put(xx,1,z,"farmland",moisture="0")
                        self.put(xx,2,z,"wheat",age=str(1+(xx+z)%4))
            # Explicit air leaves the accessible empty basin empty even on subtly uneven ground.
            self.put(x,1,9,"air")
            self.put(x,2,9,"air")
            for dx,dz,block in ((1,0,"dirt"),(-1,0,"dirt"),(0,-1,"cobblestone"),(0,1,"cobblestone")):
                self.put(x+dx,1,9+dz,block)
                self.put(x+dx,2,9+dz,"air")
            for z in (4,14):
                self.rect(x-2,1,z,x+2,1,z,"mossy_cobblestone")
        # Three contained same-level sources. Taking the middle bucket leaves two neighbours
        # plus a solid bottom, the vanilla conditions for source regeneration.
        for x in (11,12,13):
            self.put(x,1,3,"water",level="0")
            self.put(x,0,3,"stone_bricks")
            for z in (2,4): self.put(x,1,z,"stone_bricks")
        for x in (10,14): self.put(x,1,3,"stone_bricks")
        self.rect(10,2,3,10,4,3,"oak_log",axis="y")
        self.rect(14,2,3,14,4,3,"oak_log",axis="y")
        self.rect(10,5,2,14,5,4,"oak_planks")
        self.put(11,4,3,"lantern",hanging="true",waterlogged="false")
        # Tool awning, reusable water and seed instructions; no forced chest/harvest.
        self.rect(2,2,14,2,4,14,"oak_log",axis="y")
        self.rect(5,2,14,5,4,14,"oak_log",axis="y")
        self.rect(2,5,13,5,5,16,"oak_planks")
        self.put(3,2,15,"barrel",tagmap({
            "id":strtag("minecraft:barrel"),"LootTable":strtag("riftstrata:chests/facility/abandoned_farm")
        }),facing="up",open="false")
        self.put(4,2,15,"composter",level="0")
        self.sign(10,2,2,["供水井 / WELL","只取中格，等回水","Bucket: center","Wait for refill"],"0")
        self.sign(6,2,15,["田区 / PLOTS","保留夹槽两侧","Water stays in","Reap & replant"],"0")

    def sign(self,x,y,z,lines,rotation):
        texts=[json.dumps({"text":t},ensure_ascii=False,separators=(",",":")) for t in lines]
        face=tagmap({"messages":seq(8,*texts),"color":strtag("black"),"has_glowing_text":byte(0)})
        self.put(x,y,z,"oak_sign",tagmap({"id":strtag("minecraft:sign"),"front_text":face,
               "back_text":face,"is_waxed":byte(1)}),rotation=rotation,waterlogged="false")

    def rect(self,x,y,z,X,Y,Z,block,**props):
        for i in range(x,X+1):
            for j in range(y,Y+1):
                for k in range(z,Z+1): self.put(i,j,k,block,**props)

    def put(self,x,y,z,block,entity=None,**props):
        assert all(0<=n<m for n,m in zip((x,y,z),SIZE))
        self.blocks[x,y,z]=(("minecraft:"+block,tuple(sorted(props.items()))),entity)

    def encode(self):
        palette=sorted({s for s,e in self.blocks.values()})
        return gzip.compress(named("",tagmap({"DataVersion":integer(3465),"size":seq(3,*SIZE),
            "palette":seq(10,*[{"Name":strtag(n),**({"Properties":tagmap({k:strtag(v) for k,v in props})} if props else {})}
                               for n,props in palette]),
            "blocks":seq(10,*[{"pos":seq(3,*p),"state":integer(palette.index(state)),**({"nbt":nbt} if nbt else {})}
                              for p,(state,nbt) in sorted(self.blocks.items())]),"entities":seq(10)})),mtime=0)

def write(root=ROOT):
    def out(path,content):
        dest=root/path
        dest.parent.mkdir(parents=True,exist_ok=True)
        dest.write_bytes(content if isinstance(content,bytes) else (json.dumps(content,ensure_ascii=False,indent=2)+"\n").encode())
    out("structures/facility/abandoned_farm.nbt",Farm().encode())
    out("worldgen/structure/facility/abandoned_farm.json",{
        "type":"riftstrata:abandoned_farm","biomes":"#riftstrata:has_structure/facility/abandoned_farm",
        "step":"surface_structures","spawn_overrides":{},"terrain_adaptation":"none","start_pool":KEY})
    out("worldgen/template_pool/facility/abandoned_farm.json",{
        "name":KEY,"fallback":"minecraft:empty","elements":[{"weight":1,"element":{
            "element_type":"minecraft:single_pool_element","location":KEY,"processors":"minecraft:empty","projection":"rigid"}}]})
    out("worldgen/structure_set/abandoned_farm.json",{"structures":[{"structure":KEY,"weight":1}],
        "placement":{"type":"minecraft:random_spread","salt":116660166,"spacing":26,"separation":12,
                     "exclusion_zone":{"other_set":"minecraft:villages","chunk_count":5}}})
    out("tags/worldgen/biome/has_structure/facility/abandoned_farm.json",{"replace":False,
        "values":["minecraft:plains","minecraft:sunflower_plains","minecraft:meadow","minecraft:savanna"]})
    out("loot_tables/chests/facility/abandoned_farm.json",with_bonus("facility/abandoned_farm",{"type":"minecraft:chest","pools":[
        {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:wheat_seeds",
                              "functions":[{"function":"minecraft:set_count","count":6}]}]},
        {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:wooden_hoe",
                              "functions":[{"function":"minecraft:set_damage","damage":.45}]}]}]}))
if __name__=="__main__": write()
