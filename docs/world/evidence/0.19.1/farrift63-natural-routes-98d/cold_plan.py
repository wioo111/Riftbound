from pathlib import Path
import json,sys,hashlib
ROOT=Path(__file__).resolve().parent.parent
sys.path.insert(0,str(ROOT/'qa-farrift68-native'))
import native as n
BASE=n.D
HITS=n.coordinates(BASE/'scout-r1.log')
# Input local x,y,z. Each marked jump/drop is exactly one natural block.
P={
'collapsed_palace':(12001,'geometry',['7,1,-1;7,1,0;6,1,0;6,1,1;5,1,1;5,1,2;5,1,3;4,1,3;4,1,4;4,1,5;4,1,6;4,1,7;5,1,7;5,1,8;5,1,9;5,1,10;5,1,11'],[]),
'starlit_observatory':(12001,'geometry',['-1,1,7;0,1,7;1,1,7;2,1,7;3,1,7;4,1,7;4,1,8;4,1,9;4,1,10;4,1,11'],[]),
'whale_skeleton':(12001,'geometry',['4,1,-1;4,1,0;4,1,1;4,1,2;4,1,3;4,1,4;4,1,5;4,1,6;4,1,7;4,1,8;4,1,9'],[]),
'lost_shipyard':(12001,'additive loot through-route',['8,1,14;7,1,14;6,1,14;5,1,14;4,1,14;3,1,14;3,1,13;3,1,12;3,1,11;3,1,10;3,1,9;4,1,9','4,1,8;4,1,7;4,1,6;5,1,6;6,1,6;7,1,6;8,1,6;9,1,6;10,1,6','9,1,6;8,1,6;7,1,6;6,1,6;5,1,6;4,1,6;4,1,7;4,1,8;3,1,8;2,1,8;1,1,8;0,1,8;-1,1,8;-2,1,8'],[(4,1,10),(11,1,6)]),
'suspended_village':(-50119,'additive loot through-route',['8,0,-2;8,0,-1;8,1,0;8,1,1;8,1,2;8,1,3;8,1,4;7,1,4;6,1,4;5,1,4;5,1,5','5,1,4;6,1,4;7,1,4;8,1,4;8,1,5;8,1,6;8,1,7;8,1,8;9,1,8;9,1,9;9,1,10;9,1,11;9,1,12;9,1,13;9,1,14;10,1,14;11,1,14;12,1,14','11,1,14;10,1,14;9,1,14;8,1,14;8,1,15;8,1,16;8,1,17;8,1,18;8,0,19'],[(5,1,6),(12,1,15)])}
GROUND={'smooth_basalt','cobbled_deepslate','deepslate_bricks','moss_block','spruce_planks','stone_bricks','end_stone','cracked_deepslate_bricks','deepslate_tiles','calcite','smooth_stone','polished_deepslate'}
AIR={'air','cave_air','void_air'}
def xyzs(t):return [tuple(map(int,a.split(','))) for a in t.split(';')]
def check(key):
 seed,kind,raw,barrels=P[key]; site=HITS[seed][key]
 w=BASE/('variants-r1' if seed==12001 else 'variants-r2')/'FarRift68Synthetic'
 shape=n.cold(site,w)
 assert shape['full']==4
 reg=w/n.REL
 chunks={p:n.batch.Terrain(n.batch.read_chunk(reg,*p)) for p in n.area(site)}
 wp=lambda p:n.worldpoint(p,site)
 def state(p):
  x,y,z=wp(p);return n.batch.state(chunks[x>>4,z>>4],x,y,z)
 def name(p):return state(p)['Name'].split(':')[1]
 legs=list(map(xyzs,raw)); path=sum(legs,[])
 for x,y,z in path:
  assert name((x,y-1,z)) in GROUND and result_air(name((x,y,z)),name((x,y+1,z))), (key,(x,y,z),[name((x,y+i,z)) for i in range(-1,2)])
 changes=[]
 for a,b in zip(path,path[1:]):
  assert abs(a[0]-b[0])+abs(a[2]-b[2])==1 and abs(a[1]-b[1])<=1,(key,a,b)
  if a[1]!=b[1]:
   aa=(a[0],max(a[1],b[1])+1,a[2]); bb=(b[0],max(a[1],b[1])+1,b[2])
   assert result_air(name(aa),name(bb))
   changes.append({'from':wp(a),'to':wp(b),'mechanism':'jump' if a[1]<b[1] else 'drop'})
 loot=[]
 for i,p in enumerate(barrels):
  x,y,z=wp(p); a=legs[i][-1]; assert sum(abs(v-u) for u,v in zip(p,a))==1
  item,=[b for b in chunks[x>>4,z>>4].raw['block_entities'] if (b['x'],b['y'],b['z'])==(x,y,z)]
  assert item.get('LootTable') and item.get('LootTableSeed') and not item.get('Items')
  loot.append({'barrel':(x,y,z),'table':item['LootTable'],'loot_seed':item['LootTableSeed'],'initial_unrolled':True})
 names={f.path if hasattr(f,'path') else str(f):n.batch.sha(f) for f in sorted(reg.glob('r.*.mca')) if tuple(map(int,f.name.split('.')[1:3])) in {(x>>5,z>>5) for x,z in chunks}}
 return dict(kind=kind,full=shape['full'],root=site['root'],seed=seed,template=site['template'],donor=str(w.relative_to(ROOT)),
    donor_level_sha=n.batch.sha(w/'level.dat'),regions=names,legs=[[wp(p) for p in l] for l in legs],step_changes=changes,barrels=loot,raw_donor=n.batch.sha(w.parent/'raw.log'))
def result_air(*a):return all(x in AIR for x in a)
if __name__=='__main__':
 print(json.dumps({k:check(k) for k in P},ensure_ascii=False,indent=2))
