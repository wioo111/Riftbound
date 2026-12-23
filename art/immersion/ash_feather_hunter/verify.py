"""Offline orthographic authored cuboid projection, not an in-game renderer."""
import hashlib,json,math
from pathlib import Path
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parent
R=P.parents[2]
A=R/'src/main/resources/assets/riftstrata'
g=json.loads((A/'geo/ash_feather_hunter.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((A/'animations/ash_feather_hunter.animation.json').read_text())['animations']
bones={b['name']:b for b in g['bones']}; texture=Image.open(A/'textures/entity/ash_feather_hunter.png')
assert texture.size==(256,256)
assert {'head','left_feathers','right_feathers','mantle','quiver','bow','arrow','string_upper','string_lower'}<=bones.keys()
assert set(an)=={'idle','walk','retreat','listen','draw_left','draw_right','attack','attack_right','action','hurt','death'}
boxes=[(b,c) for b in bones.values() for c in b['cubes']]
used=set()
for b,c in boxes:
 x,y=c['uv'];w,h,d=c['size']
 assert x+2*(w+d)<=256 and y+h+d<=256
 area={(i,j) for i in range(x,x+2*(w+d)) for j in range(y,y+h+d)}
 assert not (used&area);used|=area
assert max(c['origin'][1]+c['size'][1] for b,c in boxes)<=30
for key in ('draw_left','draw_right'):
 assert an[key]['animation_length']==.6 and an[key]['bones']['arrow']['scale']['0.6']==[1,1,1]
for draw,release in [('draw_left','attack'),('draw_right','attack_right')]:
 for bone,channels in an[draw]['bones'].items():
  for ch,frames in channels.items():
   if (bone,ch)==('arrow','scale'):assert an[release]['bones'][bone][ch]['0.0']==[0,0,0]
   else:assert an[release]['bones'][bone][ch]['0.0']==frames['0.6']
assert an['attack']['animation_length']==.3
assert len({hashlib.sha256((A/'textures/entity'/k).read_bytes()).hexdigest() for k in ('ash_feather_hunter.png','ash_feather_hunter_worn1.png','ash_feather_hunter_worn2.png')})==3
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
   q=[pts[i] for i in ids];polys.append((sum(k[2] for k in q)/4,[(cx+k[0]*6.2,cy-k[1]*6.2) for k in q],color))
 for _,q,col in sorted(polys,key=lambda u:-u[0]):
  d.polygon(q,fill='#141414' if shadow else col,outline=None if shadow else '#514235')
for i,(v,angle) in enumerate([('front',0),('side',90),('back',180),('silhouette',45)]):
 draw(105+210*i,255,angle,'idle',0,i==3);d.text((20+210*i,18),v,fill='black')
for i,(clip,t) in enumerate([('walk',.3),('listen',.35),('draw_left',.25),('draw_right',.6)]):
 draw(105+210*i,560,55,clip,t);d.text((20+210*i,323),f'{clip} {t:.2f}s',fill='black')
for i,(clip,t) in enumerate([('attack',0),('attack',.2),('retreat',.5),('death',.95)]):
 draw(105+210*i,810 if clip=='death' else 860,38,clip,t);d.text((20+210*i,622),f'{clip} {t:.2f}s',fill='black')
java=(R/'src/main/java/dev/riftstrata/world/wildlife/AshFeatherHunter.java').read_text()
assert 'arrow.setBaseDamage(2)' in java and '1.85F,3.5F' in java
assert 'fireAt=now+12' in java and 'reloadUntil=now+42' in java
assert 'target!=committed||!visible(target)' in java and 'path.canReach()' in java
assert 'a.hurtTime>0' in java and 'cue("release"' in java
im.save(P/'authored-views.png')
print('PASS UV boxes',len(boxes),'bones',len(bones),'clips',len(an),'release',.6)
for f in sorted((A/'sounds/wild/ash_feather_hunter').glob('*.ogg')):
 print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
