"""Read existing Far Rift FULL chunks to find safe natural-whale approach candidates.

Usage: python tools/world/scout_sky_whale.py WORLD
Requires nbtlib and its standard dependencies; never mutates or loads a world.
"""
from pathlib import Path
import gzip
from io import BytesIO
import json
import struct
import sys
import zlib
import nbtlib

def chunks(world):
    for file in sorted((world/"dimensions/riftstrata/far_rift/region").glob("*.mca")):
        with file.open("rb") as f:
            table=f.read(4096)
            for i in range(0,len(table)-3,4):
                off=int.from_bytes(table[i:i+3],"big")
                if off<2: continue
                f.seek(off*4096)
                header=f.read(5)
                if len(header)!=5: continue
                n,typ=struct.unpack(">IB",header)
                if not 1<n<=table[i+3]*4096-4 or typ not in (1,2,3): continue
                payload=f.read(n-1)
                c=nbtlib.File.parse(BytesIO({1:gzip.decompress,2:zlib.decompress,3:bytes}[typ](payload)))
                if str(c.get("Status","")) in ("full","minecraft:full"): yield c

AIR={"minecraft:air","minecraft:cave_air","minecraft:void_air"}
FOOTING={"minecraft:end_stone","minecraft:smooth_basalt"}
top={}
full=0
if len(sys.argv)!=2:
    raise SystemExit("usage: scout_sky_whale.py <closed test world>")
world=Path(sys.argv[1])
if not (world/"dimensions/riftstrata/far_rift/region").is_dir():
    raise SystemExit("no saved Far Rift regions")
for c in chunks(world):
    full+=1
    cx,cz=int(c["xPos"])*16,int(c["zPos"])*16
    for s in sorted(c.get("sections",[]),key=lambda b:int(b["Y"]),reverse=True):
        y0=int(s["Y"])*16
        state=s.get("block_states")
        if not state: continue
        palette=[str(a["Name"]) for a in state["palette"]]
        if all(a in AIR for a in palette): continue
        bits=max(4,(len(palette)-1).bit_length())
        mask=(1<<bits)-1
        per_word=64//bits
        data=state.get("data",[])
        for lz in range(16):
            for lx in range(16):
                k=cx+lx,cz+lz
                if k in top: continue
                for ly in range(15,-1,-1):
                    i=(ly<<8)|(lz<<4)|lx
                    state_i=0 if len(palette)==1 else (int(data[i//per_word])>>((i%per_word)*bits))&mask
                    if palette[state_i] not in AIR:
                        top[k]=(y0+ly,palette[state_i]);break
candidates=[]
for (x,z),(y,block) in sorted(top.items()):
    if block in FOOTING and all(any(top.get((x+dx,z+dz))==(y,b) for b in FOOTING)
                                  for dx in range(-3,4) for dz in range(-3,4)):
        candidates.append((x,y+1,z))
print(json.dumps({"FULL":full,"solid_columns":len(top),"flat_7x7_eligible":len(candidates),
  "near_origin":sorted(candidates,key=lambda p:p[0]**2+p[2]**2)[:10],
  "limits":"saved geometry only, not a boss spawn, encounter activation, flight or survival test"},indent=2))
