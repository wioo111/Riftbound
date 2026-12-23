"""Offline orthographic authored cuboid projection, not an in-game renderer."""
import hashlib,json,math
from pathlib import Path
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parent
R=P.parents[2]
A=R/'src/main/resources/assets/riftstrata'
g=json.loads((A/'geo/copper_sentinel.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((A/'animations/copper_sentinel.animation.json').read_text())['animations']
bones={b['name']:b for b in g['bones']}; texture=Image.open(A/'textures/entity/copper_sentinel.png')
assert texture.size==(128,128)
assert {'barrel','head','left_gear','right_gear','left_forearm','right_forearm'}<=bones.keys()
assert set(an)=={'sentinel.sleep','sentinel.awake','sentinel.scan_left','sentinel.scan_right','sentinel.warning_left','sentinel.warning','sentinel.turn_left','sentinel.turn','sentinel.walk','sentinel.swing','sentinel.hurt','sentinel.death'}
boxes=[(b,c) for b in bones.values() for c in b['cubes']]
used=set()
for b,c in boxes:
 x,y=c['uv'];w,h,d=c['size']
 assert x+2*(w+d)<=128 and y+h+d<=128
 area={(i,j) for i in range(x,x+2*(w+d)) for j in range(y,y+h+d)}
 assert not (used&area);used|=area
assert max(c['origin'][1]+c['size'][1] for b,c in boxes)==23
for suffix,turn in [('left','sentinel.turn_left'),('right','sentinel.turn')]:
 scan=an['sentinel.scan_'+suffix]
 assert set(scan['bones'])=={'head'} and scan['animation_length']==.3
 assert scan['bones']['head']['rotation']['0.3']==an[turn]['bones']['head']['rotation']['0.0']
assert an['sentinel.swing']['animation_length']==1.4
assert an['sentinel.swing']['bones']['right_arm']['rotation']['0.7']==[28,0,0]
assert an['sentinel.walk']['bones']['left_gear']['rotation']['1.2']==[0,0,360]
assert len({hashlib.sha256((A/'textures/entity'/k).read_bytes()).hexdigest() for k in ('copper_sentinel.png','copper_sentinel_worn1.png','copper_sentinel_worn2.png')})==3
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
   q=[pts[i] for i in ids];polys.append((sum(k[2] for k in q)/4,[(cx+k[0]*8,cy-k[1]*8) for k in q],color))
 for _,q,col in sorted(polys,key=lambda u:-u[0]):
  d.polygon(q,fill='#141414' if shadow else col,outline=None if shadow else '#514235')
for i,(v,angle) in enumerate([('front',0),('side',90),('back',180),('silhouette',45)]):
 draw(105+210*i,255,angle,'sentinel.awake',0,i==3);d.text((20+210*i,18),v,fill='black')
for i,(clip,t) in enumerate([('sentinel.scan_left',.3),('sentinel.turn_left',.15),('sentinel.walk',.3),('sentinel.walk',.9)]):
 draw(105+210*i,560,45,clip,t);d.text((20+210*i,323),f'{clip} {t:.2f}s',fill='black')
for i,(clip,t) in enumerate([('sentinel.warning',.3),('sentinel.swing',.65),('sentinel.swing',.7),('sentinel.death',.8)]):
 draw(105+210*i,810 if clip=='sentinel.death' else 860,38,clip,t);d.text((20+210*i,622),f'{clip} {t:.2f}s',fill='black')
java=(R/'src/main/java/dev/riftstrata/world/ancient/CopperSentinel.java').read_text()
assert 'HIT_TICK = 14, SWING_TICKS = 28, REST_TICKS = 70' in java and 'path.canReach()' in java
assert 'mechanicalStep=world.getGameTime()' in java and 'if (++phaseTicks>=6)' in java
assert 'segmentedTurn(phaseTicks,9)' in java and 'phaseTicks==6)cue("lock"' in java
im.save(P/'authored-views.png')
print('PASS UV boxes',len(boxes),'bones',len(bones),'clips',len(an),'strike',.7)
for f in sorted((A/'sounds/entity/copper_sentinel').glob('*.ogg')):
 print(f.name,hashlib.sha256(f.read_bytes()).hexdigest())
