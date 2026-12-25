#!/usr/bin/env python3
"""Exact source-coordinate inverse clipping, no native timing claim."""
from pathlib import Path
import sys,gzip,json,itertools
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
m=json.loads((R/'tools/recovery_structure_wiring.json').read_text())
def columns(name,offset=(0,0,0)):
 a=nbt_lite(gzip.decompress((D/'structures'/f'{name}.nbt').read_bytes()))
 out={}
 for q in a['blocks']:
  x,y,z=(v+n for v,n in zip(q['pos'],offset))
  out.setdefault((x,z),set()).add(y)
 return out
def rot(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
sources={key:columns(key)for key in m['sourceRawSHA256']}
# Composite exact signed source offsets exercise negative local coordinates.
waystation=columns('ancient/waystation_living_railway')
for n,offset in [('living_power',(2,1,-9)),('living_storage',(9,1,-9)),('living_quarters',(16,1,-9)),('rail_station',(-1,10,-11)),('tomb',(17,10,15)),('mechanical_yard',(6,25,15))]:
 for q,ys in columns('ancient/'+n,offset).items():waystation.setdefault(q,set()).update(ys)
sources['composite_waystation']=waystation
realm=json.loads((R/'docs/world/reshape/far-rift-realm-contract.json').read_text())
for n in ('deck_district','deck_courtyard_district'):
 full=columns('far_rift/sites/village_split/'+n)
 for m in realm['modules']:
  for q,ys in columns(m['asset'].split(':',1)[1],tuple(m['offset'])).items():full.setdefault(q,set()).update(ys)
 sources['composite_realm_'+n]=full
cases=clips=old_scan=new_hits=0
for key,local in sources.items():
 for r,(ox,oz)in itertools.product(range(4),((-2944,7616),(0,0),(291,-1407))):
  expected={}
  for (x,z),ys in local.items():
   wx,wz=rot(x,z,r);wx+=ox;wz+=oz;expected.setdefault((wx//16,wz//16),set()).update((wx,y,wz)for y in ys)
  all_rows=sum(len(ys)for ys in local.values())
  for (cx,cz),want in expected.items():
   got=set();hits=0
   for wx in range(cx*16,cx*16+16):
    for wz in range(cz*16,cz*16+16):
     q=rot(wx-ox,wz-oz,(-r)%4)
     if q in local:hits+=1;got.update((wx,y,wz)for y in local[q])
   assert got==want,(key,r,cx,cz)
   assert hits<=256;old_scan+=all_rows;new_hits+=len(got);clips+=1
  cases+=1
source=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
assert 'localColumns(geom,chunk)' in source and 'source.columns().get(key(q.getX(),q.getZ()))' in source
assert 'for(var col:tileColumns)' in source and 'inverse source clip mismatch' in source and 'floatingPad(tileColumns)' in source
print(json.dumps({'variants':len(sources),'signedRotationCases':cases,'actualSourceTileClips':clips,'oldSourceRowVisitsForExpectedBuild':old_scan,'exactLocalSourceRows':new_hits,'scope':'offline actual source rows; native template clip scan/timing not measured'},indent=2))
