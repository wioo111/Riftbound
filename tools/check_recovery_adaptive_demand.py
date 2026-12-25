#!/usr/bin/env python3
"""Actual source column demand and independent old/new logical profile controls.
Conditional counts, not native worldgen profiling or end-to-end memory claims.
"""
from pathlib import Path
from collections import defaultdict
import gzip,json,random,sys
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata/structures'
sys.path.insert(0,str(R/'tools/world'));from check_abyss import nbt_lite
J=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
for t in ('sourceFoot||sourceClear||routeFoot?gen.getBaseColumn','sourceClear||routeClear?gen.getBaseHeight','if(sourceClear)for(int y=cut','if(sourceFoot)footing(bits,col,p,lo)','if(routeClear)for','rotated==cell.state()?cell:new Source','sourceColumn(geom,pair.getX(),pair.getZ())==null'):
 assert t in J,t
def simulate(case,new):
 buried,mine,complex,deck,rows,route,col,top=case
 bits=set();unknown=False
 def foot(y):
  nonlocal unknown
  for n in range(y-1,-5,-1):
   if col[n+4]==2:return
   if n==-4 or col[n+4]==3:unknown=True;return
   bits.add(n)
 def put(y):
  if -4<=y<=20:bits.add(y)
 if not new:
  # Literal previous order, independent branch predicates and tie-first
  # route highest selection. Both native queries were unconditional.
  ncol=nheight=1
  if rows:
   lo,hi=rows[0][0],rows[-1][0];cut=min(hi,max(lo,deck+1))
   for y,state in rows:put(y)
   if not buried:
    for y in range(cut,min(20,max(hi,top))+1):
     if col[y+4]!=0:put(y)
   if (complex or rows[0][0]<=deck)and rows[0][1]==2:foot(lo)
  highest=None
  for y,state,foundation in route:
   put(y)
   if foundation:foot(y)
   if highest is None or y>highest[0]:highest=(y,state,foundation)
  if not mine and highest is not None and highest[1]==0:
   for y in range(highest[0]+1,min(20,top)+1):put(y)
 else:
  sourceFoot=bool(rows and (complex or rows[0][0]<=deck) and rows[0][1]==2)
  sourceClear=bool(rows and not buried);routeFoot=any(f for _,_,f in route)
  highest=max(route,key=lambda r:r[0])if route else None
  routeClear=bool(not mine and highest and highest[1]==0)
  ncol=int(sourceFoot or sourceClear or routeFoot)
  nheight=int(sourceClear or routeClear)
  if rows:
   for y,s in rows:put(y)
   lo,hi=rows[0][0],rows[-1][0];cut=min(hi,max(lo,deck+1))
   if sourceClear:
    for y in range(cut,min(20,max(hi,top))+1):
     if col[y+4]!=0:put(y)
   if sourceFoot:foot(lo)
  for y,s,f in route:
   put(y)
   if f:foot(y)
  if routeClear:
   for y in range(highest[0]+1,min(20,top)+1):put(y)
 return bits,unknown,ncol,nheight
rng=random.Random(12001);tot=[0,0,0,0]
for i in range(8000):
 buried=bool(rng.randrange(2));mine=buried and bool(rng.randrange(2));complex=buried and bool(rng.randrange(2));deck=rng.randrange(0,15)
 rows=sorted((y,rng.randrange(3))for y in rng.sample(range(-2,19),rng.randrange(0,9)))
 route=[(rng.randrange(-2,19),rng.randrange(3),bool(rng.randrange(2)))for _ in range(rng.randrange(0,8))]
 col=[rng.randrange(4)for _ in range(25)];top=rng.randrange(-4,21);case=(buried,mine,complex,deck,rows,route,col,top)
 a=simulate(case,False);b=simulate(case,True);assert a[:2]==b[:2] and b[2]<=a[2] and b[3]<=a[3]
 for j,v in enumerate(a[2:]+b[2:]):tot[j]+=v
def source(asset,offset):
 n=nbt_lite(gzip.decompress((D/(asset+'.nbt')).read_bytes()));o=tuple(offset)
 return {tuple(a+b for a,b in zip(b['pos'],o)):n['palette'][b['state']]['Name']for b in n['blocks']}
def stat(parts):
 rows={};cols=defaultdict(list)
 for a,o in parts:
  current=source(a,o);assert not rows.keys()&current.keys();rows.update(current)
 for (x,y,z),state in rows.items():
  if state!='minecraft:structure_void':cols[x,z].append((y,state))
 return dict(sourceRows=len(rows),sourceColumns=len(cols),airFirstColumns=sum(min(v)[1]=='minecraft:air'for v in cols.values()),exactAirRows=sum(s=='minecraft:air'for s in rows.values()))
c=json.loads((R/'docs/world/reshape/mine-network-contract.json').read_text());result={}
for arm in ('0','1'):
 parts=[('ancient/expansion_mine_'+arm,(0,0,0))]+[(m['asset'].split(':',1)[1],m['offset'])for m in c['variants'][arm]['modules']]
 result['mine_'+arm]=stat(parts)
c=json.loads((R/'docs/world/reshape/royal-court-contract.json').read_text());parts=[('ancient/waystation_living_railway',(0,0,0)),('ancient/living_power',(2,1,-9)),('ancient/living_storage',(9,1,-9)),('ancient/living_quarters',(16,1,-9)),('ancient/rail_station',(-1,10,-11)),('ancient/library',(17,10,15)),('ancient/mechanical_yard',(6,25,15))]+[(m['asset'].split(':',1)[1],m['offset'])for m in c['modules']]
result['royal_representative']=stat(parts)
print(json.dumps(dict(scope='actual source column opportunity if visited by a native protection relation; not actual native calls or RSS; route-only columns unchanged',syntheticBitDemandCases=8000,syntheticCallsBeforeAfter=tot,sourceOpportunity=result),indent=2))
