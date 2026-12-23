from pathlib import Path
import io,struct,gzip,zlib,functools,math,heapq,json
q=Path(__file__).resolve().parent.parent;world=q.parent/'qa-route271-gui/lost-village-specific-candidate/native-fixture/run-12042-cursed-A/LostChart271Synthetic'
s=(q/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':lambda maxsize:functools.lru_cache(maxsize=min(maxsize,96)),'LEVEL':world};exec(s[s.index('def nbt'):s.index('# Geometry proof')],ns)
sta=ns['state'];ch=ns['chunk']
solid={'minecraft:grass_block','minecraft:dirt','minecraft:coarse_dirt','minecraft:rooted_dirt','minecraft:podzol','minecraft:stone','minecraft:cobblestone','minecraft:andesite','minecraft:granite','minecraft:diorite','minecraft:gravel','minecraft:sand','minecraft:clay','minecraft:mud','minecraft:moss_block','minecraft:oak_planks','minecraft:spruce_planks'}
free={'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:grass','minecraft:tall_grass','minecraft:fern','minecraft:large_fern'}
@functools.lru_cache(maxsize=90000)
def cell(p): 
 x,y,z=p;c=ch('region',x>>4,z>>4)
 return sta(x,y,z) if c and c['Status']=='minecraft:full' else 'UNLOADED'
def add(p,dx,dy,dz):return(p[0]+dx,p[1]+dy,p[2]+dz)
@functools.lru_cache(maxsize=45000)
def stand(p):return cell(p) in free and cell(add(p,0,1,0)) in free and cell(add(p,0,-1,0)) in solid
out=[]
for start in [(-530,67,1754)]:
 assert stand(start), (start,cell(start),cell(add(start,0,-1,0)))
 pq=[(0,start)];cost={start:0};prev={start:None};goal=None
 nearest=(0,start)
 while pq and len(cost)<100000:
  n,p=heapq.heappop(pq)
  if n!=cost[p]:continue
  d=(p[0]-start[0])**2+(p[2]-start[2])**2
  if d>nearest[0]:nearest=(d,p)
  if d>=140**2:goal=p;break
  if n>500:continue
  for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
   for dy in (0,-1):
    a=add(p,dx,dy,dz)
    if abs(a[0]-start[0])>160 or abs(a[2]-start[2])>160 or not stand(a):continue
    if dy and cell(add(p if dy>0 else a,0,2,0)) not in free:continue
    v=n+1+abs(dy)*4
    if v<cost.get(a,9999):cost[a]=v;prev[a]=p;heapq.heappush(pq,(v,a))
 end=goal if goal else nearest[1];r=[];p=end
 while p is not None:r.append(p);p=prev[p]
 r.reverse();details=dict(start=start,end=end,net=math.sqrt((end[0]-start[0])**2+(end[2]-start[2])**2),walkSteps=len(r)-1,stepsUp=sum(r[i+1][1]>r[i][1] for i in range(len(r)-1)),stepsDown=sum(r[i+1][1]<r[i][1] for i in range(len(r)-1)),cost=cost[end],explored=len(cost),fullRoute=bool(goal),path=r)
 out.append(details);print({k:v for k,v in details.items() if k!='path'},flush=True)
(q/'drowner-shore-fix/new-swamp-path-v1.json').write_text(json.dumps(dict(seed=12001,world=str(world),results=out),indent=2))
