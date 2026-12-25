#!/usr/bin/env python3
"""Actual six smelter faces from supported guarded service treads; source-only."""
from pathlib import Path
import argparse,hashlib,struct,json
import numpy as np
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("--apply",action="store_true");a=p.parse_args()
grid=a.source/"grid.bin";src=grid.read_bytes();pal=(a.source/"palette.txt").read_text().splitlines()
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(src)=="fbb86dc816047c2d24f968aedafcf4a219552735a1f41b50f9c2f0518d177069"
V=np.frombuffer(src,dtype="<u2").copy().reshape(224,224,112);W,D,H=V.shape
def g(x,z,y):return pal[V[x,z,y]]
edits={}
def put(x,y,z,m):
 assert g(x,z,y)=="air",(x,y,z,g(x,z,y));edits[x,y,z]=m
put(162,39,74,"sandstone_stairs:facing=east")
for x in range(163,170):put(x,39,74,"stone_bricks")
for z in (71,72,73):put(169,39,z,"stone_bricks")
for x in range(169,174):put(x,39,70,"stone_bricks")
for x in range(162,170):
 for y in (38,39):put(x,y,75,"stone_bricks")
 put(x,40,75,"spruce_fence")
for x in range(170,173):put(x,39,71,"stone_bricks")
for x,z in ((170,71),(171,71),(173,71),(174,70)):put(x,40,z,"spruce_fence")
for x in (172,173):
 for z in (70,71):put(x,37,z,"stone_bricks")
for y in (37,38):put(174,y,70,"stone_bricks")
d=json.loads((a.source/"integration.json").read_text())
protected={tuple(q)for pts in d["route_support_blocks"].values()for q in pts}
protected|={tuple(c["block"])for c in d["containers"]}
for area in d["areas"].values():protected|={tuple(c["block"])for c in area["edits"]+area["spawn_feet"]}
assert not protected&set(edits)
for (x,y,z),m in edits.items():V[x,z,y]=pal.index(m)
# Reuse the original author route oracle, but on this exact in-memory raw grid
# rather than rebuilding world.py (which would discard both native corrections).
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
for x,z in ((162,72),(164,72),(166,72),(169,69),(171,69),(173,69)):
 assert g(x,z,40)=="blast_furnace:facing=south,lit=true"
 feet_z=74 if z==72 else 70
 assert (x,feet_z,39) in seen and g(x,feet_z,40)==g(x,feet_z,41)=="air"
 # Sample the actual source voxel ray to just outside the original south face.
 # The west stair is conservatively measured at both half/full block eye heights.
 for eye_y in (41.12,41.62):
  sx,sy,sz=x+.5,eye_y,feet_z+.5;ex,ey,ez=x+.5,40.5,z+1.0001
  for t in np.linspace(0,1,300):
   xx,yy,zz=map(int,(sx+t*(ex-sx),sy+t*(ey-sy),sz+t*(ez-sz)))
   assert g(xx,zz,yy)=="air",(x,z,xx,yy,zz)
 for dz in (1,2):assert g(x,z+dz,38)=="magma_block"
# Original design heat, equipment and all existing solids retained byte-for-byte.
result=V.tobytes()
assert len(edits)==53 and sha(result)=="7fa956b62397121a21c3cdd419fbe6b18f7858a0cb01ad306108de69749be3a1"
assert np.count_nonzero(V)==2361475
print("SOURCE_SMELTER_ACCESS_PATCH",sha(src),"->",sha(result),"changes",len(edits),"solids",2361475,"reachable",len(seen),"6 native face voxel rays; 102 source segments two ways")
if a.apply:grid.write_bytes(result)
