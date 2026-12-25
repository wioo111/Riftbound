#!/usr/bin/env python3
"""Exact source-backed shallow dungeon route check (not native acceptance)."""
from pathlib import Path
import gzip,sys,itertools,json
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
j=R/'src/main/java/dev/riftstrata/world'
piece=(j/'reshape/AdaptiveSurfacePiece.java').read_text();helper=(j/'reshape/AdaptiveBuriedSites.java').read_text()
assert 'if(!family.buried())for(int y=cut' in piece and 'if(!family.buried())for(int y=bottom' in piece
assert 'rootOrigin(r,turn)' in piece and 'rootOrigin(root,getRotation())' in piece
assert 'survey.checkStock' in helper and 'survey.checkDirected' in helper and 'SurfaceRoute.adapt' in helper
assets=[('expansion_prison_extended_0',9,7,33,10,5255,6),('expansion_prison_extended_1',14,7,33,10,5255,6),('expansion_corrupt_altar_0',5,13,19,17,5263,0),('expansion_corrupt_altar_1',13,13,19,17,5263,0),('library_courtyard_0',9,7,19,8,3496,1),('library_courtyard_1',14,7,19,8,3496,1)]
def rot(x,z,r):return [(x,z),(-z,x),(-x,-z),(z,-x)][r]
report=[];cases=0
assert 'if(!family.mine()&&highest' in piece and 'routeCells(route,family)' in piece and 'exact former mine side opening' in piece
for name,front,deck,w,h,n,residents in assets:
 a=nbt_lite(gzip.decompress((D/'structures/ancient'/f'{name}.nbt').read_bytes()))
 assert a['size']==[w,h,23] and len(a['blocks'])==n and len(a['entities'])==residents
 rows={tuple(b['pos']):a['palette'][b['state']]['Name']for b in a['blocks']}
 if 'library' in name:
  assert rows[(front,deck,0)]=='minecraft:deepslate_bricks' and rows[(front,deck,1)]=='minecraft:deepslate_brick_stairs'
 else:
  assert rows[(front,deck,0)]=='minecraft:polished_deepslate'
  for y in (deck+1,deck+2):assert rows[(front,y,0)]=='minecraft:air'
 for r in range(4):
  dx,dz=rot(-front,1,r)
  for rx,rz in ((-177,-469),(0,0),(17,-81)):
   ox,oz=(16*rx-1,16*rz+2) if 'library' in name else (16*rx+8+dx,16*rz+8+dz)
   world=lambda x,z:(ox+rot(x,z,r)[0],oz+rot(x,z,r)[1])
   if 'library' not in name:assert world(front,-1)==(16*rx+8,16*rz+8)
   source={world(x,z)for x,y,z in rows}
   exterior={world(x,z)for x in range(front-1,front+2)for z in range(-25,0)}
   assert not source&exterior
   assert max(max(abs(x//16-rx),abs(z//16-rz))for x,z in source|exterior)<=4
   cases+=1
 report.append({'asset':name,'rows':n,'resident':residents,'front':front,'deck':deck,'loot':sum('LootTable'in b.get('nbt',{}) for b in a['blocks'])})
for arm,front in [(0,8),(1,12)]:
 name=f'expansion_mine_{arm}';a=nbt_lite(gzip.decompress((D/'structures/ancient'/f'{name}.nbt').read_bytes()))
 assert a['size']==[19,12,23] and len(a['blocks'])==5244 and len(a['entities'])==1
 rows={tuple(b['pos']):a['palette'][b['state']]['Name']for b in a['blocks']}
 for x in range(front-1,front+2):
  for y in (1,2):assert rows[(x,y,0)]=='minecraft:air'
 for x in (7,8,9):
  for y in (1,2):assert rows[(x,y,22)]=='minecraft:air'
 if arm==0:
  for z in (14,15):
   for y in range(4):assert rows[(18,y,z)]=='minecraft:deepslate_bricks'
   for y in (1,2):assert rows[(17,y,z)]=='minecraft:air'
 for r in range(4):
  source={rot(x,z,r)for x,y,z in rows}
  zones=[{rot(x,z,r)for x in range(front-2,front+3)for z in range(-25,0)}, {rot(x,z,r)for x in range(6,11)for z in range(23,48)}]
  if arm==0:zones.append({rot(x,z,r)for x in range(19,44)for z in range(13,18)})
  for zone in zones:assert not source&zone
  for i in range(len(zones)):
   for k in range(i):assert not zones[i]&zones[k]
  cases+=3
 report.append({'asset':name,'rows':len(rows),'resident':1,'routes':len(zones),'loot':sum('LootTable'in b.get('nbt',{})for b in a['blocks'])})
for arm,front in [(0,5),(1,13)]:
 name=f'expansion_ice_temple_{arm}';a=nbt_lite(gzip.decompress((D/'structures/ancient'/f'{name}.nbt').read_bytes()))
 assert a['size']==[19,12,23] and len(a['blocks'])==5244 and not a['entities']
 rows={tuple(b['pos']):a['palette'][b['state']]['Name']for b in a['blocks']}
 for x,z in [(front,0),(9,22)]:
  for lane in (-1,0,1):
   assert rows[(x+lane,0,z)]=='minecraft:packed_ice'
   for y in (1,2):assert rows[(x+lane,y,z)]=='minecraft:air'
 for r in range(4):
  source={rot(x,z,r)for x,y,z in rows}
  a1={rot(x,z,r)for x in range(front-1,front+2)for z in range(-25,0)}
  a2={rot(x,z,r)for x in range(8,11)for z in range(23,48)}
  assert not source&a1 and not source&a2 and not a1&a2
  cases+=3
 report.append({'asset':name,'rows':len(rows),'resident':0,'routes':2,'loot':sum('LootTable'in b.get('nbt',{})for b in a['blocks'])})
for arm,x in [(0,2),(1,9)]:
 name=f'micro_ice_temple_{arm}';a=nbt_lite(gzip.decompress((D/'structures/ancient'/f'{name}.nbt').read_bytes()))
 assert a['size']==[11,6,6] and len(a['blocks'])==266 and not a['entities']
 rows={tuple(b['pos']):a['palette'][b['state']]for b in a['blocks']}
 for y in range(1,6):assert rows[(x,y,3)]['Name']=='minecraft:ladder'
 assert rows[(x,5,3)]['Properties']['facing']==('east' if arm==0 else 'south')
 for z in range(5):
  for u in range(x-1,x+2):
   if (u,z)!=(x,3):assert (u,5,z)not in rows
   assert all((u,y,z)not in rows for y in (6,7,8))
 back=(x-1,4,3) if arm==0 else (x,4,2);assert back not in rows
 if arm==1:
  assert rows[(x,1,2)]['Name']==rows[(x,2,2)]['Name']=='minecraft:air'
  assert 'new BlockPos(x,1,2)' in piece and 'new BlockPos(x,2,2)' in piece
 for r in range(4):
  source={rot(u,z,r)for u,y,z in rows};outside={rot(u,z,r)for u in range(x-1,x+2)for z in range(-25,0)}
  assert not source&outside;cases+=3
 report.append({'asset':name,'rows':len(rows),'resident':0,'routes':1,'loot':sum('LootTable'in b.get('nbt',{})for b in a['blocks'])})
for name,size,count,y,heads in [
 ('rift_0',[31,28,25],7658,25,[(10,7,1,0),(20,16,-1,0)]),
 ('rift_1',[31,28,25],7563,25,[(10,7,1,0),(20,16,-1,0)]),
 ('nest_deep_0',[31,113,31],9235,110,[(14,4,0,1),(20,25,0,-1)]),
 ('nest_deep_1',[31,113,31],9235,110,[(14,4,0,1),(20,25,0,-1)])]:
 a=nbt_lite(gzip.decompress((D/'structures/world/corruption'/f'{name}.nbt').read_bytes()))
 assert a['size']==size and len(a['blocks'])==count and not a['entities']
 rows={tuple(b['pos']):a['palette'][b['state']]['Name']for b in a['blocks']};zones=[]
 for x,z,dx,dz in heads:
  assert rows[(x,y,z)]=='minecraft:ladder'
  zone=set()
  for n in range(1,32):
   u,v=x+n*dx,z+n*dz
   if not (0<=u<size[0] and 0<=v<size[2]):break
   for side in (-1,0,1):
    for yy in range(y,y+4):
     q=(u-dz*side,yy,v+dx*side);assert rows.get(q,'minecraft:air')=='minecraft:air';zone.add(q)
  zones.append(zone)
 assert not zones[0]&zones[1]
 for r in range(4):
  for zone in zones:assert len({(*rot(x,z,r),y)for x,y,z in zone})==len(zone)
  cases+=3
 report.append({'asset':name,'rows':count,'resident':0,'routes':2,'loot':sum('LootTable'in b.get('nbt',{})for b in a['blocks'])})
print(json.dumps({'scope':'static exact source and rotated exterior only','cases':cases,'assets':report},indent=2))
