#!/usr/bin/env python3
"""Static translated source seam, guard, path and native reference ownership."""
import sys
from pathlib import Path
R=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(R/'art/world/lost_village'))
import scene
from check_badlands_adaptive_approach import geometry
s=(R/'src/main/java/dev/riftstrata/world/lostvillage/LostVillageApproach.java').read_text()
assert 'p.offset(-6,-10,-80)'in s and 'i.adaptiveApproachEnd()+10'in s
assert 'Blocks.COBBLESTONE_STAIRS'in s and 'Blocks.COBBLESTONE.defaultBlockState()'in s

def transform(a,z,rot):return ((a,z),(143-z,a),(143-a,143-z),(z,143-a))[rot]
for x in (71,72,73):
    assert scene.g(x,24,143) in ('coarse_dirt','packed_mud')
    assert all(scene.g(x,y,143)=='air'for y in (25,26,27))
cases=0
for end in [*range(14,35),-300,-160,-96,-16,0,8,20,48,64,128,256,300]:
 for mode in (1,2,3):
  for x in range(66,78):
   if x in (69,70) and not(mode==3 and x==70):continue
   rows,nodes,last=geometry(end+10,mode,x)
   assert nodes[0]==(78,35,224,'walk') and nodes[-1]==(x,end+11,last,'walk')
   for a,y,z,kind in nodes:
      local=(a-6,y-10,z-80); assert local[2]>=144
      if kind=='ladder':
          assert rows[a,y,z][0]=='ladder' and rows[a+1,y,z][0]=='floor'
          assert (local[0]//16)==((local[0]+1)//16) or x==70
      else:
          assert rows[a,y-1,z][0] in ('floor','stairs_south','stairs_north')
          assert rows.get((a,y,z),('air',))[0] in ('air','gate')
          assert rows.get((a,y+1,z),('air',))[0]=='air'
   for r in range(4):
    for a,y,z in rows:
      aa,zz=a-6,z-80
      assert 48<=aa<80 and 144<=zz<(176 if mode==3 else 160)
      wx,wz=transform(aa,zz,r)
      assert -8<=(wx-64)//16<=8 and -8<=(wz-64)//16<=8
    cases+=1
print('LOST_VILLAGE_APPROACH_STATIC',cases,'translated all rotations, exact seam/typed guarded route/native refs; native physical movement not yet measured')
