#!/usr/bin/env python3
"""Actual generated NBT, exact 16 source rosters, four exterior route bounds."""
from pathlib import Path
import gzip,hashlib,json,sys,re
from itertools import product
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
from generate_realm_royal_court import FLOORS
C=json.loads((R/'docs/world/reshape/royal-court-contract.json').read_text())
data={};actors={};caches={}
def read(a):return nbt_lite(gzip.decompress((D/'structures'/f'{a}.nbt').read_bytes()))
def rows(n,o):return {tuple(x+y for x,y in zip(b['pos'],o)):(n['palette'][b['state']]['Name'],b.get('nbt',{}))for b in n['blocks']}
for m in C['modules']:
 path=D/'structures'/f'{m["asset"].split(":",1)[1]}.nbt';raw=path.read_bytes()
 assert hashlib.sha256(raw).hexdigest()==m['sha256'];decoded=gzip.decompress(raw);assert hashlib.sha256(decoded).hexdigest()==m['rawSha256'];n=nbt_lite(decoded)
 assert n['size']==m['size']and len(n['blocks'])==m['rows'];source=rows(n,m['offset']);assert not source.keys()&data.keys();data.update(source)
 got=set()
 for p,(name,tag) in source.items():
  if 'LootTable'in tag:
   assert name=='minecraft:barrel' and tag['LootTable'].startswith('riftstrata:chests/wilderness/reshape_court_')
   got.add(p);caches[p]=tag['LootTable']
 assert got=={tuple(p)for p in m['caches'].values()}
 for e in n['entities']:
  p=tuple(a+b for a,b in zip(e['blockPos'],m['offset']));v=tuple(a+b for a,b in zip(e['pos'],m['offset']))
  assert p not in actors and v==(p[0]+.5,p[1],p[2]+.5) and e['nbt']['PersistenceRequired']==1
  actors[p]=e['nbt']['id']
 assert {tuple(e['feet'])for e in m['actors']}=={p for p in actors if p in source}
assert len(actors)==16 and len(caches)==16 and len(data)==C['stats']['typedRows']
# All source lecterns are real physically rooted reading stands; the
# previously floating arch-level lectern must not reappear over stair air.
for (x,y,z),(n,tag) in data.items():
 if n=='minecraft:lectern':assert data[(x,y-1,z)][0].split(':')[1]in FLOORS,(x,y,z)

# Native independent saved roster binds ordered canonical assets, dimensions,
# all exact source entities and legacy 6-child identity. Reject altered,
# missing or reordered saved wing tags in actual producer.
java=(R/'src/main/java/dev/riftstrata/world/reshape/RoyalCourtWing.java').read_text()
piece=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
producer=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveBuriedSites.java').read_text()
def xyz(s):return tuple(map(int,s.split(',')))
declared=[(a,xyz(b),xyz(c)) for a,b,c in re.findall(r'new RoyalCourtWing\("([^"]+)",new BlockPos\(([^)]+)\),new Vec3i\(([^)]+)\)\)',java)]
assert declared==[(m['asset'],tuple(m['offset']),tuple(m['size'])) for m in C['modules']]
assert {xyz(p):n for p,n in re.findall(r'Map.entry\(new BlockPos\(([^)]+)\),"([^"]+)"\)',java)}==actors
assert all(t in piece for t in ('RoyalCourtWing.load(tag)','RoyalCourtWing.exact(royalWings)','SurfaceRoyalWings','RoyalCourtWing.residentCount()','royal court source wing refused','WAYSTATION_COURT'))
assert 'WaystationChild.exact(children)' in producer and 'Family.WAYSTATION_COURT' in producer and 'RoyalCourtWing.canonical()' in producer

for p,entity in actors.items():
 x,y,z=p; radius=1 if entity=='riftstrata:court_guard'else 0
 for dx,dz in product(range(-radius,radius+1),repeat=2):
  assert data[(x+dx,y-1,z+dz)][0].split(':')[1]in FLOORS
  assert all(data[(x+dx,y+h,z+dz)][0]=='minecraft:air'for h in range(3))
base=rows(read('ancient/waystation_living_railway'),(0,0,0));counts=[]
for works,city in product(('rail_station','mechanical_forge','cells','facility_warehouse_works'),('library','tomb','lower_court_cache','library_reading_nook')):
 old=dict(base)
 for name,o in [('living_power',(2,1,-9)),('living_storage',(9,1,-9)),('living_quarters',(16,1,-9)),(works,(-1,10,-11)),(city,(17,10,15)),('mechanical_yard',(6,25,15))]:
  c=rows(read('ancient/'+name),o);assert not c.keys()&old.keys();old.update(c)
 assert not old.keys()&data.keys()
 counts.append(len(old))
# Approach is exact authored neighbor floor + clear three-high on each
# actual source gate, not a generic bounding-box center.
for i,(x,y,z) in enumerate(C['outerPorts']):
 dz=-1 if i==3 else 1
 for dx in (-1,0,1):
  assert data[(x+dx,y,z+dz)][0].split(':')[1]in FLOORS
  assert all(data[(x+dx,y+h,z+dz)][0]=='minecraft:air'for h in (1,2,3))
def rot(x,z,r):return [(x,z),(-z,x),(-x,-z),(z,-x)][r]
extent={(x,z)for x,y,z in data}
for i,(x,y,z)in enumerate(C['outerPorts']):
 dz=1 if i==3 else -1
 extent.update((x+a,z+b*dz)for a,b in product(range(-7,8),range(27)))
cases=0
for root in ((-177,-469),(0,0),(17,-81)):
 for turn in range(4):
  transformed={(rot(x,z,turn)[0]+root[0]*16,rot(x,z,turn)[1]+root[1]*16)for x,z in extent}
  assert max(max(abs(x//16-root[0]),abs(z//16-root[1]))for x,z in transformed)<=8;cases+=1
print(json.dumps(dict(scope='actual source static; native integration pending',modules=len(C['modules']),newTypedRows=len(data),oldWeightedCombinations=16,oldTypedRowsRange=[min(counts),max(counts)],nativeActors=len(actors),formalCaches=len(caches),signedRootCases=cases),indent=2))
