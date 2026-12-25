"""Synthetic evidence parser corruption checks only; no game/native claim."""
from run import parse,SITES,DIMS
def sample():
 out=[]
 for site,items in SITES.items():
  seq=sorted(items)
  for n in range(1,193):out.append(f'CRAFT_REEVAL BRUSH_ROW site={site} sample={n} item={seq[(n-1)%len(seq)]} count=1 unopenedBefore=true consumedAfter=true')
  out.append(f'CRAFT_REEVAL BRUSH_SITE site={site} rows=192 outcomes={{}}')
 out.append('CRAFT_REEVAL CONTROL_COMPLETE rows=960 nativeBrushMethod=true generatedStructure=false playerAcquisition=false mapPositive=false')
 out+= [f"Saving chunks for level 'ServerLevel[CraftReevalSynthetic]'/{d}"for d in sorted(DIMS)]
 out.append('All dimensions are saved')
 return out
def passes(rows):
 try:return parse('\n'.join(rows))['passed']
 except (AssertionError,ValueError):return False
good=sample();assert passes(good)
checks=[
 good[1:],good+[good[0]],good[:-1],good+['CRAFT_REEVAL HOLD test'],
 [x.replace('count=1','count=2')if i==0 else x for i,x in enumerate(good)],
 [x.replace('consumedAfter=true','consumedAfter=false')if i==0 else x for i,x in enumerate(good)],
 [x.replace('minecraft:iron_nugget','minecraft:filled_map')if i==0 else x for i,x in enumerate(good)],
 [x for x in good if not x.endswith('/riftstrata:far_rift')],
 good+[next(x for x in good if 'CONTROL_COMPLETE' in x)],
 [x.replace('rows=960','rows=959')if 'CONTROL_COMPLETE'in x else x for x in good],
 [x for x in good if not x.startswith('CRAFT_REEVAL BRUSH_SITE site=ice')],
 ]
assert all(not passes(x)for x in checks)
print(f'craft controlled synthetic parser negatives PASS {len(checks)}')
