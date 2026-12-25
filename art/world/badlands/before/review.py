from check import *
from pathlib import Path
from support import faults
def verify(cameras):
 for line in open(cameras):
  name,x,z,y,*rest=line.split()
  if float(y)>76:continue
  q=int(float(x)),int(float(z)),int(round(float(y)-2.62))
  assert valid(q),(name,q,detail(q))
  assert abs(float(y)-2.62-q[2])<1e-5,(name,q)
 print('valid eye heights',cameras)
def controls():
 for q in [(93,14,6),(91,86,36)]:
  assert all('iron_door:' in g(q[0],q[1],q[2]+dy) for dy in [1,2])
  assert walk[q];walk[q]=False
 assert g(94,13,8)=='lever:face=wall,facing=east' and issolid(g(93,13,8))
 assert g(90,86,37)==g(92,86,37)=='stone_pressure_plate'
 assert not route((94,14,6),(91,14,6),limit=85)
 assert not route((92,86,36),(87,86,36),limit=50)
 for q in [(93,14,6),(91,86,36)]:walk[q]=True
 assert route((94,14,6),(91,14,6)) and route((92,86,36),(87,86,36))
 assert 'east' in g(109,121,35) and 'west' in g(118,121,35)
 assert all(g(x,121,35).startswith('tripwire:') for x in range(110,118))
 assert g(108,121,36).startswith('bell:') and all(issolid(g(x,121,35)) for x in [108,119])
 path=route((113,130,34),(113,112,34))
 assert any(110<=x<=117 and z==121 for x,z,y in path)
 for k in ['upper','kitchen','down']:
  for s,t in zip(routes[k],routes[k][1:]):
   r=route(s,t);assert r and all(not (110<=x<=117 and z==121 and h==34) for x,z,h in r)
 print('locks, alarm and bypasses OK')
def boxes():
 for pos in loot:
  x,z,y=pos
  assert g(*pos).startswith('chest:') and air[x,z,y+1] and issolid(g(x,z,y-1)),pos
  assert any(valid((x+dx,z+dz,y-1)) for dx,dz in faces),pos
 for name,x,z,y in mobs:
  assert walk[x,z,y-1] and len(list(links((x,z,y-1))))>=1,(name,x,z,y)
  assert (x,z,y) not in loot
 print(len(loot),'static containers,',len(mobs),'spawn points checked')
if __name__=='__main__':
 assert not list(faults()),list(faults())
 controls();boxes()
 if sys.argv[1:]:verify(sys.argv[1])
