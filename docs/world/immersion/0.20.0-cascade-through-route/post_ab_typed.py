"""Independent read-only typed validation of actual new A/B closed worlds.
The strict original exact-material scout result remains unchanged.
"""
from pathlib import Path
from collections import deque
import sys,hashlib,json,zipfile
W=Path('/workspace/scratch/8b668d397669');D=Path(__file__).parent
scout=Path('/tmp/rift61-f77d-audit/cascade_cold.py')
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
assert h(scout)=='8d0649a83984c1fbcb161af7651598d367f9b82547ddac502cf121d50f5d4412'
j=W/'qa-common/compile/cp/0003-client-extra.jar'
with zipfile.ZipFile(j)as z:
 tag=z.read('data/minecraft/tags/blocks/base_stone_overworld.json')
 base_stone=set(json.loads(tag)['values'])
x,y,z=-151,24,-135
coords=[(0,0,0),(0,1,0),(0,2,0),(0,3,0)]+[(a,h,b)for h in (1,2)for a,b in ((-1,0),(1,0),(0,-1),(0,1))]
order=[(a,b,c)for a in range(-4,5)for b in range(-2,5)for c in range(-4,5)]
def reach(pts,start):
 q=deque([start]);seen={start}
 while q:
  a,b=q.popleft()
  for t in ((a+1,b),(a-1,b),(a,b+1),(a,b-1)):
   if t in pts and t not in seen:seen.add(t);q.append(t)
 return seen
results={};actual={}
for arm,rawsha in [('A','9dab37552bd4b154a1b7106f98d29a24c3f05478c952a329f31d8b1a5bc2b1f6'),('B','15a25804883ae5be1113a2cf1e45e9f5f0d4a0d8e949d86cba99d8924f6e2f50')]:
 case=D/('fresh-combined-'+arm); world=case/'CascadeFresh-50119'
 r=json.loads((case/'terminal.json').read_text())
 assert h(case/'native.log')==r['raw_sha']==rawsha and r['clean'] and r['rc']==0 and r['eof'] and len(r['dims'])==4 and r['old_donor_unchanged'] and r['world_absent_before']
 sys.argv=[str(scout),str(world),'-10','-9'];d={};exec(scout.read_text().split('cx,cz=map(int,coords)')[0],d)
 assert d['seed']==-50119 and not d['forced'] and all(d['ch'](i,k)for i in range(-11,-8)for k in range(-10,-7))
 states={q:d['b'](x+q[0],y+q[1],z+q[2])for q in order}
 floor=states[(0,0,0)]
 assert floor['Name']in base_stone and not floor.get('Properties')
 assert all(states[q]['Name']=='minecraft:glass' and not states[q].get('Properties')for q in coords if q not in [(0,0,0),(0,1,0),(0,2,0)])
 assert [states[(0,h,0)]for h in (1,2)]==[{'Name':'minecraft:water','Properties':{'level':'8'}},{'Name':'minecraft:water','Properties':{'level':'0'}}]
 assert d['b'](x,y-1,z)['Name']in base_stone
 pts={(a,b)for a in range(-4,5)for b in range(-4,5)if d['is_'](x+a,y,z+b,*d['AIR'])and d['is_'](x+a,y+1,z+b,*d['AIR'])and d['is_'](x+a,y-1,z+b,*d['S'])}
 lane={(-2,j)for j in range(-2,3)}; assert lane<=pts and len(reach(pts,(-2,0)))==len(pts)==18
 boundary={a for a in pts if max(map(abs,a))==4};assert boundary=={(-4,0)}
 fluid={q:s for q,s in states.items()if s.get('Name')in ('minecraft:water','minecraft:lava')or s.get('Properties',{}).get('waterlogged')=='true'}
 sources=[q for q,s in fluid.items()if abs(q[0])+abs(q[2])>=2 and s['Name']=='minecraft:water' and s.get('Properties',{}).get('level')=='0'];assert len(sources)==11
 assert d['biome'](x,y,z)=='minecraft:lush_caves'
 actual[arm]=(states,fluid,pts)
 results[arm]=dict(raw_sha=rawsha,terminal_sha=h(case/'terminal.json'),region_sha=h(world/'region/r.-1.-1.mca'),strict_original_scout=r['positive'],origin=[x,y,z],full9=True,forced=[],exact_seal=[(q,states[q])for q in coords],base_stone_floor=floor,under=d['b'](x,y-1,z),native_sources=sorted(sources),standing18=sorted(pts),connected_boundary=sorted(boundary),lane5=sorted(lane),functional_cold_geometry=True)
A,B=[actual[k]for k in 'AB'];assert A[1]==B[1] and A[2]==B[2]
diffs=[(q,A[0][q],B[0][q])for q in order if A[0][q]!=B[0][q]]
assert len(diffs)==24 and sum(q in coords for q,_,_ in diffs)==1
assert all(a['Name']in base_stone and b['Name']in base_stone for _,a,b in diffs)
print(json.dumps(dict(arms=results,fluid_states_equal=len(A[1]),walkable_mask_identical=True,changed_states=diffs,base_stone_tag_sha=hashlib.sha256(tag).hexdigest(),scope='functional cold geometry, no new player walk, no actual post-decoration cause claimed; strict B exact-material HOLD remains'),indent=2))
