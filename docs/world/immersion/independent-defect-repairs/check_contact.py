import itertools,math,json
from pathlib import Path
import numpy as np
ROOT=Path(__file__).resolve().parent
base='src/main/resources/assets/riftstrata'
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
def verts(g,clip,t):
 mats={};out={}
 for bone in g['bones']:
  name=bone['name'];pivot=np.array(bone['pivot'],float)*[-1,1,1]
  ch=clip.get('bones',{}).get(name,{})
  rotation=(sample(ch.get('rotation'),t,[0,0,0])+np.array(bone.get('rotation',[0,0,0]),float))*[-1,-1,1]
  position=sample(ch.get('position'),t,[0,0,0])*[-1,1,1]
  scale=sample(ch.get('scale'),t,[1,1,1])
  m=mats.get(bone.get('parent'),np.eye(4))@T(position)@T(pivot)@R(rotation)@np.diag([*scale,1])@T(-pivot)
  mats[name]=m; out[name]=[]
  for cube in bone.get('cubes',[]):
   origin=np.array(cube['origin'],float); size=np.array(cube['size'],float)
   cp=np.array(cube.get('pivot',bone['pivot']),float)*[-1,1,1]
   local=T(cp)@R(np.array(cube.get('rotation',[0,0,0]),float)*[-1,-1,1])@T(-cp)
   out[name].append(np.array([(m@local@np.array([*((origin+size*a)*[-1,1,1]),1]))[:3] for a in itertools.product([0,1],repeat=3)]))
 return out
def pts(v):return np.concatenate([c for bone in v.values() for c in bone])
def bounds(v):return [np.min(v,axis=0),np.max(v,axis=0)]
def box_gap(a,b):
 # OBB SAT signed separating distance, <=0 intersects/touches.
 ea=[a[ix]-a[0] for ix in (1,2,4)];eb=[b[ix]-b[0] for ix in (1,2,4)]
 axes=ea+eb+[np.cross(x,y) for x in ea for y in eb]
 mx=-math.inf
 for axis in axes:
  norm=np.linalg.norm(axis)
  if norm<1e-8:continue
  x=a@(axis/norm); y=b@(axis/norm)
  mx=max(mx,float(x.min()-y.max()),float(y.min()-x.max()))
 return mx

def read(arm,n,ext):
 return json.loads((ROOT/arm/base/('geo' if ext=='geo' else 'animations')/(n+('.geo.json' if ext=='geo' else '.animation.json'))).read_text())
res={}
for n in ('drowner','abyss_stalker'):
 g=read('before',n,'geo')['minecraft:geometry'][0];h=read('after',n,'geo')['minecraft:geometry'][0];cl=read('before',n,'anim');assert cl==read('after',n,'anim')
 def test(v):
  if n=='drowner':return max(min(box_gap(a,b) for a in v['hand_'+s] for b in v['arm_'+s]) for s in ('l','r'))
  return min(box_gap(v['dorsal'][2],b) for b in v['dorsal'][:2]+v['trunk'])
 rows={}
 for k,c in cl['animations'].items():
  before=[];after=[];oldfloor=[];newfloor=[];feet=[]
  for t in range(round(c['animation_length']*40)+1):
   vo=verts(g,c,t/40);vn=verts(h,c,t/40);before.append(test(vo));after.append(test(vn))
   oldfloor.append(float(pts(vo)[:,1].min()));newfloor.append(float(pts(vn)[:,1].min()))
   unchanged=[b for b in vo if not (b.startswith('hand_') if n=='drowner' else b=='dorsal')]
   assert all(np.array_equal(a,b) for key in unchanged for a,b in zip(vo[key],vn[key]))
   if n=='drowner':
    feet.append(max(float(abs(a-b).max()) for key in vo if key.startswith('leg_') for a,b in zip(vo[key],vn[key])))
  rows[k]={'worst_old_gap':max(before),'worst_new_gap':max(after),'old_floor':min(oldfloor),'new_floor':min(newfloor),'foot_vertex_delta':max(feet) if feet else None}
  assert max(after)<-.1,rows[k]
 res[n]=rows
print(json.dumps(res,indent=2))
