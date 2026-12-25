"""Actual raw source proof of 20 real elevated work decks and five added sealed upper refuges."""
import gzip,sys,re,hashlib,subprocess
from collections import deque
from pathlib import Path
from itertools import product
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import abyss_districts as g
from check_full_marine_assets import data
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
DS=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1));WET={'water','bubble_column','air'}
HIGH=((4,27),(27,23),(27,4),(27,7),(6,27))
def flood(nodes,starts):
 d={p:0 for p in starts};q=deque(starts)
 while q:
  p=q.popleft()
  for v in DS:
   n=tuple(a+b for a,b in zip(p,v))
   if n in nodes and n not in d:d[n]=d[p]+1;q.append(n)
 return d
if __name__=='__main__':
 for i,name in enumerate(g.NAMES):
  path=g.R/'district'/f'body_{name}_full.nbt';r,_=data(path);old,_=data(g.R/'district'/f'body_{name}.nbt');assert all(r[p]==v for p,v in old.items())
  raw=parse_spans(gzip.decompress(path.read_bytes()));assert all(re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9/._-]+',p['Name'][1]) for p in raw['palette'][1]);assert tuple(map(number,raw['size'][1]))==(31,27,31)
  bes={tuple(map(number,e['pos'][1])):e['nbt'][1] for e in raw['blocks'][1] if 'nbt' in e};extras=set(bes)-{p for p,v in old.items() if v[1]};assert len(extras)==3
  sign=next(p for p in extras if bes[p]['id'][1]=='minecraft:sign');assert sign in ((9,4,26),(15,4,26));extras.remove(sign)
  s={p:v[0][0].split(':')[-1] for p,v in r.items()};assert s[sign]=='spruce_wall_sign' and dict(r[sign][0][1])=={'facing':'north','waterlogged':'true'} and s[sign[0],4,27] not in WET;water={p for p,t in s.items() if t in WET};air={p for p,t in s.items() if t=='air'};solid=set(s)-water
  ground=flood(water,[(12,2,12)]);breath=flood(water,air);bearing=flood(solid,[p for p in solid if p[1]==0]);hx,hz=HIGH[i]
  high={p for p in air if p[1]>=20};assert len(high)==34 and (hx,23,hz) in high and high<=ground.keys()
  for x,y,z in high:
   for dx,dy,dz in (DS[0],DS[1],DS[2],DS[4],DS[5]):assert s.get((x+dx,y+dy,z+dz)) not in ('water',None),(name,x,y,z)
  # Independent historical raw asset comparison: every added/changed solid and every still
  # present previously rooted member must be rooted in the final actual asset.
  prev=parse_spans(gzip.decompress(subprocess.check_output(['git','show','2c97cb99d52d1a1d086b406561fcece8f30da587d3b162c7066a69cfdbfa471f:src/main/resources/data/riftstrata/structures/abyss/district/body_'+name+'_full.nbt'])))
  prev_pal=prev['palette'][1];prior={tuple(map(number,e['pos'][1])):prev_pal[number(e['state'][1])]['Name'][1].split(':')[-1] for e in prev['blocks'][1]}
  ps={p for p,v in prior.items() if v not in WET};prior_bearing=flood(ps,[p for p in ps if p[1]==0]);assert {p for p in solid if prior.get(p)!=s[p]}<=bearing.keys();assert (solid&prior_bearing.keys())<=bearing.keys()
  # Old outer refuge remains the same airlock, genuine wet ground access.
  rx,rz=g.OUTER_REFUGES[i];assert s[rx,5,rz]=='air' and (rx,5,rz) in ground
  for a,b in g.PORTS:assert (a,9,b) in ground # actual body port beneath independent shaft
  receipt=[]
  for y,wing,lo,hi,mat,objects,loot in g.DISTRICT_DECKS[i]:
   cells={g.deck_pos(wing,across,n) for across in range(26,30) for n in range(lo,hi+1)}
   floor={(x,y,z) for x,z in cells if s.get((x,y,z)) in (mat,'sea_lantern')};assert len(floor)>=18 and floor<=bearing.keys()
   feet={(x,h+1,z) for x,h,z in floor if s.get((x,h+1,z))=='water' and s.get((x,h+2,z))=='water'}
   assert len(feet)>=15 and feet<=ground.keys() and max(breath[p] for p in feet)<=35
   # A true two-wide riser, entirely water until beyond platform head, no missing voxel.
   wells=[]
   for n in range(lo,hi):
    well={g.deck_pos(wing,across,t) for across in(25,26) for t in(n,n+1)}
    if all(s.get((x,h,z))=='water' for x,z in well for h in range(2,y+4)):wells.append(n)
   assert wells,(name,y,'no open riser')
   for n,kind in zip((lo,hi),objects):
    x,z=g.deck_pos(wing,29,n);assert s[x,y+1,z]==('dark_oak_planks' if kind=='barrel' else kind)
    a,b=g.deck_pos(wing,28,n);assert (a,y+1,b) in feet
   reward=[p for p in extras if p[1]==y+1]
   if loot:
    assert len(reward)==1;at=reward[0];be=bes[at]
    assert be['id'][1]=='minecraft:barrel' and be['LootTable'][1]=='riftstrata:chests/abyss/'+loot
    assert (g.R.parents[1]/'loot_tables/chests/abyss'/f'{loot}.json').is_file()
    assert any(tuple(a+b for a,b in zip(at,d)) in feet for d in DS)
   else:assert not reward
   receipt.append((y,len(floor),len(feet),max(breath[p] for p in feet),wells))
  print(name,hashlib.sha256(path.read_bytes()).hexdigest(),'new decks (y,grounded floor,wet feet,max air moves,riser)',receipt,'high sealed air',len(high),'new reward BEs',len(extras))
