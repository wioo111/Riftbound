"""Synthetic receipt/transform negatives; no donor or game claim."""
from run_village import parse,DIMS
from plan_village import world,identity,bound,packchunk,ID,FIELDS
p={'levelName':'DonorQA','sites':[{'scene':i,'stand':[i,0,0],'target':[i+1,0,0]}for i in range(3)]}
def n(q):return q<<38
def create(cold):
 out=[f'CRAFT_VILLAGE ADMISSION scene={i} stand={n(i)} target={n(i+1)} cold={str(cold).lower()}'for i in range(3)]
 if cold:out += ['CRAFT_VILLAGE BRUSH_COLD_PASS scene=0 noRepeat=true inventoryExact=true','CRAFT_VILLAGE BRUSH_COLD_PASS scene=1 noRepeat=true inventoryExact=true','CRAFT_VILLAGE CRYPT_COLD_PASS empty=true inventoryExact=true']
 else:
  for i in range(2):
   out += [f'CRAFT_VILLAGE UNPACK scene={i} item={{id:"minecraft:iron_nugget",Count:1b}}',f'CRAFT_VILLAGE BRUSH_PASS scene={i} inventoryActual=true item={{id:"minecraft:iron_nugget",Count:1b}} nativeWear=1']
  out+=['CRAFT_VILLAGE CRYPT_PASS transferred=true recordActuallyObtained=false distinct=3']
 out += [f'CRAFT_VILLAGE {"COLD"if cold else"WARM"}_COMPLETE actualSourceCases=3 recordActuallyObtained=false naturalTraversal=false']+[f"Saving chunks for level 'ServerLevel[DonorQA]'/{d}"for d in DIMS]+['All dimensions are saved']
 return out
def ok(rows,cold):
 try:return parse('\n'.join(rows),cold,p)['passed']
 except (AssertionError,KeyError,ValueError):return False
checks=0
for cold in (False,True):
 rows=create(cold);assert ok(rows,cold)
 for bad in (rows[1:],rows+['CRAFT_VILLAGE HOLD fake'],[x for x in rows if not x.endswith('/riftstrata:far_rift')],[x.replace('stand=0','stand=1')if i==0 else x for i,x in enumerate(rows)],[x.replace('DonorQA','OtherWorld')for x in rows]):
  assert not ok(bad,cold);checks+=1
for r,q in [('NONE',(0,0,0)),('CLOCKWISE_90',(143,0,0)),('CLOCKWISE_180',(143,0,143)),('COUNTERCLOCKWISE_90',(0,0,143))]:
 t={'VillageOrigin':0,'VillageTurn':r};assert world(t,(0,0,0))==q and bound(t,(0,0,0),(144,64,144))==[0,0,0,143,63,143]
assert packchunk(-1,-1)==-1
print(f'village evidence parser {checks} negatives + 4 transforms signed root PASS')
