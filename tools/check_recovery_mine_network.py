#!/usr/bin/env python3
"""Independent serialized-source/Java roster and native coordinate audit; no world or JVM."""
import gzip,hashlib,json,re,sys
from pathlib import Path
from itertools import product
R=Path(__file__).resolve().parents[1]; D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
contract=json.loads((R/'docs/world/reshape/mine-network-contract.json').read_text())
java=(R/'src/main/java/dev/riftstrata/world/reshape/MineNetworkWing.java').read_text()
piece=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
producer=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveBuriedSites.java').read_text()
def xyz(s):return tuple(map(int,s.split(',')))
declared={a:(xyz(b),xyz(c)) for a,b,c in re.findall(r'new MineNetworkWing\("([^"]+)",new BlockPos\(([^)]+)\),new Vec3i\(([^)]+)\)\)',java)}
residents={xyz(a):b for a,b in re.findall(r'Map.entry\(new BlockPos\(([^)]+)\),"([^"]+)"\)',java)}
assert len(declared)==20 and len(residents)==11
assert 'family.expandedMine()' in producer and 'MineNetworkWing.canonical(family.mineArm())' in producer
assert all(t in piece for t in ('SurfaceMineWings','MineNetworkWing.load(tag,f.mineArm())','MineNetworkWing.exact(mineWings,family.mineArm())','mine network source wing refused','for(var wing:mineWings)parts.add','family==Family.MINE_W||family==Family.MINE_COMPLEX_W'))
def rot(x,z,t):return [(x,z),(-z,x),(-x,-z),(z,-x)][t]
def read(a):return nbt_lite(gzip.decompress((D/'structures'/f'{a}.nbt').read_bytes()))
count=0;report={}
for arm in (0,1):
 old=read(f'ancient/expansion_mine_{arm}'); assert old['size']==[19,12,23] and len(old['entities'])==1
 rows={tuple(b['pos']):old['palette'][b['state']]['Name']for b in old['blocks']}
 seen_actors={};seen_caches=0;mods=contract['variants'][str(arm)]['modules']
 for m in mods:
  a=m['asset'];o=tuple(m['offset']);s=tuple(m['size'])
  assert declared[a]==(o,s)
  path=D/'structures'/f'{a.split(":",1)[1]}.nbt';raw=path.read_bytes();assert hashlib.sha256(raw).hexdigest()==m['sha256']
  n=nbt_lite(gzip.decompress(raw));assert tuple(n['size'])==s and len(n['blocks'])==m['rows']
  found={}
  for b in n['blocks']:
   p=tuple(x+y for x,y in zip(b['pos'],o));assert p not in rows
   rows[p]=n['palette'][b['state']]['Name']
   if 'LootTable' in b.get('nbt',{}):
    assert b['nbt']['LootTable'].startswith('riftstrata:chests/wilderness/reshape_mine_')
    found[p]=b['nbt']['LootTable']
  assert set(found)=={tuple(p)for p in m['caches'].values()};seen_caches+=len(found)
  for e in n['entities']:
   p=tuple(x+y for x,y in zip(e['blockPos'],o));pos=tuple(x+y for x,y in zip(e['pos'],o))
   assert pos==(p[0]+.5,p[1],p[2]+.5) and e['nbt']['PersistenceRequired']==1
   assert p not in seen_actors;seen_actors[p]=e['nbt']['id']
 assert seen_actors==residents and seen_caches==13
 assert len(rows)==contract['variants'][str(arm)]['stats']['rows']
 # All three lanes of both outer mouths are genuinely authored and open.
 for x,y,z in contract['outerPorts']:
  for dx in (-1,0,1):
   for dz in (1,2):
    assert rows[x+dx,y,z+dz] in ('minecraft:deepslate_tiles','minecraft:deepslate_bricks')
    assert all(rows[x+dx,y+h,z+dz]=='minecraft:air'for h in (1,2,3))
 # Farther than source's native 25-block route endpoint is reserved as maximum
 # 26-block approach, plus 6 lateral blocks. Verify every transformed XZ root
 # reference remains within native eight-chunk persistence radius.
 extreme={(x,z)for x,y,z in rows}
 for x,y,z in contract['outerPorts']:
  extreme.update((x+dx,z-dz)for dx,dz in product(range(-7,8),range(27)))
 for root in ((-177,-469),(0,0),(17,-81)):
  for turn in range(4):
   transformed={(rot(x,z,turn)[0]+root[0]*16,rot(x,z,turn)[1]+root[1]*16)for x,z in extreme}
   assert max(max(abs(x//16-root[0]),abs(z//16-root[1]))for x,z in transformed)<=8;count+=1
 assert min(y for x,y,z in rows)-29>=-64 and max(y for x,y,z in rows)-12<=319
 report[str(arm)]={'modules':len(mods),'rows':len(rows),'newNativeResidents':len(seen_actors),'newCaches':seen_caches}
print(json.dumps({'scope':'static serialized source and signed root rotations','variants':report,'rotatedRootCases':count},indent=2))
