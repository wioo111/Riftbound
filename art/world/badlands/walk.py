"""Offline review dolly. Each segment follows walkable support cells. Output camera coordinates, no simulated HUD or entities."""
from check import *
from scipy.ndimage import gaussian_filter1d
FPS=24
tracks=[
 ('road',[(92,194,34),(92,177,34)],3.45,.98,[(0,101,159,41),(.58,100,159,41),(1,100,140,43)]),
 ('gate',[(103,173,34),(103,158,34),(103,151,34),(96,151,34),(96,146,34),(91,146,34),(91,123,34)],4.35,0.18,[(0,99,133,43),(.25,95,128,44),(.47,92.5,127,43.5),(.72,92.5,127,43.0),(.88,91,113,38),(1,97,115,38)]),
 ('saloon',[(91,123,34),(100,121,34),(100,115,40),(105,115,40),(106,109,40),(113,109,40),(125,109,37)],3.85,0.18,[(0,99,116,38),(.19,100.5,114.5,41.7),(.27,102,114.5,42.35),(.34,106.5,115.6,42.3),(.406,112,115.9,42),(.49,108,109,42),(.56,112,108,42),(.67,131,106,42),(.84,136,105,41),(1,137,103,41)]),
 ('chapel',[(66,99,34),(66,89,41),(66,80,41),(66,73,41)],3.3,.98,[(0,67,85,50),(.24,66,70,48),(.5,66,70,46),(.78,64,71,46),(1,66,67,46)]),
 ('cells',[(132,91,24),(132,101,24),(132,107,24),(121,107,24)],4.0,.1,[(0,130,97,26),(.38,133,109,27),(.57,127,107,26),(.72,118,107,26),(1,104,107,26)]),
 ('mine',[(100,105,24),(100,81,14),(100,76,14)],4.25,0.08,[(0,100,92,21),(.68,100,77,16),(1,110,75,17)]),
 ('rail',[(83,46,42),(109,46,42)],4.4,.09,[(0,112,45,45),(.6,122,48,48),(1,122,48,60)]),
 ('hall',[(110,39,14),(110,35,14),(110,25,6),(110,12,6),(110,9,9)],3.8,.13,[(0,110,30,12),(.17,110,24,9),(.44,110.5,9,15),(.56,110.5,9,15.6),(.72,110.5,9,14.5),(.90,110.5,8.5,10.8),(1,110.5,8.3,10.5)])]
def cameras():
 idx=0;rows=[];labels=[]
 from pathlib import Path
 from atmosphere import frames_for,save_edits
 for label,steps,speed,dusk,targets in tracks:
  dusk=.98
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
  if label=='gate':
   i=np.argmin(abs(pos[:,1]-145.8))
   pos=np.insert(pos,i,np.tile(pos[i],(25,1)),axis=0)
   focus=np.insert(focus,i,np.tile(focus[i],(25,1)),axis=0)
  if label=='hall':
   # Hold at the chest. Move backwards along real supports, then face the side exit.
   cache_frame=idx+len(pos)+12
   back=[(110,9,9),(110,12,6),(110,19,6),(108,21,6),(106,22,6),(99,22,6),(99,12,6),(95,12,6),(95,14,6)]
   r=[]
   for u,v in zip(back,back[1:]):
    segment=route(u,v,limit=14);assert segment,(u,v)
    r.extend(segment[:-1])
   r.append(v)
   print('return route',r,file=sys.stderr)
   eye=np.array(r,dtype=float)+np.array([.5,.5,2.62])
   for j,q in enumerate(r):
    if 'stairs' in g(*q):eye[j,2]-=.24
   eye=gaussian_filter1d(eye,.47,axis=0,mode='nearest')
   dist=np.r_[np.zeros(20),np.linspace(0,len(r)-1,round((len(r)-1)*24/4.05)),np.full(22,len(r)-1)]
   ret=np.stack([np.interp(dist,np.arange(len(r)),eye[:,i]) for i in range(3)],axis=1)
   ref=np.array([(0,110.5,8.3,10.5),(.98,110.5,8.0,10.7),(3.2,110.5,9,14.7),(7.7,110.5,9,15.8),(10.4,110.5,9,15.8),(13,103,14,11),(15,100,20,9.8),(19,96,20,9.2),(23,99,13,10),(28,99,10,9.3),(31,98,9,9),(34,93,12,9),(37,92,12.8,8.4),(39,92,13.35,8.1)])
   look=np.stack([np.interp(dist,ref[:,0],ref[:,i]) for i in (1,2,3)],axis=1)
   pos=np.vstack((pos,ret));focus=np.vstack((focus,gaussian_filter1d(look,4,axis=0,mode='nearest')))
  for j,(eye,aim) in enumerate(zip(pos,focus)):
   x,z,y=eye
   assert air[int(x),int(z),int(y)],(label,j,eye,g(int(x),int(z),int(y)))
   assert np.linalg.norm(eye-aim)>1,(label,j,eye,aim)
   line=' '.join(f'{val:.4f}' for val in [*eye,*aim,91,dusk])
   row=f'motion/f{idx:04d} '+line; print(row);rows.append(row);labels.append(label)
   idx+=1
  print(label,n,len(pos),idx,file=sys.stderr)
 hits=frames_for(rows,labels,zones)
 hits['cache']=cache_frame
 Path('timeline.json').write_text(json.dumps(dict(hits=hits,labels=labels)))
 names=[r.split()[0] for r in rows]
 Path('motion.changes').write_text('\n'.join(save_edits(hits,names,pal))+'\n')
 print(hits,file=sys.stderr)
if __name__=='__main__':cameras()
