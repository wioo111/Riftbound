from check import *
from collections import Counter
bkg=dict(north=(0,1),south=(0,-1),west=(1,0),east=(-1,0))
def faults():
 for i,n in enumerate(pal):
  if not any(w in n for w in ['ladder','lantern','rail:','red_sand','gravel','chest:','cactus','dead_bush','pressure_plate','bell:','flower_pot','anvil','bed:','carpet']):continue
  if 'sandstone' in n:continue
  for x,z,y in np.argwhere(V==i):
   a,b,h=int(x),int(z),int(y)-1
   if n.startswith('ladder'):
    xx,zz=bkg[n.split('=')[1]];a+=xx;b+=zz;h+=1
   if 'hanging' in n or n.startswith('bell:attachment=ceiling'):h+=2
   ground=g(a,b,h)
   if ground=='air' or ('rail:' in n and not issolid(ground)) or ('ladder:' in n and not issolid(ground)) or (n.startswith('cactus') and (ground not in ['cactus','red_sand'] or any(issolid(g(x+dx,z+dz,y)) for dx,dz in faces))):yield n,tuple(map(int,[x,z,y])),ground
if __name__=='__main__':
 bad=list(faults())
 print(Counter(t for t,_,_ in bad))
 print([q for q in bad if q[0] not in ('red_sand','dead_bush','gravel')][:70])
