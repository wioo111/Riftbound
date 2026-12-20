"""Rebuild the existing collapsed palace's side passage on a structure fixture only."""
import argparse
from copy import deepcopy
import gzip
import io
from pathlib import Path

import nbtlib

ROUTE = ([(8,z) for z in range(3)] + [(x,2) for x in range(9,12)]
         + [(11,z) for z in range(3,17)] + [(x,16) for x in range(10,7,-1)]
         + [(8,z) for z in range(17,19)])
REMOVE = {(11,1,6),(11,2,6)}
BARREL_AT=(11,1,12)
BARREL_TO=(10,1,12)

def key(record):
    return tuple(map(int,record["pos"]))

def changed(template):
    if list(template["size"])!=[17,14,19] or template["entities"]:
        raise ValueError("Not the expected entity-free palace structure")
    pal=[str(x["Name"]) for x in template["palette"]]
    if pal.count("minecraft:smooth_basalt")!=1:
        raise ValueError("Missing unique basalt")
    basalt=pal.index("minecraft:smooth_basalt")
    records={key(b):b for b in template["blocks"]}
    if len(records)!=len(template["blocks"]):
        raise ValueError("Duplicate block positions")
    if len(set(ROUTE))!=25:
        raise ValueError("Unexpected route")
    if "palettes" in template:
        raise ValueError("Unsupported structure layout")
    missing=[(x,0,z) for x,z in ROUTE if (x,0,z) not in records]
    if any(pal[int(records[(x,0,z)]["state"])]!="minecraft:smooth_basalt"
           for x,z in ROUTE if (x,0,z) in records):
        raise ValueError("Unsafe non-basalt route floor")
    has_block={p for x,z in ROUTE for p in ((x,1,z),(x,2,z)) if p in records}
    if not missing and not has_block and BARREL_TO in records:
        return template # Idempotent when already authored; old assets are never opened as worlds.
    if len(missing)!=18 or has_block!=REMOVE|{BARREL_AT} or BARREL_TO in records:
        raise ValueError("Unexpected floor, rubble or barrel: no output")
    if any(pal[int(records[p]["state"])]!="minecraft:cracked_polished_blackstone_bricks" or "nbt" in records[p]
           for p in REMOVE):
        raise ValueError("Unexpected rubble: no output")
    barrel=records[BARREL_AT]
    if pal[int(barrel["state"])]!="minecraft:barrel" or barrel.get("nbt",{}).get("LootTable")!="minecraft:chests/stronghold_corridor":
        raise ValueError("Unexpected reward container: no output")
    if pal[int(records[(BARREL_TO[0],0,BARREL_TO[2])]["state"])]!="minecraft:smooth_basalt":
        raise ValueError("Missing stationary support for barrel")
    out=deepcopy(template)
    new=[]
    for b in out["blocks"]:
        p=key(b)
        if p in REMOVE: continue
        if p==BARREL_AT: b["pos"]=nbtlib.List[nbtlib.Int](BARREL_TO)
        new.append(b)
    for p in missing:
        new.append(nbtlib.Compound({"pos":nbtlib.List[nbtlib.Int](p),"state":nbtlib.Int(basalt)}))
    if len(new)!=80:
        raise ValueError("Unexpected block count")
    out["blocks"]=nbtlib.List[nbtlib.Compound](new)
    return out

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("source",type=Path)
    p.add_argument("new_output",type=Path)
    a=p.parse_args()
    if a.new_output.resolve()==a.source.resolve() or a.new_output.exists():
        p.error("output must be a new file beside a closed test structure; no overwrites")
    result=changed(nbtlib.load(a.source))
    uncompressed=io.BytesIO()
    result.write(uncompressed,byteorder="big")
    with a.new_output.open("xb") as f:
        f.write(gzip.compress(uncompressed.getvalue(),mtime=0))
    print("Palace authored route: 25 clear cells, 67 supported floor cells to require at natural generation, original loot preserved")

if __name__=="__main__":
    main()
