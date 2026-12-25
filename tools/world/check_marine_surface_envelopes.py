"""Exact native sample footprint, signed rotations/offsets and legal top model; not a native run."""
from pathlib import Path
from itertools import product
R=Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world'
A=(R/'abyss/AbyssTrench.java').read_text();P=(R/'dungeon/SunkenPalaceStructure.java').read_text();W=(R/'abyss/MarineAdaptivePiece.java').read_text();L=(R/'abyss/OceanDistrictLayout.java').read_text()
assert 'for(int x=3;x<=5;x++)for(int z=7;z<=9;z++)' in A and 'cx-15+x,cz-14+z' in A
assert 'Math.min(hi,Math.max(base+48,surface-1))' in A
assert 'for(int x=0;x<5;x++)for(int z=0;z<3;z++)' in P and 'new BlockPos(x,0,z)' in P
assert 'for(int x=3;x<=5;x++)for(int z=7;z<=9;z++)out.put(local(x,y,z),water)' in W
assert 'for(int x=0;x<5;x++)for(int z=0;z<=2;z++)' in W and 'Math.min(hi,Math.max(floor+6,Math.max(sea-1,surface)))' in P
# A root center's actual native original is (center−15,center−14), the source sampler must exactly match.
assert 'at(ROOT,root,center,-15,0,-14,Rotation.NONE,upper)' in L
rot=lambda x,z,r:((x,z),(-z,x),(-x,-z),(z,-x))[r]
lo,hi,sea=-63,319,63;checked=0;cases=0
for rx,rz in ((0,0),(-456,486),(93,-112)):
 cx,cz=rx*16+8,rz*16+8
 origin=(cx-15,cz-14);root={(origin[0]+x,origin[1]+z) for x,z in product(range(3,6),range(7,10))};assert len(root)==9
 for elevated in sorted(root):
  natural={p:sea for p in root};natural[elevated]=104
  assert min(hi,max(15+48,max(natural.values())-1))==103
  natural[elevated]=320;assert min(hi,max(15+48,max(natural.values())-1))==319
  checked+=2
 for turn,front in product(range(4),(5,13)):
  for dx,dz in [(0,0)]+[(r*a,r*b) for r in (16,32,48,64,80,96) for a,b in ((1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,1),(1,-1),(-1,-1))]:
   ox,oz=rot(front-2,-9,turn);origin=cx+dx+ox,cz+dz+oz
   points={(origin[0]+rot(x,z,turn)[0],origin[1]+rot(x,z,turn)[1]) for x,z in product(range(5),range(3))};assert len(points)==15
   for elevated in points:
    natural={p:sea for p in points};natural[elevated]=104
    assert min(hi,max(40+6,max(sea-1,max(natural.values()))))==104
    natural[elevated]=320;assert min(hi,max(40+6,max(sea-1,max(natural.values()))))==319
    checked+=2
   cases+=1
print('actual source ROOT 9 columns, PALACE 15 columns; signed Palace poses',cases,'individual ridge/cap checks',checked)
