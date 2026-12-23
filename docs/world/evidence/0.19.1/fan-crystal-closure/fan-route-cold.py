"""Trace a cold natural fan from its owned room into unmodified cave air, without placing blocks."""
import sys,json
from pathlib import Path
from functools import lru_cache
from collections import deque
tools=Path('/workspace/scratch/8b668d397669/qa-repo/tools')
sys.path.insert(0,str(tools/'fixtures/far_rift_life'))
from collect_saved_population import read_chunk,Terrain,palette
root=Path(sys.argv[1]);x,y,z,r=map(int,sys.argv[2:6]);assert ((x//16*17 ^ z//16 ^ y)&1)==1 or sys.argv[6:]==['--vault-route-control']
def world(a,h,b):
 a,b=((a,b),(15-b,a),(15-a,15-b),(b,15-a))[r]
 return a+x,h+y,b+z
def local(X,Y,Z):return ((X-x,Y-y,Z-z),(Z-z,Y-y,15-(X-x)),(15-(X-x),Y-y,15-(Z-z)),(15-(Z-z),Y-y,X-x))[r]
@lru_cache(maxsize=9)
def c(cx,cz):
 n=read_chunk(root/'region',cx,cz)
 if n is None:return None
 t=Terrain(n)
 return t if t.full else None
def state(q):
 X,Y,Z=q
 t=c(X//16,Z//16)
 if t is None:return None
 sec=t.section.get(Y//16)
 if sec is None:return None
 return palette(sec['block_states'],Y%16*256+Z%16*16+X%16,4)
def name(q):return (state(q) or {}).get('Name')
air={'minecraft:air','minecraft:cave_air'}
solid={'minecraft:'+k for k in ('stone','deepslate','tuff','calcite','granite','diorite','andesite','dirt','gravel','andesite','smooth_basalt')}
def stand(q):
 X,Y,Z=q
 return name(q) in air and name((X,Y+1,Z)) in air and name((X,Y-1,Z)) in solid
def inside(X,Y,Z):
 a,h,b=local(X,Y,Z)
 return 4<=a<=11 and -2<=h<=4 and 7<=b<=20
origin=world(8,1,8);assert stand(origin),origin
past=[origin];queue=deque(past);pre={origin:None};best=None;near=None
while queue:
 p=queue.popleft()
 if local(*p)[2]>=15:
  best=p;break
 if local(*p)[2]==14 and near is None:near=p
 X,Y,Z=p
 for a,b in ((1,0),(0,1),(-1,0),(0,-1)):
  for h in (0,):
   n=(X+a,Y+h,Z+b)
   if n in pre or not inside(*n) or not stand(n):continue
   if h==1 and name((X,Y+2,Z)) not in air:continue
   if h==-1 and name((n[0],n[1]+2,n[2])) not in air:continue
   pre[n]=p;queue.append(n)
if best is None: best=near
assert best is not None, f'No conservative cold exit to native caves after examining {len(pre)} cells'
outside_depth=local(*best)[2]
path=[]
while best is not None:path.append(best);best=pre[best]
assert world(7,1,11) in path or world(8,1,11) in path, path
print(json.dumps(dict(route=path,clean_reciprocal=list(reversed(path)),center_path_cells=len(path),outside_depth=outside_depth,scope='path starts in unmodified native cave and goes through exact fan sill; no human movement yet',max_step=max(abs(a[1]-b[1]) for a,b in zip(path,path[1:]))),indent=2))
