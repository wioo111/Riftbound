"""Actual authored model/animation geometry and conservative sphere bounds, no native render claim."""
from pathlib import Path
import itertools,json,math,sys
root=Path(sys.argv[1]);G=root/'src/main/resources/assets/riftstrata'
model=json.loads((G/'geo/king_slime.geo.json').read_text())['minecraft:geometry'][0]
clip=json.loads((G/'animations/king_slime.animation.json').read_text())['animations']
def rotate(p,v):
 x,y,z=p
 for i,deg in enumerate(v):
  t=math.radians(deg);c,s=math.cos(t),math.sin(t)
  if i==0:y,z=y*c-z*s,y*s+z*c
  elif i==1:x,z=x*c+z*s,-x*s+z*c
  else:x,y=x*c-y*s,x*s+y*c
 return x,y,z
pts={}
for b in model['bones']:
 assert not b.get('rotation') and b['name'] in ('root','body','inside','face','royal','gel_shell')
 p=[]
 for c in b.get('cubes',[]):
  assert not c.get('inflate')
  for picks in itertools.product((0,1),repeat=3):
   q=[c['origin'][i]+c['size'][i]*picks[i] for i in range(3)]
   if 'rotation' in c:
    piv=c['pivot'];d=rotate([q[i]-piv[i] for i in range(3)],c['rotation']);q=[d[i]+piv[i] for i in range(3)]
   p.append(q)
 pts[b['name']]=p
hier={b['name']:b.get('parent') for b in model['bones']}
assert hier=={'root':None,'body':'root','inside':'body','face':'body','royal':'root','gel_shell':'body'}
assert all(set(a['bones'])=={'body','royal','inside'} for a in clip.values())
def get(v,t,default):
 if not v:return default
 kv=sorted((float(k),x) for k,x in v.items());assert all(isinstance(x,list) and len(x)==3 for _,x in kv)
 if t<=kv[0][0]:return kv[0][1]
 for (s,x),(e,y) in zip(kv,kv[1:]):
  if t<=e:return [a+(b-a)*(t-s)/(e-s) for a,b in zip(x,y)]
 return kv[-1][1]
bodyS=[a['bones']['body']['scale'] for a in clip.values()]
assert all(set(a['bones']['body'])=={'scale'} and set(a['bones']['inside'])=={'rotation'} for a in clip.values())
maxH=max(max(v[0],v[2]) for s in bodyS for v in s.values())
maxY=max(v[1] for s in bodyS for v in s.values())
gel=max(math.hypot(q[0],q[2])/16 for n in ('gel_shell','body','face') for q in pts[n])
inner=max(math.dist(q,[0,15,0])/16 for q in pts['inside'])
radius=max(gel,inner)*maxH
upper_body=max(max(q[1]/16 for n in ('gel_shell','body','face') for q in pts[n]),15/16+inner)*maxY
lower_body=min(min(q[1]/16 for n in ('gel_shell','body','face') for q in pts[n]),15/16-inner)*maxY
royal=max(math.dist(q,[0,38,0])/16 for q in pts['royal'])
upper,lower=upper_body,lower_body
for name,v in clip.items():
 b=v['bones']['royal'];times=sorted({float(k) for channel in b.values() for k in channel});bounds=[]
 for t in times:
  p=get(b.get('position'),t,[0,0,0]);s=get(b.get('scale'),t,[1,1,1])
  assert p[0]==p[2]==0 and s[0]==s[1]==s[2]
  bounds.append((38/16+p[1]/16-royal*s[0],38/16+p[1]/16+royal*s[0]))
 lower=min(lower,min(x[0] for x in bounds));upper=max(upper,max(x[1] for x in bounds))
 print(name,'royal conservative y',min(x[0] for x in bounds),max(x[1] for x in bounds))
radius=max(radius,royal)
# Spherical corner bound is rotation independent. For linearly interpolated
# position and scale, endpoint extremes bound each interval; crossfades in
# same channels also preserve these convex bounds.
assert radius<3.75 and lower>-1 and upper<5
print('conservative model unscaled bounds',radius,lower,upper,'margin',3.75-radius,lower+1,5-upper)
old=4.2*.64+.5;top=max(p[1] for p in pts['royal'])/16
assert old==3.188 and top==3.65625 and old<3.37<top
# camera eye relative to entity root (0,3.37,-3) pitch -35 and vertical FOV70:
# old inflated AABB entirely below lower plane y=3.37; a real front crown vertex at
# z=-13/16, y=58.5/16 lies inside vertical frustum. A real corner x=3/16 is horizontally in frame.
point=(3/16,top,-13/16);angle=math.degrees(math.atan2(point[1]-3.37,point[2]+3))
assert 0<angle<70
print('actual crown vertex frustum angle',angle,'old box top',old,'eye',3.37,'crown top',top)
for width in (4.2,3,1.8):
 scale=width/4.2;print('dynamic width',width,'new envelope',3.75*scale,-scale,5*scale,'physical untouched',width,width*.64)
