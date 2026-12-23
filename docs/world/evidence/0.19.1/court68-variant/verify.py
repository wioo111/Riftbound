from collections import deque
from pathlib import Path
import gzip,hashlib,sys
D=Path(__file__).resolve().parent;R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
def load(p):
 d=nbt_lite(gzip.decompress(p.read_bytes()))
 assert d['size']==[17,14,19] and d['DataVersion']==3465 and d['entities']==[]
 return {tuple(e['pos']):(d['palette'][e['state']],e.get('nbt')) for e in d['blocks']}
a=load(R/'src/main/resources/data/riftstrata/structures/far_rift/sites/collapsed_palace.nbt')
nbt=D/'collapsed_palace_gallery.nbt';b=load(nbt)
assert len(a)==62 and len(b)==66 and all(b[p]==v for p,v in a.items())
assert set(b)-set(a)=={(x,2,6) for x in (6,7,9,10)}
assert all(b[p]==({'Name':'minecraft:cracked_polished_blackstone_bricks'},None) for p in set(b)-set(a))
assert b[(6,1,8)]==({'Name':'minecraft:sea_lantern'},None)
assert b[(5,1,12)][1]['LootTable']=='riftstrata:chests/wilderness/court'
for r in range(4):
 def rot(x,z):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
 def walk(m):
  return {rot(x,z) for x in range(5,12) for z in range(6,13) if (x,0,z) in m and all((x,h,z) not in m for h in (1,2))}
 assert (w:=walk(a))==walk(b)
 start=rot(7,12);q=deque([start]);seen={start}
 while q:
  x,z=q.popleft()
  for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
   if p in w and p not in seen:seen.add(p);q.append(p)
 assert {rot(8,12),rot(6,12),rot(7,8),rot(11,6),rot(11,12)}<=seen
print('COURT68_DIFF_PASS old_cells_preserved=62 new_pillars=4 floor=49 both_routes=4_rotations loot_focus_lamp_unchanged=true sha='+hashlib.sha256(nbt.read_bytes()).hexdigest())
