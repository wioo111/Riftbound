"""Local two-block clearance and stair continuity regression tests, in (x,z,support_y)."""
from world import *
from collections import deque
def isair(m):
 return m=='air' or m.startswith(('ladder','rail','powered_rail','iron_door','red_carpet','stone_pressure_plate','dead_bush','spruce_pressure_plate','tripwire','lever','light_weighted_pressure_plate'))
def issolid(m):
 return not isair(m) and not any(s in m for s in ['_fence','_wall','_trapdoor','_pane','_bars','chest','slab','bed:','chain','lantern','water','brewing','cactus','magma','torch','pot','campfire','bell','candle','skull','cobweb'])
air=np.array(list(map(isair,pal)))[V]
floor_ok=np.array(list(map(issolid,pal)))[V]
walk=floor_ok&np.roll(air,-1,2)&np.roll(air,-2,2)
def valid(pt):
 x,z,h=pt
 return 0<x<W-1 and 0<z<D-1 and 1<=h<H-3 and (walk[x,z,h] or (g(x,z,h+1).startswith('ladder:') and air[x,z,h+2]))
faces={(1,0):'east',(-1,0):'west',(0,-1):'north',(0,1):'south'}
def links(pt,jump=False):
 x,z,h=pt
 if 'ladder' in g(x,z,h+1) or 'ladder' in g(x,z,h):
  for y in [h+1,h-1]:
   if valid((x,z,y)) and ('ladder' in g(x,z,y+1) or walk[x,z,y]):yield (x,z,y)
 for (dx,dz),face in faces.items():
  a=x+dx;b=z+dz
  if not (0<a<W-1 and 0<b<D-1):continue
  if walk[a,b,h]:yield (a,b,h)
  if g(a,b,h+1).startswith('ladder:') and valid((a,b,h)):yield (a,b,h)
  if walk[a,b,h+1] and air[x,z,h+3] and (jump or '_stairs:facing='+face in g(a,b,h+1) or 'ladder:' in g(x,z,h+1)):yield a,b,h+1
  if walk[a,b,h-1] and air[a,b,h+2] and (jump or '_stairs:facing='+faces[-dx,-dz] in g(x,z,h)):yield a,b,h-1
  if g(a,b,h).startswith('ladder:') and air[a,b,h+1] and air[a,b,h+2]:yield a,b,h-1
def route(s,t,jump=False,limit=160):
 if not valid(s) or not valid(t):return []
 dq=deque([(s,0)]);prev={s:None}
 while dq:
  u,d=dq.popleft()
  if u==t:
   path=[]
   while u is not None:path.append(u);u=prev[u]
   return path[::-1]
  if d>=limit:continue
  for p0 in links(u,jump):
   if p0 not in prev:prev[p0]=u;dq.append((p0,d+1))
 return []
def detail(q):
 x,z,y=q;return [g(x,z,h) for h in range(y,y+3)]
routes={
'cart':[(91,198,34),(84,190,34),(84,187,36)],
'cart2':[(113,138,34),(119,136,34),(119,133,36)],
'approach':[(91,198,34),(103,157,34),(104,145,34),(91,131,34),(91,123,34)],
'upper':[(91,123,34),(100,121,34),(100,114,40),(105,116,40),(106,109,40),(113,109,40),(125,109,37),(133,103,37)],
'kitchen':[(103,157,34),(76,144,34),(76,104,34),(81,103,34),(81,108,34),(91,123,34)],
'front':[(104,145,34),(113,121,34),(133,114,34),(133,103,37),(136,94,37)],
'west':[(113,121,34),(113,98,34),(131,99,37)],
'down':[(91,123,34),(82,120,34),(82,108,24),(100,107,24),(132,107,24),(143,90,24),(143,104,37),(133,103,37)],
'seam':[(100,107,24),(100,81,14),(91,77,14),(90,66,14),(110,65,14)],
'rail':[(100,81,14),(110,76,14),(110,65,14),(110,54,14),(110,39,14)],
'deep':[(110,39,14),(110,35,14),(110,25,6),(110,12,6),(110,9,9)],
'ladder':[(110,54,14),(115,54,14),(116,54,38),(116,64,38),(110,73,38),(110,81,34),(113,98,34)],
'pit':[(116,64,38),(145,55,38),(134,55,30),(125,51,30),(134,51,22),(136,45,22),(127,45,14),(127,39,14),(110,39,14)],
'trestle':[(145,55,38),(154,58,38),(154,49,42),(114,46,42),(56,46,42),(56,58,38),(109,64,38)],
'chapel':[(76,104,34),(66,100,34),(66,89,41),(66,80,41),(74,84,41),(77,83,41),(76,83,55)],
'graveyard':[(66,80,41),(59,75,41),(54,74,41)],
'vault':[(113,98,34),(100,103,34),(92,101,34),(92,92,36),(92,86,36),(87,86,36)],
'watch':[(104,145,34),(115,154,34),(116,154,47)],
'inn':[(113,121,34),(125,145,34),(125,139,39),(130,129,39),(136,129,39)],
'grocer':[(76,144,34),(63,139,34),(63,130,34),(60,124,34)],
'stable':[(76,144,34),(72,153,34)],
'forge':[(110,81,34),(138,80,34),(141,76,34)],
'return':[(110,9,9),(100,12,6),(94,14,6),(91,14,6),(76,29,11),(61,44,16),(51,54,16),(51,80,41),(54,83,41),(59,75,41)],
'freight':[(113,121,34),(160,100,34),(160,81,35),(164,81,35)]}
if __name__=='__main__':
 failed=0;total=0
 for label,seq in routes.items():
  if sys.argv[1:] and label not in sys.argv[1:]:continue
  lengths=[]
  for s,t in zip(seq,seq[1:]):
   total+=1
   dist=sum(abs(a-b) for a,b in zip(s,t));limit=int(dist*1.65+9)
   r=route(s,t,limit=limit);rb=route(t,s,limit=limit)
   if not r or not rb:
    failed+=1
    print('FAIL',label,s,t,'blocked',[(q,detail(q)) for q in (s,t) if not valid(q)],'jump',len(route(s,t,True,limit)),'forward',len(r),'back',len(rb))
   lengths.append(len(r)-1)
  print(label,lengths)
 print('Checks',total,'failed',failed)
 for pos in loot:
  x,z,y=pos
  if not g(*pos).startswith('chest:') or not air[x,z,y+1] or not issolid(g(x,z,y-1)):print('bad loot',pos,[g(x,z,h) for h in [y-1,y,y+1]])
 for name,x,z,y in mobs:
  if not walk[x,z,y-1]:print('bad mob',name,x,z,y,detail((x,z,y-1)))
 if failed:sys.exit(1)
