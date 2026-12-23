"""Exact typed fixture comparison for the two natural whale fossil layouts."""
from collections import deque
from pathlib import Path
import gzip,hashlib,sys
from generate_whale_skeleton import emit
D=Path(__file__).resolve().parent;R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
def decode(blob):
 d=nbt_lite(gzip.decompress(blob))
 assert d['size']==[17,14,19] and d['DataVersion']==3465 and d['entities']==[]
 return {tuple(e['pos']):(d['palette'][e['state']],e.get('nbt')) for e in d['blocks']}
a0,b0=emit(),emit(True); path=R/'src/main/resources/data/riftstrata/structures/far_rift/sites/whale_skeleton_compact.nbt'
assert path.read_bytes()==a0
a,b=decode(a0),decode(b0)
assert len(a)==35 and len(b)==29
assert set(a)-set(b)=={(x,4,7) for x in (7,8,9)}|{(8,5,z) for z in (6,7,8)}
assert all(a[p]==v for p,v in b.items())
assert b[(4,1,10)][1]=={'id':'minecraft:barrel','LootTable':'riftstrata:chests/wilderness/whale'}
assert b[(6,1,8)]==({'Name':'minecraft:sea_lantern'},None)
# Every visible fossil segment remains connected to the original four ground
# anchors. The site adds no floor and retains both lateral/exterior crossings.
f={p for p,v in b.items() if v[0]['Name']=='minecraft:bone_block'}
roots={p for p in f if p[1]==1};assert len(roots)==4
seen=set(roots);queue=deque(roots)
while queue:
 p=queue.popleft()
 for i in range(3):
  for d in (-1,1):
   q=tuple(v+(d if k==i else 0) for k,v in enumerate(p))
   if q in f and q not in seen:seen.add(q);queue.append(q)
assert f==seen
starts={(8,6),(8,12),(4,9),(11,9)}
for turns in range(4):
 def rot(p):
  x,z=p;return ((x,z),(-z,x),(-x,-z),(z,-x))[turns]
 walk=lambda m:{rot((x,z)) for x in range(4,12) for z in range(6,13) if all((x,h,z) not in m for h in (1,2))}
 assert (pads:=walk(a))==walk(b) and len(pads)==50
 for seed in starts:
  p=rot(seed);assert p in pads;seen={p};queue=deque([p])
  while queue:
   x,z=queue.popleft()
   for q in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
    if q in pads and q not in seen:seen.add(q);queue.append(q)
  assert {rot(q) for q in starts|{(4,9),(4,11)}}<=seen
out=D/'whale_skeleton_fractured.nbt'
if '--write-private' in sys.argv:out.write_bytes(b0)
else:assert out.read_bytes()==b0
print('WHALE68_DIFF_PASS old_bytes_unchanged=true six_removed_above_head=true four_ground_anchors=true directions_each_rotation=4 pads=50 active_reward_unchanged=true variant_sha='+hashlib.sha256(b0).hexdigest())
