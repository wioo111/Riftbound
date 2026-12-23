"""Verify actual generated assets and sampled articulated poses (offline)."""
import hashlib,itertools,json,math,subprocess
from pathlib import Path
from PIL import Image
import numpy as np
from acid_beetle import model,ASSET
# Coordinate transform and linear interpolation as in lifecycle pose checker.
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
files=[ASSET/'geo/acid_beetle.geo.json',ASSET/'animations/acid_beetle.animation.json',ASSET/'textures/entity/acid_beetle.png',ASSET/'textures/entity/acid_beetle_ochre.png']
h=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
orig={str(f.relative_to(ASSET)):h(f) for f in files};model();assert orig=={str(f.relative_to(ASSET)):h(f) for f in files}
g=json.loads(files[0].read_text())['minecraft:geometry'][0];clips=json.loads(files[1].read_text())['animations']
a,b=map(Image.open,files[2:]);assert a.size==b.size==(128,128) and a.getchannel('A').tobytes()==b.getchannel('A').tobytes() and a.tobytes()!=b.tobytes()
bones={bone['name']:bone for bone in g['bones']}
for bone in bones.values():
 assert bone.get('parent') in bones.keys()|{None}
 for c in bone['cubes']:
  u,v=c['uv'];x,y,z=c['size'];assert min(x,y,z)>0 and u+2*(x+z)<=128 and v+y+z<=128 and a.getpixel((u+z,v+z))[3]>0
def verts(g,clip,t):
 mats={};out={}
 for bone in g['bones']:
  name=bone['name'];pivot=np.array(bone['pivot'],float)*[-1,1,1];ch=clip.get('bones',{}).get(name,{})
  rot=(sample(ch.get('rotation'),t,[0,0,0])+np.array(bone.get('rotation',[0,0,0]),float))*[-1,-1,1]
  pos=sample(ch.get('position'),t,[0,0,0])*[-1,1,1];scale=sample(ch.get('scale'),t,[1,1,1])
  m=mats.get(bone.get('parent'),np.eye(4))@T(pos)@T(pivot)@R(rot)@np.diag([*scale,1])@T(-pivot);mats[name]=m;out[name]=[]
  for c in bone['cubes']:
   o=np.array(c['origin'],float);size=np.array(c['size'],float);cp=np.array(c.get('pivot',bone['pivot']),float)*[-1,1,1]
   local=T(cp)@R(np.array(c.get('rotation',[0,0,0]),float)*[-1,-1,1])@T(-cp)
   out[name].append(np.array([(m@local@np.array([*((o+size*f)*[-1,1,1]),1]))[:3] for f in itertools.product([0,1],repeat=3)]))
 return out
def gap(a,b):
 ea=[a[i]-a[0] for i in (1,2,4)];eb=[b[i]-b[0] for i in (1,2,4)];best=-math.inf
 for axis in ea+eb+[np.cross(x,y) for x in ea for y in eb]:
  n=np.linalg.norm(axis)
  if n<1e-8:continue
  x=a@(axis/n);y=b@(axis/n);best=max(best,float(x.min()-y.max()),float(y.min()-x.max()))
 return best
expect={'idle':48,'walk':20,'hurt':8,'death':19,'attack':20,'listen':13,'action':17};assert set(clips)==set(expect)
rows={}
for k,n in expect.items():
 clip=clips[k];assert clip['animation_length']==n/20 and set(clip['bones'])<=bones.keys()
 samples=[];gaps=[]
 for t in range(n*2+1):
  vs=verts(g,clip,t/40);pts=np.concatenate([c for v in vs.values() for c in v]);lo=pts.min(0);hi=pts.max(0)
  samples.append((lo[1],hi[1],hi[0]-lo[0],hi[2]-lo[2]))
  gaps += [gap(vs[f'lobe_{i}'][0], vs[f'lobe_{i+1}'][0]) for i in range(4)]
 row={'floor_min':min(x[0] for x in samples),'height_max':max(x[1] for x in samples),'width_max':max(x[2] for x in samples),'length_max':max(x[3] for x in samples),'worst_lobe_gap':max(gaps)}
 assert row['floor_min']>=-.05 and row['height_max']<=10.72 and row['width_max']<=15.36 and row['length_max']<=15.36 and row['worst_lobe_gap']<=0,row
 rows[k]=row
walk=clips['walk']['bones']
peaks=[max(walk[f'lobe_{i}']['position'],key=lambda t:walk[f'lobe_{i}']['position'][t][1]) for i in range(5)]
assert len(set(peaks))==5
for k in ('slither','vent'):
 f=ASSET/f'sounds/wild/acid_beetle/{k}.ogg';subprocess.run(['ffmpeg','-nostdin','-v','error','-threads','1','-i',str(f),'-f','null','-'],check=True);orig[str(f.relative_to(ASSET))]=h(f)
print(json.dumps({'hashes':orig,'bones':len(bones),'cuboids':sum(len(x['cubes']) for x in bones.values()),'clips':expect,'walk_lobe_peak_seconds':peaks,'pose_sampling':rows,'variant_alpha_same':True,'audio_decoded':2},indent=2))
