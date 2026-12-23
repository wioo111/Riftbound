"""Private exact protected-footprint comparison and deterministic artefacts."""
import hashlib, json, sys
from pathlib import Path
from collections import deque

D=Path(__file__).resolve().parent
R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
from generate_lost_shipyard import emit
import gzip

def decode(b):
 d=nbt_lite(gzip.decompress(b))
 assert d['size']==[17,14,19] and d['DataVersion']==3465 and d['entities']==[]
 return {tuple(e['pos']):(d['palette'][e['state']],e.get('nbt')) for e in d['blocks']}

old=emit()
assert old==(R/'src/main/resources/data/riftstrata/structures/far_rift/sites/lost_shipyard_compact.nbt').read_bytes()
new=emit(True)
a,b=decode(old),decode(new)
removed=set(a)-set(b)
assert len(removed)==13 and all(y>=4 for x,y,z in removed)
assert all(v==a[p] for p,v in b.items())
assert {p:v for p,v in a.items() if p[1]<=3}=={p:v for p,v in b.items() if p[1]<=3}
assert {p:v for p,v in a.items() if v[1]}=={p:v for p,v in b.items() if v[1]}
assert b[(8,4,11)][0]['Name']=='minecraft:chain' and b[(8,5,11)][0]['Name']=='minecraft:stripped_spruce_log'
def accessible(m):
 def dry(x,z):return x in range(4,12) and z in range(6,13) and (x,1,z) not in m and (x,2,z) not in m
 start=(8,12);dest=(8,6);assert dry(*start) and dry(*dest)
 q=deque([start]);seen={start}
 while q:
  x,z=q.popleft()
  for h,k in ((x+1,z),(x-1,z),(x,z-1),(x,z+1)):
   if (h,k) not in seen and dry(h,k):seen.add((h,k));q.append((h,k))
 assert dest in seen
 for x,_,z in (k for k,v in m.items() if v[1]):
  assert any(p in seen for p in ((x+1,z),(x-1,z),(x,z-1),(x,z+1)))
 return seen
assert accessible(a)==accessible(b)
pool=json.loads((D/'lost_shipyard.json').read_text())
assert [p['weight'] for p in pool['elements']]==[2,1] and len(pool['elements'])==2
out=D/'lost_shipyard_ruptured.nbt'
if '--write-private' in sys.argv:out.write_bytes(new)
else:assert out.read_bytes()==new
print(f'SHIPYARD68_DIFF_PASS compact={len(a)} variant={len(b)} roof_only_removed={len(removed)} protected_unchanged={len(b)} reachable_dry_cells={len(accessible(b))} old_bytes_unchanged=true variant_sha={hashlib.sha256(new).hexdigest()}')
