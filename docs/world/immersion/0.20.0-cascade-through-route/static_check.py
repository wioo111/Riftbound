from collections import deque
import json,random,sys
from pathlib import Path
W=9;N=81
def idx(x,z):return (x+4)*W+z+4
def neighbors(i):
 x,z=divmod(i,W)
 return [n for n in (i-W if x>0 else -1,i+W if x<W-1 else -1,i-1 if z>0 else -1,i+1 if z<W-1 else -1) if n>=0]
def components(o):
 c=[0]*N;label=0
 for i in range(N):
  if not o[i] or c[i]:continue
  label+=1;c[i]=label;q=[i]
  for cell in q:
   for n in neighbors(cell):
    if o[n] and not c[n]:c[n]=label;q.append(n)
 return c
def boundary(i):x,z=divmod(i,W);return x in (0,W-1) or z in (0,W-1)
def impl(pts):
 before=[(i//W-4,i%W-4)in pts for i in range(N)]
 after=[b and abs(i//W-4)+abs(i%W-4)>1 for i,b in enumerate(before)]
 old,now=components(before),components(after);mapping=[0]*(N+1)
 for i in range(N):
  if not boundary(i) or not old[i]:continue
  if not now[i]:return False
  if not mapping[old[i]]:mapping[old[i]]=now[i]
  elif mapping[old[i]]!=now[i]:return False
 return True
def reach(nodes,start):
 q=deque([start]);seen={start}
 while q:
  x,z=q.popleft()
  for t in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
   if t in nodes and t not in seen:seen.add(t);q.append(t)
 return seen
def oracle(pts):
 after={p for p in pts if abs(p[0])+abs(p[1])>1};b={p for p in pts if max(map(abs,p))==4}
 return all((reach(pts,p)&b)<=(reach(after,p)&b) for p in b)
bad={(x,0)for x in range(-4,5)}|{(x,2)for x in range(-2,3)}
good=bad|{(-2,1),(2,1)}
niche={(0,0)}|{(x,2)for x in range(-2,3)}
# Actual preserved natural block read, and conservative restoration of only
# the five authored projections where the current support and feet qualify.
actual={(-4,0),(-3,-2),(-3,0),(-3,1),(-2,-3),(-2,-2),(-2,-1),(-2,0),(-2,1),(-2,2),(-1,-3),(-1,-2),(-1,-1),(-1,1),(0,-3),(0,-2),(1,-2),(1,-1)}
reconstructed=actual|{(-1,0),(0,-1),(0,0),(0,1),(1,0)}
rows=[]
for name,p,expected in [('bad',bad,False),('good',good,True),('niche',niche,True),('natural-conservative-reconstruction',reconstructed,True)]:
 assert impl(p)==oracle(p)==expected;rows.append((name,len(p),expected))
rng=random.Random(61)
for k in range(4096):
 pts={(x,z)for x in range(-4,5)for z in range(-4,5)if rng.random()<((k%10+1)/11)}
 assert impl(pts)==oracle(pts),k
print(json.dumps(dict(cases=rows,fuzz_oracle_agree=4096,source='pure Python same component mapping vs independent set BFS; no Java/source native claim',natural_post_nodes=len(actual),natural_post_connected=len(reach(actual,(-2,0)))==len(actual),scope='flat-only graph; snapshot reconstructed from actual cold generated terrain, no original pre-generation world claim'),indent=2))
