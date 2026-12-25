#!/usr/bin/env python3
"""Measure actual Weighted Royal Court immutable source identity reuse and exact merge negatives.
Counts are retained row/list references under all 16 combinations, NOT JVM RSS or heap bytes.
"""
from pathlib import Path
from itertools import product
from collections import Counter
import gzip,json,sys
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
J=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
assert all(x in J for x in ('PART_LIMIT=128','WeakReference<StructureTemplate> template','WeakReference<Geometry> geometry','template.get()==nativeTemplate','offset.equals(origin)&&size.equals(dimensions)&&family==sourceFamily','PARTS.removeIf(PartEntry::expired)','PARTS.size()>=PART_LIMIT','new Geometry(Map.copyOf(columns),List.copyOf(residents),Set.copyOf(voids),List.copyOf(parts))','columns.put(entry.getKey(),entry.getValue())','if(u==v)return null','voids.contains(row.local())','!voids.add(p)||containsY','!anchors.add(resident.local())','parsed==null?null:partShare'))
assert 'local.identity().matches(source.get(),canonical,templates,family)' in J and 'family!=sourceFamily' in J and 'composite=null; // stale current-root/child identity' in J
assert 'currentSourceSnapshot(source.get(),canonical,templates)' in J and 'manager.get(new ResourceLocation(roster.get(i).asset())).orElse(null)!=nativeParts.get(i)' in J
assert 'partShare(source,offset,size,family,parsed)' in J and 'appendGeometry(source,size,offset,cols,seen,voids,residents,anchors)' in J
# Independent exact merge controls using same required semantics; not native execution.
def merge(parts):
 cells={};voids=set();actors=set()
 for rows,v,e in parts:
  if (set(rows)&(cells.keys()|voids)) or (v&(cells.keys()|voids|rows.keys()))or e&actors:return None
  cells.update(rows);voids|=v;actors|=e
 return cells,voids,actors
a=({(0,0,0):'stone'},set(),{(1,0,0)})
b=({(0,1,0):'air'},set(),{(1,1,0)})
assert merge([a,b])==({(0,0,0):'stone',(0,1,0):'air'},set(),{(1,0,0),(1,1,0)})
assert merge([a,({(0,0,0):'air'},set(),set())])is None
assert merge([a,({}, {(0,0,0)},set())])is None
assert merge([({}, {(0,0,0)},set()),a])is None
assert merge([({}, {(0,0,0)},set()),({}, {(0,0,0)},set())])is None
assert merge([a,({},set(),{(1,0,0)})])is None
C=json.loads((R/'docs/world/reshape/royal-court-contract.json').read_text())
common=[('ancient/waystation_living_railway',(0,0,0)),('ancient/living_power',(2,1,-9)),('ancient/living_storage',(9,1,-9)),('ancient/living_quarters',(16,1,-9)),('ancient/mechanical_yard',(6,25,15))]
common += [(m['asset'].split(':',1)[1],tuple(m['offset']))for m in C['modules']]
works=[('ancient/'+a,(-1,10,-11))for a in ('rail_station','mechanical_forge','cells','facility_warehouse_works')]
city=[('ancient/'+a,(17,10,15))for a in ('library','tomb','lower_court_cache','library_reading_nook')]
source={}
for key in common+works+city:
 asset,o=key;n=nbt_lite(gzip.decompress((D/'structures'/f'{asset}.nbt').read_bytes()))
 rows={tuple(a+b for a,b in zip(b['pos'],o)):n['palette'][b['state']]['Name']for b in n['blocks']}
 assert len(rows)==len(n['blocks'])
 voids={p for p,v in rows.items()if v=='minecraft:structure_void'}
 cells={p:v for p,v in rows.items()if p not in voids}
 source[key]=(cells,voids,{tuple(a+b for a,b in zip(e['blockPos'],o))for e in n['entities']})
old_rows=old_lists=shared_extra_lists=shared_extra_refs=0
for w,c in product(works,city):
 keys=common+[w,c];parts=[source[k]for k in keys];merged=merge(parts);assert merged is not None
 rows,voids,actors=merged;assert len(actors)==18
 counts=[Counter((x,z)for x,y,z in cells)for cells,_,_ in parts]
 total=Counter();overlap=Counter()
 for local in counts:total.update(local);overlap.update(local.keys())
 old_rows+=len(rows);old_lists+=len(total)
 shared_extra_lists+=sum(n>1 for n in overlap.values())
 shared_extra_refs+=sum(total[k]for k,n in overlap.items()if n>1)
unique_rows=sum(len(c)for c,_,_ in source.values())
unique_lists=sum(len({(x,z)for x,y,z in c})for c,_,_ in source.values())
part_count=len(source)
out={'scope':'actual serialized source logical retained object/reference counts for 16 simultaneously live weighted combinations; no JVM/RSS claim',
 'weightedCombinations':16,'distinctExactParts':part_count,'weakEntryCap':128,'syntheticMergeNegativeControls':5,
 'oldRetainedSourceRows':old_rows,'newSharedSourceRows':unique_rows,
 'sourceRowsAvoided':old_rows-unique_rows,'sourceRowsAvoidedPercent':100*(old_rows-unique_rows)/old_rows,
 'oldRetainedColumnLists':old_lists,'newRetainedPartAndMergedLists':unique_lists+shared_extra_lists,
 'oldRetainedSourceReferencesInColumnLists':old_rows,'newRetainedSourceReferencesInColumnLists':unique_rows+shared_extra_refs,
 'oldRetainedResidents':16*18,'newSharedResidentRecords':sum(len(a)for _,_,a in source.values())}
print(json.dumps(out,indent=2))
