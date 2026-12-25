#!/usr/bin/env python3
"""Same-source-eye verified legibility correction, no new mechanics."""
from pathlib import Path
import argparse,hashlib,json
import numpy as np
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("--apply",action="store_true");a=p.parse_args()
grid=a.source/"grid.bin";src=grid.read_bytes();pal=(a.source/"palette.txt").read_text().splitlines();sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(src)=="5e3ff4df02dab798b85ee75c3d6ef61558ec02283fcb4173d994fbd80ac1c270"
V=np.frombuffer(src,dtype="<u2").copy().reshape(224,224,112);W,D,H=V.shape
def g(x,z,y):return pal[V[x,z,y]]
edits={}
for x,y in [(96,y)for y in range(35,40)]+[(x,39)for x in (92,93,94,95,97)]+[(93,y)for y in (38,40)]:
 old=g(x,196,y);assert old!="air" and g(x,202,y)=="air"
 edits[x,y,196]="air";edits[x,y,202]=old
assert edits[93,40,202]==edits[93,38,202]=="spruce_planks"
edits[93,40,202]="spruce_stairs:facing=east";edits[93,38,202]="spruce_stairs:facing=east,half=top"
assert g(65,126,35)=="spruce_planks" and g(65,126,36)=="air";edits[65,36,126]="lantern"
assert g(96,202,34)=="smooth_red_sandstone"
d=json.loads((a.source/"integration.json").read_text())
protected={tuple(q)for pts in d["route_support_blocks"].values()for q in pts}
protected|={tuple(c["block"])for c in d["containers"]}
for area in d["areas"].values():protected|={tuple(c["block"])for c in area["edits"]+area["spawn_feet"]}
assert not protected&set(edits)
for (x,y,z),n in edits.items():V[x,z,y]=pal.index(n)
assert all(g(x,202,y)=="air"for x in range(92,96)for y in (35,36,37))
checker=(a.source/"check.py").read_text();exec(checker[checker.index("from collections"):checker.index("routes=")],globals())
seen={(91,198,34)};q=deque(seen)
while q:
 u=q.popleft()
 for n in links(u):
  if n not in seen:seen.add(n);q.append(n)
for name,pts in d["route_support_blocks"].items():
 for A,B in zip(pts,pts[1:]):
  S=(A[0],A[2],A[1]);T=(B[0],B[2],B[1]);l=int(sum(abs(x-y)for x,y in zip(S,T))*1.65+9)
  assert route(S,T,limit=l)and route(T,S,limit=l),name
for x,z,y in [(92,208,34),(63,130,34),(62,125,34),(64,125,34),(62,127,34),(64,127,34)]:assert (x,z,y)in seen
result=V.tobytes();assert sha(result)=="18bae6361712ba973602e7cc36f1fea9be4f630f14c2be110b0f4ac3f37b65b6" and np.count_nonzero(V)==2361490 and len(edits)==25
print("SOURCE_READABILITY_PATCH",sha(src),"->",sha(result),"changes",len(edits),"solids",2361490,"reachable",len(seen),"102 source segments both ways")
if a.apply:grid.write_bytes(result)
