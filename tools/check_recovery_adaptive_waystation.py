#!/usr/bin/env python3
"""Original actual native source geometry, exact connector and composite overlap analysis."""
from pathlib import Path
import sys,gzip,json,itertools
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata/structures/ancient'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
def source(name):
 a=nbt_lite(gzip.decompress((D/(name+'.nbt')).read_bytes()))
 cells={tuple(r['pos']):(a['palette'][r['state']],r.get('nbt'))for r in a['blocks']}
 assert len(cells)==len(a['blocks'])
 return a,cells
base,b=source('waystation_living_railway')
assert base['size']==[25,35,15] and len(b)==6498
expected=[((5,2,0),'living_power'),((12,2,0),'living_storage'),((19,2,0),'living_quarters'),((3,11,0),'works'),((21,11,14),'city')]
for q,pool in expected:
 state,data=b[q];assert state['Name']=='minecraft:jigsaw' and data['pool']=='riftstrata:ancient/'+pool and data['final_state']=='minecraft:air'
 for name in ('living_power','living_storage','living_quarters'):
  a,c=source(name);assert a['size']==[7,5,9] and c[(3,1,8)][1]['final_state']=='minecraft:air'
works=('rail_station','mechanical_forge','cells','facility_warehouse_works');city=('library','tomb','lower_court_cache','library_reading_nook')
cases=0;counts=[]
for w,c in itertools.product(works,city):
 rows=set(b);total=len(rows);entities=0;loot=sum(bool(v and 'LootTable'in v)for s,v in b.values())
 children=[('living_power',(2,1,-9)),('living_storage',(9,1,-9)),('living_quarters',(16,1,-9)),(w,(-1,10,-11)),(c,(17,10,15)),('mechanical_yard',(6,25,15))]
 for name,offset in children:
  a,cells=source(name);actual={tuple(q[i]+offset[i]for i in range(3))for q in cells}
  assert not rows&actual;rows|=actual;total+=len(actual);entities+=len(a['entities']);loot+=sum(bool(v and 'LootTable'in v)for s,v in cells.values())
  if name in works:assert cells[(4,1,10)][1]['final_state']=='minecraft:air' and offset==( -1,10,-11)
  if name in city:assert cells[(4,1,0)][1]['final_state']=='minecraft:air' and offset==(17,10,15)
 assert entities==2
 assert len(rows)==total
 # Both exact root stair lips and the repair yard connection are real.
 for x,z,y in [(12,0,31),(12,14,26)]:assert b[(x,y,z)][0]['Name']!='minecraft:air' and b[(x,y+1,z)][0]['Name']=='minecraft:air'
 yard,yrows=source('mechanical_yard');assert yrows[(4,1,0)][0]['Name']!='minecraft:air' and yrows[(4,2,0)][0]['Name']=='minecraft:air'
 # Route body may overlie source children at lower altitude, never overwrite
 # actual cells at the initial level; combined source mask sees all siblings.
 for x in range(11,14):
  for z,y in [(-1,31),(15,26)]:
   for yy in range(y,y+4):assert (x,yy,z)not in rows
 counts.append({'works':w,'city':c,'rows':total,'residents':entities,'loot':loot})
 cases+=12
J=R/'src/main/java/dev/riftstrata/world/reshape'
p=(J/'AdaptiveSurfacePiece.java').read_text();producer=(R/'src/main/java/dev/riftstrata/world/ancient/AncientWaystationStructure.java').read_text()
assert all(x in p for x in ('WaystationChild.exact(children)','JigsawReplacementProcessor.INSTANCE','SurfaceChildren','appendGeometry(templates.get(i),child.size(),child.offset()','waystation source child refused'))
assert 'COMPOSITE_LIMIT=16' in p and 'WeakReference<StructureTemplate>' in p and 'WeakReference<Geometry>' in p
assert 'root.get()!=nativeRoot' in p and 'sources.get(i).get()!=nativeChildren.get(i)' in p and 'roster.equals(exact)' in p
assert 'children.stream().sorted(Comparator.comparing(WaystationChild::asset))' in p
assert 'COMPOSITES.removeIf(CompositeEntry::expired)' in p and 'COMPOSITES.size()>=COMPOSITE_LIMIT' in p
assert len({(row['works'],row['city'])for row in counts})==16
assert 'pieces.size()!=6' in producer and 'child.get().bounds(root.getPosition(),root.getRotation())' in producer
print(json.dumps({'scope':'source geometry/native connector contract only','weightedCombinations':16,'cases':cases,'results':counts},indent=2))
