"""Offline review dolly. Each segment follows walkable support cells. Output camera coordinates, no simulated HUD or entities."""
from check import *
from scipy.ndimage import gaussian_filter1d
FPS=24
tracks=[
 ('gate',[(103,173,34),(103,158,34),(103,151,34),(96,151,34),(96,146,34),(91,146,34),(91,123,34)],4.35,0.18,[(0,99,133,43),(.25,95,128,44),(.47,91,125,44),(.66,91,124,41),(.87,91,113,38),(1,97,115,38)]),
 ('saloon',[(91,123,34),(100,121,34),(100,115,40),(105,115,40),(106,109,40),(113,109,40),(125,109,37)],3.85,0.18,[(0,99,116,38),(.19,100.5,114.5,41.7),(.27,102,114.5,42.35),(.34,106.5,115.6,42.3),(.406,112,115.9,42),(.49,108,109,42),(.56,112,108,42),(.67,131,106,42),(.84,136,105,41),(1,137,103,41)]),
 ('cells',[(132,91,24),(132,101,24),(132,107,24),(121,107,24)],4.0,.1,[(0,130,97,26),(.38,133,109,27),(.57,127,107,26),(.72,118,107,26),(1,104,107,26)]),
 ('mine',[(100,105,24),(100,81,14),(100,76,14)],4.25,0.08,[(0,100,92,21),(.68,100,77,16),(1,110,75,17)]),
 ('rail',[(83,46,42),(109,46,42)],4.4,.09,[(0,112,45,45),(.6,122,48,48),(1,122,48,60)]),
 ('hall',[(110,39,14),(110,35,14),(110,25,6),(110,12,6),(110,9,9)],3.8,.13,[(0,110,30,12),(.17,110,24,9),(.44,110,11,12),(.70,110,10,13),(.9,110,8,11),(1,110,7,11.5)])]
def cameras():
 idx=0
 for label,steps,speed,dusk,targets in tracks:
  path=[]
  for s,t in zip(steps,steps[1:]):
   seq=route(s,t,limit=50)
   assert seq,(s,t)
   path+=seq[:-1]
  path.append(t)
  n=len(path)
  p=np.array(path,dtype=float)
  p+=np.array([.5,.5,2.62])
  # Mid-stair interpolation and short-radius corner easing. Reject any intersected head block.
  for j,(x,z,h) in enumerate(path):
   if 'stairs' in g(x,z,h):p[j,2]-=.24
  p=gaussian_filter1d(p,.46,axis=0,mode='nearest')
  frames=round((n-1)/speed*FPS)
  q=np.linspace(0,1,frames)
  pos=np.stack([np.interp(q*(n-1),np.arange(n),p[:,i]) for i in range(3)],axis=1)
  tar=np.array(targets)
  focus=np.stack([np.interp(q,tar[:,0],tar[:,k]) for k in range(1,4)],axis=1)
  focus=gaussian_filter1d(focus,4,axis=0)
  for j,(eye,aim) in enumerate(zip(pos,focus)):
   x,z,y=eye
   assert air[int(x),int(z),int(y)],(label,j,eye,g(int(x),int(z),int(y)))
   assert np.linalg.norm(eye-aim)>1,(label,j,eye,aim)
   line=' '.join(f'{val:.4f}' for val in [*eye,*aim,91,dusk])
   print(f'motion/f{idx:04d}',line)
   idx+=1
  print(label,n,frames,idx,file=sys.stderr)
if __name__=='__main__':cameras()
