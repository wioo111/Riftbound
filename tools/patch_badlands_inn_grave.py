#!/usr/bin/env python3
"""Create the missing inn check-in desk and one genuine lowered grave, source-only."""
from pathlib import Path
import argparse,hashlib,json
import numpy as np
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("--apply",action="store_true");a=p.parse_args()
grid=a.source/"grid.bin";src=grid.read_bytes();pal=(a.source/"palette.txt").read_text().splitlines()
sha=lambda b:hashlib.sha256(b).hexdigest()
expected={
 "fbb86dc816047c2d24f968aedafcf4a219552735a1f41b50f9c2f0518d177069":("c1949fbf7e7582a5be2c79581a3ee57deba81ac226dcf43e8a85e393aa136a09",2361419),
 "7fa956b62397121a21c3cdd419fbe6b18f7858a0cb01ad306108de69749be3a1":("9df1b75c760c0230e0cf49adecbafa8ca65c0795e1e2aad3e23c9c4be8e4a568",2361472),
}
assert sha(src) in expected
V=np.frombuffer(src,dtype="<u2").copy().reshape(224,224,112);W,D,H=V.shape
def g(x,z,y):return pal[V[x,z,y]]
edits={}
for x in (55,56):
 for z in (77,78):edits[x,41,z]=("coarse_dirt","air")
 edits[x,40,78]=("red_sandstone","stone_brick_stairs:facing=south")
 edits[x,40,77]=("red_sandstone","air")
 edits[x,39,77]=("red_sandstone","stone_bricks")
 edits[x,41,79]=("packed_mud","stone_brick_stairs:facing=south")
for x in (130,131):edits[x,35,141]=("air","dark_oak_planks")
edits[131,36,141]=("air","lectern:facing=south")
d=json.loads((a.source/"integration.json").read_text())
protected={tuple(q)for pts in d["route_support_blocks"].values()for q in pts}
protected|={tuple(c["block"])for c in d["containers"]}
for area in d["areas"].values():protected|={tuple(c["block"])for c in area["edits"]+area["spawn_feet"]}
assert not protected&set(edits)
tombstone=tuple(g(55,76,y) for y in (42,43,44))
for (x,y,z),(old,new) in edits.items():
 assert g(x,z,y)==old,(x,y,z,g(x,z,y),old)
 V[x,z,y]=pal.index(new)
assert tuple(g(55,76,y) for y in (42,43,44))==tombstone
checker=(a.source/"check.py").read_text()
exec(checker[checker.index("from collections"):checker.index("routes=")],globals())
seen={(91,198,34)};q=deque(seen)
while q:
 u=q.popleft()
 for n in links(u):
  if n not in seen:seen.add(n);q.append(n)
for name,pts in d["route_support_blocks"].items():
 for A,B in zip(pts,pts[1:]):
  S=(A[0],A[2],A[1]);T=(B[0],B[2],B[1]);l=int(sum(abs(x-y)for x,y in zip(S,T))*1.65+9)
  assert route(S,T,limit=l)and route(T,S,limit=l),name
for x,y,z in [(55,39,77),(56,39,77),(55,40,78),(56,40,78),(130,34,140),(131,34,140),(130,34,142),(131,34,142),(132,34,141)]:
 assert (x,z,y) in seen and g(x,z,y+1)==g(x,z,y+2)=="air"
for x in (55,56):
 assert len(route((x,80,41),(x,77,39)))==4 and len(route((x,77,39),(x,80,41)))==4
result=V.tobytes();h,count=expected[sha(src)]
assert sha(result)==h and np.count_nonzero(V)==count and len(edits)==15
print("SOURCE_INN_GRAVE_PATCH",sha(src),"->",h,"changes",len(edits),"solids",count,"reachable",len(seen),"102 source segments both ways")
if a.apply:grid.write_bytes(result)
