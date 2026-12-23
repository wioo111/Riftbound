"""Independent exact discrete oracle; no Java/game, does not substitute native event acceptance."""
import math,json
from pathlib import Path
R=24
disc={(x,z)for x in range(-R,R+1)for z in range(-R,R+1)if x*x+z*z<=R*R}
oracle={(a-c,b-d)for a,b in disc for c,d in disc}
def candidate(dx,dy,dz):
 if abs(dx)>48 or abs(dz)>48 or abs(dy)>24 or dx*dx+dz*dz>48**2:return False
 for u in range(max(-R,dx-R),min(R,dx+R)+1):
  v=u-dx
  if abs(dz)<=math.isqrt(R*R-u*u)+math.isqrt(R*R-v*v):return True
 return False
count=0;continuous_false=[]
for dx in range(-49,50):
 for dz in range(-49,50):
  for dy in (-25,-24,-1,0,1,24,25):
   expect=(dx,dz)in oracle and abs(dy)<=24
   assert candidate(dx,dy,dz)==expect,(dx,dy,dz)
   count+=1
  if dx*dx+dz*dz<=48**2 and (dx,dz) not in oracle:continuous_false.append([dx,dz])
for x,z in ((2**31-1,-2**31),(-2**31,2**31-1)):
 assert not candidate(x,0,z)
report={'disc_blocks':len(disc),'overlap_displacements':len(oracle),'tested_offsets_vertical_edges':count,'continuous_false_count':len(continuous_false),'examples':[[33,34],[7,47]],'touching_axis48':candidate(48,0,0),'independent_axis49':not candidate(49,0,0),'independent_vertical25':not candidate(0,25,0),'concrete_overlap25':candidate(25,0,0),'no_world_scan':True,'scope':'exact independent integer geometry only; Java/Forge not executed'}
print(json.dumps(report,indent=2))
