#!/usr/bin/env python3
"""Restore a supported, guarded windmill maintenance room route, source only."""
from pathlib import Path
import argparse,hashlib,struct,json
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("--apply",action="store_true");a=p.parse_args()
grid=a.source/"grid.bin";src=grid.read_bytes();pal=(a.source/"palette.txt").read_text().splitlines()
sha=lambda b:hashlib.sha256(b).hexdigest()
expected={
 "d828d501e22cb63326f5d6f092cca02a63b5ed45583bd59a1ffd24e4b3e06cd8":("52e85072dc1d941c38adc43672e984a645653700efb54ac093d9ac21e51abe0a",2361418),
 "8781d03c1503e537240c7bf2c9698567c24cfcd6937fe7c47159e15a0cb863be":("fbb86dc816047c2d24f968aedafcf4a219552735a1f41b50f9c2f0518d177069",2361422),
}
assert sha(src) in expected,"unreviewed source"
def off(q):x,y,z=q;return ((x*224+z)*112+y)*2
def read(raw,q):return pal[struct.unpack_from("<H",raw,off(q))[0]]
edits=[((53,y,131),"spruce_planks"if y==49 else"air","ladder:facing=north")for y in range(35,51)]
edits += [((52,y,132),"spruce_planks","air")for y in range(50,53)]
edits += [((x,49,130),"air","spruce_planks")for x in (52,53)]
edits += [((x,50,130),"air","spruce_fence")for x in (52,53)]
edits += [((x,50,131),"air","spruce_fence")for x in (51,54)]
d=json.loads((a.source/"integration.json").read_text())
protected={tuple(q)for pts in d["route_support_blocks"].values()for q in pts}
protected|={tuple(c["block"])for c in d["containers"]}
for area in d["areas"].values():protected|={tuple(c["block"])for c in area["edits"]+area["spawn_feet"]}
assert not protected&{q for q,_,_ in edits}
result=bytearray(src)
for q,old,new in edits:
 assert read(src,q)==old,(q,read(src,q),old)
 struct.pack_into("<H",result,off(q),pal.index(new))
for y in range(35,51):
 assert read(result,(53,y,132))in ("dark_oak_log","stripped_spruce_log","spruce_planks")
 assert read(result,(53,y,131))=="ladder:facing=north"
for x in (52,53):
 assert read(result,(x,49,130))=="spruce_planks"
 assert read(result,(x,50,130))=="spruce_fence"
 assert read(result,(x,49,131))in ("spruce_planks","ladder:facing=north")
for x in (51,54):
 assert read(result,(x,49,131))=="spruce_planks" and read(result,(x,50,131))=="spruce_fence"
assert all(read(result,(50,53,z))==read(src,(50,53,z))for z in range(132,144))
h,count=expected[sha(src)]
assert sha(result)==h and sum(v!=0 for(v,)in struct.iter_unpack("<H",result))==count
print("SOURCE_WINDMILL_ACCESS_PATCH",sha(src),"->",h,"changes",len(edits),"solids",count)
if a.apply:grid.write_bytes(result)
