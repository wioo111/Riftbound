"""Verify head, torso and side clearance for the moving eye point. Step transitions
allow up to 0.6 block foot rise. Does not emulate Forge NPC movement."""
import numpy as np,math
from check import *
from collections import Counter
def collisions():
 bad=[]
 for frame,line in enumerate(open('motioncams')):
  x,z,y,*_=map(float,line.split()[1:])
  for i in range(math.floor(x-.299),math.floor(x+.299)+1):
   for k in range(math.floor(z-.299),math.floor(z+.299)+1):
    for j in range(math.floor(y-1.62+.60),math.floor(y+.18)+1):
     if air[i,k,j]:continue
     m=g(i,k,j)
     if 'stairs' in m and 'half=top' not in m:
      top=j+.5
      d=m.split('facing=')[1]
      dx,dz=next(a for a,b in faces.items() if b==d)
      if (x-i-.5)*dx+(z-k-.5)*dz>-.3:top=j+1
      if y-1.62+.601>=top:continue
     bad.append((frame,i,k,j,m,round(y,3)))
 return bad
if __name__=='__main__':
 bad=collisions()
 print('frames with interference',len(set(e[0] for e in bad)))
 if bad:
  print(Counter(e[1:5] for e in bad));print(bad[:10]);sys.exit(1)
