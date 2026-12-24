"""Original compact surface ring, with an ordinary visible repair example and a missing socket."""
import gzip
import json
import struct
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftstrata"
KEY = "riftstrata:far_rift_gate"

def mwrite(key, payload):
    p = DATA / (key+".json")
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(payload,indent=2)+"\n",encoding="utf8")

def strtag(s):
    b=s.encode("utf8")
    return struct.pack(">H",len(b))+b

def field(t,key,value):
    return bytes([t])+strtag(key)+value

def compound(*fields):
    return b"".join(fields)+b"\0"

def listfield(kind, values):
    return bytes([kind])+struct.pack(">I",len(values))+b"".join(values)

def listints(v):
    return listfield(3,[struct.pack(">i",i) for i in v])

def blocks():
    # x=4,z=3 is the anchor. Left showcases the material, right has the matching gap.
    out={}
    def b(x,y,z,n):
        assert 0<=x<9 and 0<=y<6 and 0<=z<7
        out[x,y,z]="minecraft:"+n
    for x in range(1,8):
        for z in range(1,6):
            if abs(x-4)+abs(z-3)<=5:
                b(x,0,z,"mossy_stone_bricks" if (x+3*z)%5==0 else "stone_bricks")
    for x in (2,6):
        b(x,1,3,"chiseled_stone_bricks")
        b(x,2,3,"cut_copper")
        # New structures alone: a genuine one-block gap and an intact exemplar.
        b(x,3,3,"crying_obsidian" if x==2 else "air")
        b(x,4,3,"chiseled_stone_bricks")
        b(x-1 if x==2 else x+1,1,3,"mossy_cobblestone_wall")
    for x in (3,5):
        b(x,4,3,"cracked_stone_bricks")
        b(x,5,3,"stone_brick_slab")
    b(4,4,3,"amethyst_block")
    b(4,1,3,"lodestone")
    b(1,1,1,"mossy_stone_bricks")
    b(7,1,5,"stone_bricks")
    # Accessible supply chest on the same existing stone platform. Explicit
    # head clearance belongs only to this newly generated structure.
    b(6,1,5,"chest")
    b(6,2,5,"air")
    return out

def make():
    bs=blocks(); names=sorted(set(bs.values()))
    p=DATA/"structures/far_rift/ruined_ring.nbt"
    p.parent.mkdir(parents=True,exist_ok=True)
    def palette_entry(n):
        parts=[field(8,"Name",strtag(n))]
        if n=="minecraft:chest":
            parts.append(field(10,"Properties",compound(field(8,"facing",strtag("north")),
                field(8,"type",strtag("single")),field(8,"waterlogged",strtag("false")))))
        return compound(*parts)
    def repair_item(slot,item):
        return compound(field(1,"Slot",struct.pack(">b",slot)),field(8,"id",strtag("minecraft:"+item)),
                        field(1,"Count",struct.pack(">b",1)))
    def entry(pos,n):
        parts=[field(9,"pos",listints(pos)),field(3,"state",struct.pack(">i",names.index(n)))]
        if pos==(6,1,5):
            # Fixed native inventory, no loot table, refills, extra items or custom key.
            parts.append(field(10,"nbt",compound(field(8,"id",strtag("minecraft:chest")),
                field(9,"Items",listfield(10,[repair_item(0,"crying_obsidian"),repair_item(1,"amethyst_shard")])))))
        return compound(*parts)
    palette=[palette_entry(n) for n in names]
    entries=[entry(pos,n) for pos,n in sorted(bs.items())]
    doc=compound(field(3,"DataVersion",struct.pack(">i",3465)),field(9,"size",listints((9,6,7))),
        field(9,"palette",listfield(10,palette)),field(9,"blocks",listfield(10,entries)),field(9,"entities",listfield(10,[])))
    p.write_bytes(gzip.compress(b"\x0a\x00\x00"+doc,compresslevel=9,mtime=0))
    mwrite("worldgen/template_pool/far_rift/ruined_ring",{"name":"riftstrata:far_rift/ruined_ring","fallback":"minecraft:empty",
        "elements":[{"weight":1,"element":{"element_type":"minecraft:single_pool_element","location":"riftstrata:far_rift/ruined_ring","processors":"minecraft:empty","projection":"rigid"}}]})
    mwrite("tags/worldgen/biome/has_structure/far_rift_gate",{"replace":False,"values":["minecraft:plains","minecraft:sunflower_plains","minecraft:savanna","minecraft:meadow"]})
    mwrite("worldgen/structure/far_rift_gate",{"type":"minecraft:jigsaw","biomes":"#riftstrata:has_structure/far_rift_gate","step":"surface_structures",
        "spawn_overrides":{},"terrain_adaptation":"beard_thin","start_pool":"riftstrata:far_rift/ruined_ring","size":1,
        "start_height":{"absolute":0},"project_start_to_heightmap":"WORLD_SURFACE_WG",
        "max_distance_from_center":16,"use_expansion_hack":False})
    mwrite("worldgen/structure_set/far_rift_gate",{"structures":[{"structure":KEY,"weight":1}],
        "placement":{"type":"minecraft:random_spread","spacing":46,"separation":18,"salt":18076291}})

if __name__=="__main__":
    make()
