"""Offline model-coordinate evaluation. Not a Minecraft renderer or screenshot."""
from pathlib import Path
import json,math,itertools
import numpy as np
ROOT=Path(__file__).resolve().parent

def T(v):
 m=np.eye(4);m[:3,3]=v;return m
def R(v):
 x,y,z=[math.radians(k) for k in v]
 rx=np.array([[1,0,0,0],[0,math.cos(x),-math.sin(x),0],[0,math.sin(x),math.cos(x),0],[0,0,0,1]])
 ry=np.array([[math.cos(y),0,math.sin(y),0],[0,1,0,0],[-math.sin(y),0,math.cos(y),0],[0,0,0,1]])
 rz=np.array([[math.cos(z),-math.sin(z),0,0],[math.sin(z),math.cos(z),0,0],[0,0,1,0],[0,0,0,1]])
 return rz@ry@rx
def sample(frames,t,default):
 if not frames:return np.array(default,float)
 pairs=sorted((float(k),v) for k,v in frames.items())
 if t<=pairs[0][0]:return np.array(pairs[0][1],float)
 if t>=pairs[-1][0]:return np.array(pairs[-1][1],float)
 for (a,x),(b,y) in zip(pairs,pairs[1:]):
  if a<=t<=b:
   f=(t-a)/(b-a);return (1-f)*np.array(x,float)+f*np.array(y,float)
 raise AssertionError(t)
def bounds(g,clip,t):
 mats={};pts=[]
 for bone in g['bones']:
  name=bone['name']; pivot=np.array(bone['pivot'],float)*[-1,1,1];ch=clip.get('bones',{}).get(name,{})
  rotation=(sample(ch.get('rotation'),t,[0,0,0])+np.array(bone.get('rotation',[0,0,0]),float))*[-1,-1,1]
  position=sample(ch.get('position'),t,[0,0,0])*[-1,1,1]
  scale=sample(ch.get('scale'),t,[1,1,1]);S=np.diag([*scale,1])
  m=mats.get(bone.get('parent'),np.eye(4))@T(position)@T(pivot)@R(rotation)@S@T(-pivot)
  mats[name]=m
  for cube in bone.get('cubes',[]):
   origin=np.array(cube['origin'],float); size=np.array(cube['size'],float); cp=np.array(cube.get('pivot',bone['pivot']),float)*[-1,1,1]
   local=T(cp)@R(np.array(cube.get('rotation',[0,0,0]),float)*[-1,-1,1])@T(-cp)
   for a in itertools.product([0,1],repeat=3):pts.append((m@local@np.array([*((origin+size*a)*[-1,1,1]),1]))[:3])
 a=np.array(pts); return a.min(axis=0).tolist(),a.max(axis=0).tolist()
res={}
for folder,ids in [('far-animation-fix',['star_deer','floating_whale','crystal_butterfly','rock_shell','rift_hound','void_eel','lost_sentinel','court_guard']),('long-night-art-fix',['wendigo','wraith','coffin_revenant','werewolf','mimic','night_hag','drowner','shriek_wraith'])]:
 A=ROOT/folder/'src/main/resources/assets/riftstrata'
 for id in ids:
  g=json.loads((A/'geo'/f'{id}.geo.json').read_text())['minecraft:geometry'][0]
  a=json.loads((A/'animations'/f'{id}.animation.json').read_text())['animations']
  b0=bounds(g,{},0);r=[]
  for key in ('hurt','death'):
   c=a[key];bs=[bounds(g,c,i/20) for i in range(round(c['animation_length']*20)+1)]
   r.append({'clip':key,'initialUnanimatedBounds':b0,'endBounds':bs[-1],'lowestY':round(min(p[0][1] for p in bs),2),'maxHorizontalAbs':round(max(max(abs(p[0][0]),abs(p[0][2]),abs(p[1][0]),abs(p[1][2])) for p in bs),2),'visibleBounds':g['description']['visible_bounds_width']})
  res[id]=r
  print(id, 'normalY',round(b0[0][1],2),'deathYmin',r[1]['lowestY'],'deathEndY',round(r[1]['endBounds'][0][1],2),'horizontal',r[1]['maxHorizontalAbs'])
(ROOT/'offline-geckolib-coordinate-bounds.json').write_text(json.dumps(res,indent=2)+'\n')
