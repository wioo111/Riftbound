from check import *
def component(s):
 q=deque([s]);dist={s:0}
 while q:
  u=q.popleft()
  for t in links(u):
   if t not in dist:
    dist[t]=dist[u]+1;q.append(t)
 return dist
if __name__=='__main__':
 dist=component((91,198,34));print('reachable supports',len(dist))
 fail=0
 for x,z,y in loot:
  steps=[dist[x+i,z+k,y-1] for i,k in faces if (x+i,z+k,y-1) in dist]
  if not steps: print('isolated chest:',x,z,y);fail+=1
 for kind,x,z,y in mobs:
  if (x,z,y-1) not in dist:print('isolated mob:',kind,x,z,y);fail+=1
 for key,(bounds,spawns) in zones.items():
  a,c,h,b,d,k=bounds
  if not any(a<=x<=b and c<=z<=d and h<=y+1<=k for (x,z,y) in dist):print('isolated zone',key);fail+=1
 print('checks',len(loot)+len(mobs)+len(zones),'isolated',fail)
 if fail:sys.exit(1)
