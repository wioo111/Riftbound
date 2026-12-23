"""Offline orthographic authored cuboid projection, not an in-game renderer."""
import hashlib,json,math
from pathlib import Path
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parent
R=P.parents[2]
A=R/'src/main/resources/assets/riftstrata'
g=json.loads((A/'geo/court_guard.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((A/'animations/court_guard.animation.json').read_text())['animations']
bones={b['name']:b for b in g['bones']}; texture=Image.open(A/'textures/entity/court_guard.png')
assert texture.size==(256,256)
assert {'helm','core','left_shoulder','right_shoulder','shield','cape_l','cape_r','left_shin','right_shin'} <= bones.keys()
assert set(an)=={'kneel','rise','sink','idle','march','lift','slam','stagger','hurt','death'}
boxes=[(b,c) for b in bones.values() for c in b['cubes']]
used=set()
for b,c in boxes:
 x,y=c['uv'];w,h,d=c['size']
 assert x+2*(w+d)<=256 and y+h+d<=256
 area={(i,j) for i in range(x,x+2*(w+d)) for j in range(y,y+h+d)}
 assert not (used&area); used|=area
assert max(c['origin'][1]+c['size'][1] for b,c in boxes)==48
for k,v in an['lift']['bones'].items():
 assert v['rotation']['1.1']==an['slam']['bones'][k]['rotation']['0.0']
for k,v in an['kneel']['bones'].items():
 for ch,track in v.items():assert track['0.0']==an['rise']['bones'][k][ch]['0.0']
assert an['rise']['bones']['shield']['position']['2.1']==[0,-3,0]
assert an['rise']['animation_length']==2.4 and an['sink']['animation_length']==1.4
assert an['lift']['animation_length']==1.1 and an['slam']['animation_length']==1.6
assert len({hashlib.sha256((A/'textures/entity'/k).read_bytes()).hexdigest() for k in ('court_guard.png','court_guard_worn1.png','court_guard_worn2.png')})==3
def rot(v,a):
 x,y,z=v
 for i,t in enumerate(map(math.radians,a)):
  c,s=math.cos(t),math.sin(t)
  if i==0:y,z=y*c-z*s,y*s+z*c
  elif i==1:x,z=x*c+z*s,-x*s+z*c
  else:x,y=x*c-y*s,x*s+y*c
 return (x,y,z)
def pose(pt,b,clip,t):
 if not b:return pt
 bone=bones[b];tracks=an.get(clip,{}).get('bones',{}).get(b,{})
 def sample(key,default):
  vals=tracks.get(key,{})
  if not vals:return default
  frames=sorted((float(k),v) for k,v in vals.items())
  for i,(a,v) in enumerate(frames):
   if t<=a:
    if i==0:return v
    lo,v0=frames[i-1];f=(t-lo)/(a-lo);return [u+(vv-u)*f for u,vv in zip(v0,v)]
  return frames[-1][1]
 pivot=bone['pivot'];sc=sample('scale',[1,1,1]);v=rot([(x-y)*q for x,y,q in zip(pt,pivot,sc)],sample('rotation',[0,0,0]))
 pt=tuple(x+y+z for x,y,z in zip(v,pivot,sample('position',[0,0,0])))
 return pose(pt,bone.get('parent'),clip,t)
im=Image.new('RGB',(840,900),'#e9e3da');d=ImageDraw.Draw(im)
def draw(cx,cy,angle,clip,t,shadow=False):
 polys=[]
 for b,c in boxes:
  x,y,z=c['origin'];w,h,l=c['size'];u,v=c['uv']
  color=texture.getpixel((u+l+w//2,v+l+h//2))[:3]
  pts=[rot(pose((x+dx,y+dy,z+dz),b['name'],clip,t),(0,angle,0)) for dx,dy,dz in ((0,0,0),(w,0,0),(w,h,0),(0,h,0),(0,0,l),(w,0,l),(w,h,l),(0,h,l))]
  for ids in ((0,1,2,3),(4,5,6,7),(0,4,7,3),(1,5,6,2),(2,3,7,6),(0,1,5,4)):
   q=[pts[i] for i in ids];polys.append((sum(k[2] for k in q)/4,[(cx+k[0]*4.6,cy-k[1]*4.6) for k in q],color))
 for _,q,col in sorted(polys,key=lambda u:-u[0]):
  d.polygon(q,fill='#141414' if shadow else col,outline=None if shadow else '#514235')
for i,(v,angle) in enumerate([('front',0),('side',90),('back',180),('silhouette',45)]):
 draw(105+210*i,255,angle,'idle',0,i==3);d.text((20+210*i,18),v,fill='black')
for i,(clip,t) in enumerate([('kneel',0),('rise',.6),('rise',1.8),('rise',2.1)]):
 draw(105+210*i,560,55,clip,t);d.text((20+210*i,323),f'{clip} {t:.1f}s',fill='black')
for i,(clip,t) in enumerate([('march',.4),('lift',1.0),('slam',0),('death',.8)]):
 draw(105+210*i,810 if clip=='death' else 860,38,clip,t);d.text((20+210*i,622),f'{clip} {t:.2f}s',fill='black')
java=(R/'src/main/java/dev/riftstrata/world/riftlife/CourtGuard.java').read_text()
assert 'CourtBellResponse.Receiver' in java and 'WINDUP = 22, RECOVERY = 32' in java
assert 'LocalSound.emitKeeperBell' not in java
assert 'elapsed==12' in java and 'elapsed==42' in java
im.save(P/'authored-views.png')
print('PASS UV boxes',len(boxes),'bones',len(bones),'clips',len(an),'strike',1.1)
for f in sorted((A/'sounds/entity/court_guard').glob('*.ogg')):
 print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
