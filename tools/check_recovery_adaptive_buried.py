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
print(json.dumps({'scope':'static exact source and rotated exterior only','cases':cases,'assets':report},indent=2))
