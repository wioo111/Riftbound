#!/usr/bin/env python3
"""Read actual final source NBT, exact wing identities, protected gates and real new architecture."""
from pathlib import Path
import json,gzip,hashlib,re,sys
from itertools import product
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
from generate_far_rift_realm import FLOORS
C=json.loads((R/'docs/world/reshape/far-rift-realm-contract.json').read_text())
j=(R/'src/main/java/dev/riftstrata/world/reshape/FloatingDistrictWing.java').read_text()
def xyz(s):return tuple(map(int,s.split(',')))
native=[(a,xyz(b),xyz(c))for a,b,c in re.findall(r'new FloatingDistrictWing\("([^"]+)",new BlockPos\(([^)]+)\),new Vec3i\(([^)]+)\)\)',j)]
assert native==[(m['asset'],tuple(m['offset']),tuple(m['size']))for m in C['modules']]
gates={
  'north_harbor':[(31,-21,0,1),(55,-35,1,0),(7,-40,-1,0),(31,-60,0,-1)],
  'northeast_observatory':[(72,-35,-1,0),(96,-10,0,1)],
  'east_broken_court':[(96,18,0,-1),(96,68,0,1)],
  'southeast_foundry':[(96,83,0,-1),(71,102,-1,0)],
  'south_waypoint':[(31,85,0,-1),(56,102,1,0),(3,102,-1,0),(31,124,0,1)],
  'southwest_refuge':[(-14,102,1,0),(-35,83,0,-1)],
  'west_crystal_garden':[(-35,18,0,-1),(-35,65,0,1)],
  'northwest_watch':[(-35,-12,0,1),(-13,-40,1,0)]}
protected=0;total={};new=[]
for m in C['modules']:
 p=D/'structures'/f'{m["asset"].split(":",1)[1]}.nbt';raw=p.read_bytes();plain=gzip.decompress(raw)
 assert hashlib.sha256(raw).hexdigest()==m['sha256']and hashlib.sha256(plain).hexdigest()==m['rawSha256']
 n=nbt_lite(plain);assert n['size']==m['size']and len(n['blocks'])==m['rows']
 rows={tuple(a+b for a,b in zip(row['pos'],m['offset'])):n['palette'][row['state']]['Name'].split(':')[1]for row in n['blocks']}
 assert not rows.keys()&total.keys();total.update(rows)
 name=m['asset'].split('/')[-1]
 for x,z,dx,dz in gates.get(name,[]):
  y=m['nodes'][f'gate_{x}_{z}'][1]-1
  for a,l in product(range(3),range(-2,3)):
   u=x-dx*a-dz*l;v=z-dz*a+dx*l
   assert rows[u,y,v]in FLOORS
   if abs(l)==2:assert rows[u,y+1,v]=='dark_oak_fence';protected+=1
   else:assert all(rows[u,y+h,v]=='air'for h in (1,2,3))
 for label in ('moored cargo deck','meridian sightline','covered west lookout','covered east lookout'):
  if label not in m['nodes']:continue
  x,y,z=m['nodes'][label];assert rows[x,y-1,z]in FLOORS and all(rows[x,y+h,z]=='air'for h in range(3));new.append(label)
assert protected==120 and len(new)==4
for x,z in ((46,-54),(48,-52)):
 assert total[x,13,z]=='air'and total[x,10,z]=='dark_oak_fence'and total[x,9,z]=='dark_oak_planks'
# Structural connection of the cargo mast, meridian arch and actual
# enclosed lookout roof. Every proof reads original final serialized voxels.
assert all(total[35,y,-47]=='stripped_dark_oak_log'for y in range(16,23))
instrument={(x,y)for x in range(96,107)for y in range(30,37)if total.get((x,y,-22))in ('cut_copper','chiseled_deepslate','amethyst_block')}
todo=[(96,30)];seen=set(todo)
while todo:
 x,y=todo.pop()
 for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)):
  q=x+dx,y+dy
  if q in instrument and q not in seen:seen.add(q);todo.append(q)
assert instrument==seen and (106,30)in seen and (101,35)in seen
for p in ((-38,35,-26),(-28,35,-26)):assert total[p]=='polished_blackstone_bricks'
for x,z in ((-39,-30),(-27,-30),(-39,-25),(-27,-25)):
 assert all(total[x,y,z]in ('polished_blackstone_bricks','chiseled_deepslate')for y in range(16,30))
print(json.dumps(dict(scope='static final actual NBT, not native camera',modules=len(C['modules']),guardedArrivalCells=protected,realNewNodes=new,nativeWingExact=True,continuousMeridianCells=len(seen)),indent=2))
