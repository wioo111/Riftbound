"""Offline alpha/atlas validation and authored geometry projection. Not Minecraft rendering."""
from pathlib import Path
import json,math,hashlib
from PIL import Image,ImageDraw
P=Path(__file__).resolve().parent;R=P.parents[2];A=R/'src/main/resources/assets/riftstrata'
g=json.loads((A/'geo/lantern_jelly.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((A/'animations/lantern_jelly.animation.json').read_text())['animations']
bones={b['name']:b for b in g['bones']};boxes=[(b,c) for b in bones.values() for c in b['cubes']]
assert {'umbrella_outer','umbrella_inner','core'}<=bones.keys()
assert all('tentacle_'+str(i) in bones and 'filament_'+str(i) in bones for i in range(8))
assert max(c['size'][1] for b,c in boxes if b['name'].startswith('tentacle_'))==10
used=set()
for b,c in boxes:
 x,y=c['uv'];w,h,d=c['size']
 assert x+2*(w+d)<=128 and y+h+d<=128
 area={(i,j) for i in range(x,x+2*(w+d)) for j in range(y,y+h+d)}
 assert not (used&area);used|=area
assert set(an)=={'idle','swim','hurt','death'}
skins={}
for v in range(3):
 levels=[]
 for phase in range(3):
  skin=Image.open(A/f'textures/entity/lantern_jelly_v{v}_p{phase}.png')
  glow=Image.open(A/f'textures/entity/lantern_jelly_v{v}_p{phase}_glowmask.png')
  assert skin.size==glow.size==(128,128);skins[v,phase]=skin
  seen=[]
  for b,c in boxes:
   x,y=c['uv'];w,h,d=c['size'];pix=skin.getpixel((x+d+w//2,y+d+h//2))
   gpix=glow.getpixel((x+d+w//2,y+d+h//2))
   if b['name']=='umbrella_outer':assert pix[3]==94 and gpix[3]==0
   if b['name']=='umbrella_inner':assert pix[3]==70 and gpix[3]==0
   if b['name']=='core':assert pix[3]==244 and gpix[3]>0;seen.append(sum(gpix[:3]))
   if b['name'].startswith('filament_'):assert gpix[3]>0
   if b['name'].startswith('tentacle_'):assert pix[3]==155 and gpix[3]==0
  levels.append(sum(seen))
 assert levels[0]<levels[1]<levels[2]
assert len({hashlib.sha256((A/f'textures/entity/lantern_jelly_v{v}_p1.png').read_bytes()).hexdigest() for v in range(3)})==3
def rotate(v,a):
 x,y,z=v
 for i,t in enumerate(map(math.radians,a)):
  c,s=math.cos(t),math.sin(t)
  if i==0:y,z=y*c-z*s,y*s+z*c
  elif i==1:x,z=x*c+z*s,-x*s+z*c
  else:x,y=x*c-y*s,x*s+y*c
 return x,y,z
def strength(p):
 c=p/10 if p<=10 else (26-p)/16 if p<=26 else 0
 return c*c*(3-2*c)
def pose(pt,b,p,condensed=False):
 if not b:return pt
 bone=bones[b];pv=bone['pivot'];c=.9 if condensed else strength(p);sc=(1,1,1);r=(0,0,0)
 if b=='umbrella_outer':sc=(1-.17*c,1+.22*c,1-.17*c)
 elif b=='umbrella_inner':sc=(1-.12*c,1+.16*c,1-.12*c)
 elif b=='core':sc=(1+.06*c,)*3
 elif b.startswith(('tentacle_','filament_')):
  i=int(b.split('_')[-1]);lag=math.sin((p-i*2.7)*math.pi/20)
  if b.startswith('tentacle_'):sc=(1,.65 if condensed else 1-.12*c,1);r=(math.degrees(.10*lag),0,math.degrees(.085*lag*(1 if i%2==0 else -1)))
  else:sc=(.35,.67 if condensed else 1-.09*c,.35);r=(math.degrees(.075*lag),0,math.degrees(.06*lag))
 v=rotate([(x-y)*q for x,y,q in zip(pt,pv,sc)],r)
 return pose(tuple(x+y for x,y in zip(v,pv)),bone.get('parent'),p,condensed)
im=Image.new('RGBA',(900,650),(13,31,42,255))
def draw(cx,cy,angle,phase,variant=0,scale=11,condensed=False,shadow=False):
 polys=[];c=.9 if condensed else strength(phase);skin=skins[variant,min(2,int(c*3))]
 for b,box in boxes:
  x,y,z=box['origin'];w,h,l=box['size'];u,v=box['uv']
  col=skin.getpixel((u+l+w//2,v+l+h//2))
  pts=[rotate(pose((x+dx,y+dy,z+dz),b['name'],phase,condensed),(0,angle,0)) for dx,dy,dz in ((0,0,0),(w,0,0),(w,h,0),(0,h,0),(0,0,l),(w,0,l),(w,h,l),(0,h,l))]
  for ids in ((0,1,2,3),(4,5,6,7),(0,4,7,3),(1,5,6,2),(2,3,7,6),(0,1,5,4)):
   q=[pts[i] for i in ids];polys.append((sum(k[2] for k in q)/4,[(cx+k[0]*scale,cy-k[1]*scale) for k in q],col))
 for _,q,col in sorted(polys,key=lambda u:-u[0]):
  overlay=Image.new('RGBA',im.size);d=ImageDraw.Draw(overlay)
  d.polygon(q,fill=(4,5,7,255) if shadow else col)
  im.alpha_composite(overlay)
for i,(label,angle,phase) in enumerate([('front/open',0,0),('side/contract',90,10),('back/release',180,20),('silhouette',45,0)]):
 draw(112+225*i,205,angle,phase,shadow=i==3);ImageDraw.Draw(im).text((12+225*i,14),label,fill='white')
for i,(label,phase,condensed) in enumerate([('open',0,False),('peak',10,False),('relaxed',25,False),('shark contraction',12,True)]):
 draw(112+225*i,420,45,phase,i%3,condensed=condensed);ImageDraw.Draw(im).text((12+225*i,233),label,fill='white')
ImageDraw.Draw(im).text((12,450),'Offline 12 authored phases (not a native shoal)',fill='white')
for i in range(12):draw(40+74*i,625-(i%3)*12,45,(i*7)%40,i%3,scale=4)
im.convert('RGB').save(P/'authored-views.png')
java=(R/'src/main/java/dev/riftstrata/world/abyss/LanternJelly.java').read_text()
renderer=(R/'src/main/java/dev/riftstrata/client/LanternJellyRenderer.java').read_text()
assert 'pulseOffset()' in java and 'pulseContraction(partial)' in renderer
assert 'y=phase<10?Math.max(.025,y):Math.min(-.012,y)' in java
assert 'wetBox(world,getBoundingBox().move(v))' in java and 'nearby(world,6,16)' in java
assert 'now-peer.lastPulseSound<20' in java and 'condenseUntil=now+24' in java and 'AbyssStalker.threatNear(this,5)' in java
assert 'RenderType.entityTranslucent(texture)' in renderer and 'setBlock(' not in java
print('PASS',len(boxes),'cubes',len(bones),'bones, 9 actual RGBA/glow pairs, 8+8 strands, monotone phases, shared-physics source, alpha-only no illumination')
