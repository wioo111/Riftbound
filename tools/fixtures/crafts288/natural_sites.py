"""Read real Anvil chunks for #288 after native structure generation (without /place)."""
from functools import lru_cache
import gzip
import json
from pathlib import Path
import sys
import zlib

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
from wild_dungeon_loot import parse_spans

# Previous native positives supply only a search location. Require an actual fresh start on the candidate.
SITES={
  2029: ((768,256,"long_night/lost_village","village",2),),
  12001: ((352,-544,"abyss_trench","wreck",1),(0,3056,"ancient_waystation","ancient",1)),
  948123: ((-1088,-4016,"expansion_mine","mine",1),),
  -50119: ((5440,3632,"shallow_ice_temple","ice",1),),
}

def num(v):
    return int.from_bytes(v,"big",signed=True)
def field(d,k,default=None):
    return d.get(k,(None,default,None,None))[1]
def state(reader,x,y,z):
    data=reader(x>>4,z>>4)
    if data is None:return "UNLOADED"
    for sec in field(data,"sections",[]):
        if num(field(sec,"Y"))!=y>>4:continue
        states=field(sec,"block_states",{})
        palette=field(states,"palette",[])
        if not palette:return "minecraft:air"
        if len(palette)==1:return field(palette[0],"Name")
        a=field(states,"data")
        bits=max(4,(len(palette)-1).bit_length())
        per=64//bits
        index=((y&15)<<8)|((z&15)<<4)|(x&15)
        q=(index//per)*8
        word=int.from_bytes(a[q:q+8],"big")
        return field(palette[(word>>(index%per*bits))&((1<<bits)-1)],"Name")
    return "minecraft:air"

def audit(world,seed):
    @lru_cache(maxsize=160)
    def read(cx,cz):
        f=world/"region"/f"r.{cx>>5}.{cz>>5}.mca"
        if not f.exists():return None
        with f.open("rb") as fp:
            fp.seek(4*((cx&31)+32*(cz&31)))
            offset=int.from_bytes(fp.read(3),"big")
            if not offset:return None
            fp.seek(offset*4096)
            size=int.from_bytes(fp.read(4),"big")
            codec=fp.read(1)[0]
            blob=fp.read(size-1)
        if codec&128:blob=f.with_name(f"c.{cx}.{cz}.mcc").read_bytes()
        return parse_spans({1:gzip.decompress,2:zlib.decompress,3:lambda v:v}[codec&127](blob))
    rows=[]
    for x,z,name,site,count in SITES[seed]:
        starts=[];brush=[]
        for cx in range((x>>4)-2,(x>>4)+3):
            for cz in range((z>>4)-2,(z>>4)+3):
                entry=read(cx,cz)
                if field(entry or {},"Status") not in ("full","minecraft:full"):continue
                struct=field(entry,"structures",{})
                actual=field(field(struct,"starts",{}),"riftstrata:"+name)
                if actual and field(actual,"id")!="INVALID":
                    starts.append((cx,cz))
                for tile in field(entry,"block_entities",[]):
                    if field(tile,"LootTable")!="riftstrata:archaeology/"+site:continue
                    px,py,pz=(num(field(tile,axis)) for axis in "xyz")
                    block=state(read,px,py,pz); support=state(read,px,py-1,pz)
                    near=[]
                    passable={"minecraft:air","minecraft:cave_air","minecraft:water"}
                    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
                        for dy in (-1,0,1):
                            feet=state(read,px+dx,py+dy,pz+dz)
                            head=state(read,px+dx,py+dy+1,pz+dz)
                            floor=state(read,px+dx,py+dy-1,pz+dz)
                            if feet in passable and head in passable and (feet=="minecraft:water" or floor not in passable|{"UNLOADED","minecraft:lava"}):
                                near.append((px+dx,py+dy,pz+dz))
                    brush.append({"pos":(px,py,pz),"block":block,"support":support,"approach":near})
        expected="minecraft:suspicious_sand" if site=="wreck" else "minecraft:suspicious_gravel"
        passed=bool(starts and len(brush)==count and all(row["block"]==expected and row["support"] not in
            {"UNLOADED","minecraft:air","minecraft:cave_air","minecraft:water","minecraft:lava"} and row["approach"] for row in brush))
        rows.append({"site":site,"starts":starts,"brush_spots":brush,"expected":count,"pass":passed})
    return {"seed":seed,"rows":rows,"pass":all(x["pass"] for x in rows)}

if __name__=="__main__":
    receipt=audit(Path(sys.argv[1]),int(sys.argv[2]))
    print(json.dumps(receipt,indent=2))
    raise SystemExit(0 if receipt["pass"] else 1)
