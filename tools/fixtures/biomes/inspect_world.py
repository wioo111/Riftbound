"""Offline Anvil QA for disposable worlds; does not start Minecraft or write saves."""
from collections import Counter
from pathlib import Path
import argparse
import json
import sys

# Reuse the region reader in the existing Ancient fixture, no dependency reinstallation.
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"ancient"))
from verify_natural import Regions

TARGETS=("riftstrata:corruption","riftstrata:crimson")
SITES=("riftstrata:corruption_rift","riftstrata:crimson_nest")
MARKERS={
    SITES[0]: ((15,2,13,"riftstrata:corruption_seal"),(10,23,7,"minecraft:ladder")),
    SITES[1]: ((15,5,15,"minecraft:chiseled_red_sandstone"),(8,21,10,"minecraft:ladder"),
                (22,21,20,"minecraft:ladder"),(6,6,13,"minecraft:chest")),
}
ROTS={"NONE":lambda x,z:(x,z),"CLOCKWISE_90":lambda x,z:(-z,x),
      "CLOCKWISE_180":lambda x,z:(-x,-z),"COUNTERCLOCKWISE_90":lambda x,z:(z,-x)}


def full(chunk):
    return chunk is not None and str(chunk.get("Status", "")).split(":")[-1]=="full"


def decode_biomes(chunk,cx,cz):
    for sec in chunk["sections"]:
        if "biomes" not in sec: continue
        data=sec["biomes"]
        p=list(map(str,data["palette"]))
        assert p
        bits=max(1,(len(p)-1).bit_length())
        packed=[] if len(p)==1 else data["data"]
        per=64//bits
        for i in range(64):
            index=0 if not len(packed) else (int(packed[i//per])>>((i%per)*bits))&((1<<bits)-1)
            yield (cx*4+i%4,int(sec["Y"])*4+i//16,cz*4+(i//4)%4),p[index]


def anchor_structure(reg,cx,cz,name):
    hits=[]
    for x in range(cx-2,cx+3):
        for z in range(cz-2,cz+3):
            chunk=reg.chunk(x,z)
            if not full(chunk): continue
            start=chunk.get("structures",{}).get("starts",{}).get(name)
            if start and str(start.get("id"))==name:
                hits.append((x,z,start))
    assert len(hits)==1,(name,len(hits))
    x,z,start=hits[0]
    assert [x,z]==[int(start["ChunkX"]),int(start["ChunkZ"])]
    piece,=start["Children"]
    template=str(piece["pool_element"]["location"])
    if name==SITES[1]: assert template.endswith(("nest_deep_0","nest_deep_1")),template
    rotation=ROTS[str(piece["rotation"]).upper()]
    ax,ay,az=(int(piece["Pos"+key]) for key in "XYZ")
    snapshots=[]
    for px,py,pz,wanted in MARKERS[name]:
        ox,oz=rotation(px,pz)
        pt=(ox+ax,py+ay,oz+az)
        actual=reg.block_state(*pt)
        assert actual is not None and actual["Name"]==wanted,(pt,actual,wanted)
        snapshots.append({"position":pt,"state":actual})
    if name==SITES[1]:
        # Core marker is the floor. The actual standing position must satisfy the old summon threshold.
        mx,my,mz=snapshots[0]["position"]
        assert my+1<=35,(mx,my+1,mz)
        assert reg.block(mx,my+10,mz) not in (None,"minecraft:air"),"Missing arena ceiling"
    return {"start_chunk":[x,z],"template":template,"origin":[ax,ay,az],"markers":snapshots}


def inspect(world,kind,x,z):
    assert (world/".riftstrata-biome-qa").is_file(),"Not a dedicated biome QA world"
    reg=Regions(world/"region")
    cx,cz=x//16,z//16
    allcells={}
    for a in range(cx-3,cx+4):
        for b in range(cz-3,cz+4):
            chunk=reg.chunk(a,b)
            assert full(chunk),f"Missing saved FULL chunk {a,b}"
            for pos,id in decode_biomes(chunk,a,b): allcells[pos]=id
    wanted=TARGETS[kind]
    cells={p for p,id in allcells.items() if wanted==id}
    assert cells,f"Registered {wanted} failed to save any quart-cell footprint around {x,z}"
    assert max(p[1] for p in cells)<=13 and min(p[1] for p in cells)>=-13,"Outside authorized deep range"
    summaries={}
    for h in (-12,-8,-4,0,4,8,12):
        row=[((u,w),id) for (u,v,w),id in allcells.items() if v==h]
        summaries[h*4]={"cells":len(row),"target_cells":sum(id==wanted for _,id in row),
                         "target_fraction":sum(id==wanted for _,id in row)/max(1,len(row))}
    boundary={}
    for qx in min(p[0] for p in cells),max(p[0] for p in cells):
        for d in (-1,0,1):
            boundary[qx*4+d*4]=sum(p[0]==qx+d for p in cells)
    return {"footprint_blocks":[[min(p[i] for p in cells)*4,max(p[i] for p in cells)*4+3] for i in range(3)],
            "total_target_quart_cells":len(cells),"sampled_full_chunks":49,
            "sampled_palette_histogram":dict(Counter(allcells.values())),
            "slices":summaries,"x_boundary_counts":boundary,
            "structure":anchor_structure(reg,cx,cz,SITES[kind]),
            "strongest_sample":min(cells,key=lambda p:abs(p[1])+abs(p[0]-x//4)+abs(p[2]-z//4))}


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("world",type=Path)
    parser.add_argument("kind",choices=("corruption","crimson"))
    parser.add_argument("locate_x",type=int)
    parser.add_argument("locate_z",type=int)
    args=parser.parse_args()
    print(json.dumps(inspect(args.world,("corruption","crimson").index(args.kind),args.locate_x,args.locate_z),indent=2))


if __name__=="__main__": main()
