"""Offline orthographic authored cuboid projection, not an in-game renderer."""
import hashlib,json,math
from pathlib import Path
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parent
R=P.parents[2]
A=R/'src/main/resources/assets/riftstrata'
g=json.loads((A/'geo/corpse_dog.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((A/'animations/corpse_dog.animation.json').read_text())['animations']
bones={b['name']:b for b in g['bones']}; texture=Image.open(A/'textures/entity/corpse_dog.png')
assert texture.size==(128,128)
assert {'jaw','ear_r','ear_l','left_back','right_back','right_back_shin','neck','torso','tail_tip'}<=bones.keys()
assert set(an)=={'idle','walk','sniff','feed','windup','attack','stagger','listen','action','retreat','hurt','death'}
boxes=[(b,c) for b in bones.values() for c in b['cubes']]
used=set()
for b,c in boxes:
 x,y=c['uv'];w,h,d=c['size']
 assert x+2*(w+d)<=128 and y+h+d<=128
 area={(i,j) for i in range(x,x+2*(w+d)) for j in range(y,y+h+d)}
 assert not (used&area);used|=area
assert max(c['origin'][1]+c['size'][1] for b,c in boxes)<=12
assert an['feed']['animation_length']==.6
for bone,channels in an['windup']['bones'].items():
 for ch,frames in channels.items():assert an['attack']['bones'][bone][ch]['0.0']==frames['0.4']
assert len({hashlib.sha256((A/'textures/entity'/k).read_bytes()).hexdigest() for k in ('corpse_dog.png','corpse_dog_worn1.png','corpse_dog_worn2.png')})==3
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
   q=[pts[i] for i in ids];polys.append((sum(k[2] for k in q)/4,[(cx+k[0]*7,cy-k[1]*7) for k in q],color))
 for _,q,col in sorted(polys,key=lambda u:-u[0]):
  d.polygon(q,fill='#141414' if shadow else col,outline=None if shadow else '#514235')
for i,(v,angle) in enumerate([('front',0),('side',90),('back',180),('silhouette',45)]):
 draw(105+210*i,255,angle,'idle',0,i==3);d.text((20+210*i,18),v,fill='black')
for i,(clip,t) in enumerate([('walk',.3),('walk',.95),('sniff',.6),('feed',.4)]):
 draw(105+210*i,560,55,clip,t);d.text((20+210*i,323),f'{clip} {t:.2f}s',fill='black')
for i,(clip,t) in enumerate([('feed',.6),('windup',.3),('attack',0),('retreat',.4)]):
 draw(105+210*i,860,38,clip,t);d.text((20+210*i,622),f'{clip} {t:.2f}s',fill='black')
java=(R/'src/main/java/dev/riftstrata/world/wildlife/CorpseDog.java').read_text()
assert 'CrimsonHunter.findCarrion' in java and 'if(!hunterClue)' in java
assert 'e.isRecentlyHit()' in java and 'cause instanceof CrimsonHunter)return' in java
assert 'EntityItemPickupEvent' in java and 'stack.shrink(1)' in java and 'new ItemEntity(' not in java
assert 'path.canReach()' in java and 'feeding++==12' in java
im.save(P/'authored-views.png')
print('PASS UV boxes',len(boxes),'bones',len(bones),'clips',len(an),'gnaw',.6)
for f in sorted((A/'sounds/wild/corpse_dog').glob('*.ogg')):
 print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
