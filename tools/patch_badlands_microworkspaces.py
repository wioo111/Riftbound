#!/usr/bin/env python3
"""Exact authored #331 work details, no new loot, entities, or route gates.
Source-only: native weighted plates, chest interaction and player collision
need independent actual gameplay tests.
"""
from pathlib import Path
import argparse,hashlib,json
import numpy as np
p=argparse.ArgumentParser();p.add_argument("source",type=Path);p.add_argument("--apply",action="store_true");a=p.parse_args()
grid=a.source/"grid.bin";palfile=a.source/"palette.txt";src=grid.read_bytes();pal=palfile.read_text().splitlines()
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(src)=="9df1b75c760c0230e0cf49adecbafa8ca65c0795e1e2aad3e23c9c4be8e4a568"
original_palette=pal.copy()
V=np.frombuffer(src,dtype="<u2").copy().reshape(224,224,112);W,D,H=V.shape
def g(x,z,y):return pal[V[x,z,y]]
edits={}
def put(x,y,z,old,new):
 assert g(x,z,y)==old,(x,y,z,g(x,z,y),old)
 assert (x,y,z) not in edits
 edits[x,y,z]=old,new
def air(x,y,z,new):put(x,y,z,"air",new)
# #15 Original counter, genuine brass-pan balance with two native weighted
# pressure plates. These stock plates respond to item weight; no new GUI,
# redstone connection, reward, or claimed custom weighing mechanic.
for x in (62,64):
 air(x,36,126,"light_weighted_pressure_plate");air(x,37,126,"chain")
for y in (36,37):air(63,y,126,"dark_oak_fence")
for x in (62,63,64):air(x,38,126,"stripped_spruce_log:axis=x")
# #03 Weathered direction board pointing west towards first real wagon.
# Three-block head clearance under the timber pointer before the town.
for y in range(35,40):air(96,y,196,"dark_oak_log")
for x in (92,93,94,95,97):air(x,39,196,"stripped_spruce_log:axis=x")
for y in (38,40):air(93,y,196,"spruce_planks")
# #11 Turn the existing two-high privacy rail into a physical three-wide
# complaint counter. Two original ends remain, true staff/visitor sides
# and the existing central custody opening stay intact.
for x in (132,133,134):put(x,39,95,"spruce_planks","air")
for x in (131,135):
 for y in (40,41):air(x,y,95,"stripped_spruce_log")
for x in (132,133,134):air(x,41,95,"dark_oak_log:axis=x")
# #28 Carve a small L-shaped real cargo recess between two original timber
# posts, retaining the upper terrain and old passage. Two ordinary bales
# express different trade supplies, not an additional loot container.
for x,z in [(113,110),(113,111),(114,111),(113,112),(114,112)]:
 for y,old in ((25,"orange_terracotta"),(26,"red_sandstone")):
  put(x,y,z,old,"air" if z<112 or y==26 else ("hay_block" if x==113 else "white_wool"))
for x in (112,114):
 for y,old in ((25,"orange_terracotta"),(26,"red_sandstone")):put(x,y,110,old,"dark_oak_planks")
put(113,27,110,"smooth_red_sandstone","stripped_spruce_log:axis=x")
d=json.loads((a.source/"integration.json").read_text())
protected={tuple(q)for pts in d["route_support_blocks"].values()for q in pts}
protected|={tuple(c["block"])for c in d["containers"]}
for area in d["areas"].values():protected|={tuple(c["block"])for c in area["edits"]+area["spawn_feet"]}
assert not protected&set(edits)
for (x,y,z),(old,new) in edits.items():
 if new not in pal:pal.append(new)
 V[x,z,y]=pal.index(new)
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
for x,y,z in [(62,34,125),(64,34,125),(62,34,127),(64,34,127),
              (132,37,94),(133,37,94),(132,37,96),(133,37,96),
              (113,24,110),(113,24,111),(114,24,111)]:
 assert (x,z,y) in seen and g(x,z,y+1)==g(x,z,y+2)=="air",(x,y,z)
assert len(route((113,108,24),(114,111,24))) and len(route((114,111,24),(113,108,24)))
assert all(g(x,126,35)=="spruce_planks"for x in (62,63,64))
assert all(g(x,196,y)=="air"for x in range(92,96)for y in (35,36,37))
assert all(g(x,95,38)=="spruce_planks"for x in (132,133,134))
assert all(g(x,z,27)=="smooth_red_sandstone"for x in (113,114)for z in (111,112))
assert pal==original_palette+["light_weighted_pressure_plate"]
result=V.tobytes()
assert sha(result)=="5e3ff4df02dab798b85ee75c3d6ef61558ec02283fcb4173d994fbd80ac1c270" and len(edits)==46 and np.count_nonzero(V)==2361489
print("SOURCE_MICROWORKSPACES_PATCH",sha(src),"->",sha(result),"changes",len(edits),"solids",np.count_nonzero(V),"reachable",len(seen),"102 source segments both ways")
if a.apply:
 grid.write_bytes(result);palfile.write_bytes(("\n".join(pal)+"\n").encode())
