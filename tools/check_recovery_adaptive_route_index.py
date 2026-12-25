#!/usr/bin/env python3
"""Independent deterministic source-route grouping and stable signature model.
No JVM, actual terrain admissions, native TPS, or RSS claim.
"""
import hashlib,json,random
from collections import defaultdict
from pathlib import Path
R=Path(__file__).resolve().parents[1];J=(R/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
for t in ('WeakReference<RouteIndex> routeIndexMemo','for(var route:routes)for(var row:routeCells(route,family))','ordered.add(row);long tile=new ChunkPos(row.pos()).toLong()','byTile.computeIfAbsent(tile,k->new ArrayList<>()).add(row)','List.copyOf(ordered),Map.copyOf(byTile)','routeIndex().ordered()','routeIndex().byTile().getOrDefault(chunk.toLong(),List.of())','special.putIfAbsent(row.pos(),row)!=null','hit.origin()==origin&&hit.rotation()==turn','if(getPosition().asLong()==origin&&getRotation()==turn)signatureMemo'):
 assert t in J,t
DIRECTIONS={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}
# Mirror the authored SurfaceRoute cells descriptor algorithm in independent
# Python with state+foundation identity, including the mine's covered climb.
def cells(start,forward,end,length,sea,mode,mine):
 x,grade,z=start;dx,dz=DIRECTIONS[forward];dd=(end>grade)-(end<grade);delta=end-grade;out={}
 def at(a,b,y):return (x+dx*a-dz*b,y,z+dz*a+dx*b)
 def put(p,s,f):
  row=(p,s,f)
  if p in out:assert out[p]==row
  else:out[p]=row
 def platform(a,y,s):
  for b in (-1,0,1):
   put(at(a,b,y),s,True)
   for h in (1,2,3):put(at(a,b,y+h),'air',False)
 if abs(delta)<=length-2:
  for a in range(length):
   y=grade+dd*min(abs(delta),a);prior=grade+dd*min(abs(delta),max(0,a-1));nxt=grade+dd*min(abs(delta),a+1)
   platform(a,y,'stairs_back'if prior>y else 'stairs_forward'if nxt>y else 'stone')
 else:
  for a in range(4):platform(a,grade,'stone')
  low,high=sorted((grade,end))
  for a in (4,5):
   for b in (-1,0,1):put(at(a,b,low),'stone',True)
   for y in range(low+1,high+3):
    put(at(a,-1,y),'stone',False);put(at(a,1,y),'stone',False);put(at(a,0,y),'ladder'if y<=high+1 else'air',False)
  for a in range(6,length):platform(a,end,'stone')
 if mode=='WET':
  for y in range(sea-2,end+3):
   for b in (-1,1):put(at(length,b,y),'stone',y==sea-2)
   if y>=sea-1:put(at(length,0,y),'ladder_water'if y<sea else'ladder'if y<=end+1 else'air',False)
 elif mode=='OWNED_LANDING':
  for b in (-1,0,1):
   put(at(length,b,end),'stone',True);put(at(length,b,end+1),'fence',False);put(at(length,b,end+2),'air',False)
 if mine and delta>length-2:
  def shell(p):out.setdefault(p,(p,'stone',False))
  for a in range(4):
   for b in (-2,2):
    for y in range(grade+1,grade+5):shell(at(a,b,y))
   for b in (-1,0,1):shell(at(a,b,grade+4))
  for b in (-1,0,1):
   for y in range(grade+4,end):shell(at(3,b,y))
   for y in range(grade+1,end):shell(at(6,b,y))
 return list(out.values())
def tile(row):return(row[0][0]//16,row[0][2]//16)
rng=random.Random(12001);compared=0;duplicates=0
for i in range(1000):
 source=(rng.randrange(-128,129),rng.randrange(-62,101),rng.randrange(-128,129))
 groups=[]
 for _ in range(4):
  x,y,z=source;direction=rng.choice(tuple(DIRECTIONS));length=rng.choice((16,24));end=rng.randrange(-62,301);mode=rng.choice(('DRY','OWNED_LANDING','WET'))
  if mode=='WET':end=max(63,end)
  groups.append(cells(source,direction,end,length,63,mode,bool(rng.randrange(2))))
 if i%4==0:groups.append(groups[0]) # retain deliberate duplicate positions and order
 flat=[row for g in groups for row in g];idx=defaultdict(list)
 for row in flat:idx[tile(row)].append(row)
 assert sum(map(len,idx.values()))==len(flat)
 for key,group in idx.items():
  legacy=[row for g in groups for row in g if tile(row)==key]
  assert legacy==group
  if len(set(row[0]for row in group))!=len(group):duplicates+=1
  compared+=1
def packed(p):
 x,y,z=p;v=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
 return v-2**64 if v>=2**63 else v
def previous(family,root,origin,turn,children,route):
 text=f'{family}|{root}|{packed(origin)}|{turn}'
 for k,a in children:text+=f'|{k}:{a}'
 for p,d,end,n,sea,mode in route:text+=f'|{packed(p)}:{d}:{end}:{n}:{sea}:{mode}'
 return hashlib.sha256(text.encode()).hexdigest()
# The cached key never substitutes another origin/turn, including signed
# packed values. Source family/child roster/routes stay immutable per piece.
route=[((-280,12,33),'north',214,24,63,'DRY')]
children=[('royal','riftstrata:reshape/royal_court/processional_rotunda')]
memo={};signatures=0
for origin,turn in [((-280,10,33),'NONE'),((-281,10,33),'NONE'),((-280,10,33),'CLOCKWISE_180'),((-280,10,33),'NONE')]*30:
 key=(packed(origin),turn)
 if key not in memo:memo={key:previous('waystation_court',-23,origin,turn,children,route)}
 assert memo[key]==previous('waystation_court',-23,origin,turn,children,route);signatures+=1
print(json.dumps(dict(scope='synthetic exact route descriptor/order and stable witness format; no native performance',
 groupedTileComparisons=compared,duplicateContainingTiles=duplicates,syntheticSignatureMoveChecks=signatures),indent=2))
