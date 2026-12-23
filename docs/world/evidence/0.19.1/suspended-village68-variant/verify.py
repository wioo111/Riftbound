from pathlib import Path
import gzip,hashlib,sys
D=Path(__file__).resolve().parent;R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
def load(p):
 d=nbt_lite(gzip.decompress(p.read_bytes()))
 assert d['size']==[17,14,19] and d['DataVersion']==3465 and d['entities']==[]
 return {tuple(e['pos']):(d['palette'][e['state']],e.get('nbt')) for e in d['blocks']}
n=D/'deck_courtyard.nbt';a=load(R/'src/main/resources/data/riftstrata/structures/far_rift/sites/village_split/deck.nbt');b=load(n)
assert len(a)==318 and len(b)==299 and all(a[p]==v for p,v in b.items())
removed=set(a)-set(b)
expected={(x,5,z) for x in (3,5) for z in range(2,7)}|{(4,6,z) for z in range(2,7)}|{(x,5,z) for x in (2,6) for z in (2,6)}
assert removed==expected and all(a[p][1] is None for p in removed)
assert all((x,0,z) in b for x,z in ((3,3),(3,6),(8,0),(8,6),(8,12),(8,18),(13,12),(13,15)))
loot={p:v for p,v in b.items() if v[1]}
assert set(loot)=={(5,1,6),(12,1,15)} and all(v[1]['LootTable']=='minecraft:chests/village/village_plains_house' for v in loot.values())
for r in range(4):
 def rot(x,z):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
 def lane(m):
  return {rot(x,z) for x in (7,8) for z in range(19) if (x,0,z) in m and not any((x,h,z) in m for h in (1,2))}
 assert lane(a)==lane(b) and len(lane(b))==38
print('VILLAGE68_DIFF_PASS removed=19 exact_west_roof=true two_routes_each_rotation=4 route_cells=38 eight_preserved_piers=true two_preserved_barrels=true sha='+hashlib.sha256(n.read_bytes()).hexdigest())
