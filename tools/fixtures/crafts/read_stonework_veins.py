"""Read already-saved FULL regions; no commands, writes, or generated chunks."""
from argparse import ArgumentParser
from functools import lru_cache
import gzip
import json
from pathlib import Path
import struct
import sys
import zlib

ROOT=Path(__file__).resolve().parents[3]
sys.path[:0]=[str(ROOT/"tools"),str(ROOT/"tools/world")]
from check_abyss import nbt_lite
from crafts_stonework_veins import STONES

LOCATIONS={
    "frost_rock":"shallow_ice_temple",
    "corruption_rock":"corruption_rift",
    "crimson_rock":"crimson_nest",
    "abyss_rock":"abyss_trench",
}
DEPOSITS={
    "riftstrata:"+path.format(variant):(materials[0],materials[2])
    for (path,variants),materials in STONES.items() for variant in variants
}

@lru_cache(maxsize=128)
def chunk(world,cx,cz):
    f=world/"region"/f"r.{cx>>5}.{cz>>5}.mca"
    if not f.exists(): return None
    with f.open("rb") as data:
        data.seek(((cx&31)+32*(cz&31))*4)
        sector=int.from_bytes(data.read(3),"big")
        if not sector: return None
        data.seek(sector*4096)
        length,kind=struct.unpack(">IB",data.read(5))
        raw=data.read(length-1)
    inflate={1:gzip.decompress,2:zlib.decompress,3:lambda raw:raw}
    parsed=nbt_lite(inflate[kind](raw))
    if parsed.get("Status","").split(":")[-1]!="full":return None
    assert (parsed["xPos"],parsed["zPos"])==(cx,cz)
    return parsed

def block_state(world,x,y,z):
    saved=chunk(world,x>>4,z>>4)
    if saved is None:return None
    section=next((s for s in saved["sections"] if s["Y"]==y>>4),None)
    if not section or "block_states" not in section:return "minecraft:air"
    state=section["block_states"]
    pal=state["palette"]
    if len(pal)==1:return pal[0]["Name"]
    bits=max(4,(len(pal)-1).bit_length())
    per=64//bits
    ix=((y&15)<<8)|((z&15)<<4)|(x&15)
    at=(state["data"][ix//per]>>((ix%per)*bits))&((1<<bits)-1)
    return pal[at]["Name"]

def rotate(x,z,angle):
    return {"NONE":(x,z),"CLOCKWISE_90":(-z,x),"CLOCKWISE_180":(-x,-z),"COUNTERCLOCKWISE_90":(z,-x)}[angle]

def run(world,cx,cz,family,expect_old=False):
    saved=chunk(world,cx,cz)
    key="riftstrata:"+LOCATIONS[family]
    if not saved: raise ValueError("Start chunk missing / not FULL")
    start=saved["structures"]["starts"].get(key,{})
    if not start or start.get("id")=="INVALID": raise ValueError("No natural structure start: "+key)
    found=[]
    for piece in start["Children"]:
        template=piece.get("pool_element",{}).get("location") or piece.get("Template")
        deposit=DEPOSITS.get(template)
        if deposit is None: continue
        assert deposit[0]==family, piece
        origin=tuple(piece[k] for k in ("PosX","PosY","PosZ") if k in piece)
        if not origin: origin=tuple(piece[k] for k in ("TPX","TPY","TPZ"))
        rot=piece.get("rotation") or piece.get("Rot")
        def world_pos(x,y,z):
            i,j=rotate(x,z,rot)
            return (origin[0]+i,origin[1]+y,origin[2]+j)
        rows=[]
        for xyz in deposit[1]:
            pos=world_pos(*xyz)
            block=block_state(world,*pos)
            assert block is not None, pos
            if expect_old:
                assert block!="riftstrata:"+family,(pos,block)
            else:
                assert block=="riftstrata:"+family,(pos,block)
            rows.append({"local":xyz,"world":pos,"block":block})
        found.append({"template":template,"origin":origin,"rotation":rot,"vein":rows})
    assert len(found)==1,found
    return {"seed":nbt_lite(gzip.decompress((world/"level.dat").read_bytes()))["Data"]["WorldGenSettings"]["seed"],
            "world":str(world.name),"start_chunk":[cx,cz],"structure":key,"old_control":expect_old,"parts":found}

if __name__=="__main__":
    p=ArgumentParser(description=__doc__)
    p.add_argument("world",type=Path)
    p.add_argument("chunk_x",type=int)
    p.add_argument("chunk_z",type=int)
    p.add_argument("family",choices=tuple(LOCATIONS))
    p.add_argument("--expect-old",action="store_true")
    args=p.parse_args()
    print(json.dumps(run(args.world,args.chunk_x,args.chunk_z,args.family,args.expect_old),indent=2))
