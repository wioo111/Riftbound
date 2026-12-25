#!/usr/bin/env python3
"""Repair a real independent freight-yard T turnout without disturbing the through rail.
Source-only; exact native cart movement and neighbor redstone update remain untested.
Run on an isolated exact 533b9dd9 source with --apply, then regenerate production tiles.
"""
from pathlib import Path
import argparse, hashlib, struct, json
p=argparse.ArgumentParser()
p.add_argument("source",type=Path)
p.add_argument("--apply",action="store_true")
a=p.parse_args()
root=a.source
grid=root/"grid.bin";palette=root/"palette.txt";index=root/"integration.json"
src=grid.read_bytes(); pal0=palette.read_bytes(); names=pal0.decode().splitlines()
assert len(src)==224*224*112*2 and names[0]=="air"
next_names=names.copy()
changes=[((148,39,57),"rail:shape=east_west","rail:shape=north_west"),
 *(( (148,39,z),"air","rail:shape=north_south") for z in (54,55,56)),
 ((148,39,53),"air","dark_oak_log"),
 ((151,39,57),"rail:shape=east_west","dark_oak_log"),
 ((148,39,58),"air","lever:face=floor,facing=east"),
 ((152,39,59),"rail:shape=north_south","air")]
d=json.loads(index.read_text())
protected={tuple(q) for pts in d["route_support_blocks"].values() for q in pts}
protected|={tuple(c["block"]) for c in d["containers"]}
for area in d["areas"].values():
 protected|={tuple(c["block"]) for c in area["edits"]+area["spawn_feet"]}
assert not protected & {q for q,_,_ in changes}
def offset(q):x,y,z=q;return ((x*224+z)*112+y)*2
def read(raw,nms,q):return nms[struct.unpack_from("<H",raw,offset(q))[0]]
result=bytearray(src)
for q,old,new in changes:
 assert read(src,names,q)==old,(q,read(src,names,q),old)
 if new not in next_names:next_names.append(new)
 struct.pack_into("<H",result,offset(q),next_names.index(new))
for x,z in [(148,z)for z in range(54,58)]+[(x,57)for x in range(143,151)]:
 assert read(result,next_names,(x,38,z))=="spruce_planks"
 assert all(read(result,next_names,(x,y,z))=="air"for y in (40,41))
assert read(result,next_names,(148,38,58))=="red_sand"
assert read(result,next_names,(142,39,57))=="spruce_fence"
for x in range(224):
 for y in range(112):
  assert read(src,names,(x,y,60))==read(result,next_names,(x,y,60))
assert read(result,next_names,(152,39,57))==read(result,next_names,(152,39,58))=="air"
assert len(next_names)==len(names)+1
sha=lambda b:hashlib.sha256(b).hexdigest()
# Exact original source pin; target branch already includes both native dead-bush fixes.
assert sha(result)=="8781d03c1503e537240c7bf2c9698567c24cfcd6937fe7c47159e15a0cb863be"
assert sum(v!=0 for (v,) in struct.iter_unpack("<H",result))==2361404
print("SOURCE_TURNOUT_PATCH",sha(src),"->",sha(result),"changes",len(changes),"solids",2361404)
if a.apply:
 grid.write_bytes(result)
 palette.write_bytes(("\n".join(next_names)+"\n").encode())
