"""Offline actual geometry, UV, keyframe and natural template invariants (#327)."""
import gzip,hashlib,json,math,subprocess,argparse,re
from pathlib import Path
from PIL import Image,ImageDraw
import numpy as np
R=Path('src/main/resources');A=R/'assets/riftstrata'
parser=argparse.ArgumentParser()
parser.add_argument('--output',type=Path,default=Path('docs/world/evidence/immersion-327'))
E=parser.parse_args().output
E.mkdir(parents=True,exist_ok=True)
BASE='d233f77553bdba5735ea1878f0999c1277f35701d88d825c035d281423f95732'
anim=json.loads((A/'animations/wreck_hermit.animation.json').read_text())['animations']
assert set(anim)=={'idle','shell','peek','withdraw','emerge','tell','snap','hurt','death','scuttle','dash'}
def interp(d,t):
 f=sorted((float(k),np.array(v,float))for k,v in d.items())
 if t<=f[0][0]:return f[0][1]
 for (a,v),(b,w) in zip(f,f[1:]):
  if t<=b:return v+(w-v)*(t-a)/(b-a)
 return f[-1][1]
def xform(bones,clip,t):
 poses=anim[clip]['bones'] if clip else {}
 def tr(v):
  m=np.eye(4);m[:3,3]=v;return m
 def xf(b):
  p=np.array(b['pivot']);k=poses.get(b['name'],{})
  a=np.deg2rad(interp(k['rotation'],t)) if 'rotation'in k else np.zeros(3)
  x,y,z=a;rx=np.array([[1,0,0],[0,math.cos(x),-math.sin(x)],[0,math.sin(x),math.cos(x)]])
  ry=np.array([[math.cos(y),0,math.sin(y)],[0,1,0],[-math.sin(y),0,math.cos(y)]])
  rz=np.array([[math.cos(z),-math.sin(z),0],[math.sin(z),math.cos(z),0],[0,0,1]])
  sc=interp(k['scale'],t) if 'scale'in k else np.ones(3);m=np.eye(4);m[:3,:3]=rz@ry@rx@np.diag(sc)
  off=interp(k['position'],t) if 'position'in k else np.zeros(3)
  return tr(p+off)@m@tr(-p)
 mats={};result=[]
 for b in bones:
  mats[b['name']]=mats.get(b.get('parent'),np.eye(4))@xf(b)
  for c in b['cubes']:
   points=[]
   for i in range(8):
    points.append((mats[b['name']]@np.array([c['origin'][j]+c['size'][j]*((i>>j)&1)for j in range(3)]+[1]))[:3])
   result.append((b['name'],c,np.array(points)))
 return result
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
manifest=[];canvas=Image.new('RGB',(900,6*145),(24,32,40));d=ImageDraw.Draw(canvas)
stages=[('shell',0),('peek',.15),('peek',.3),('dash',.15),('dash',.45),('snap',0)]
for i in range(6):
 suffix=''if i==0 else '_'+str(i)
 g=A/('geo/wreck_hermit'+suffix+'.geo.json');p=A/('textures/entity/wreck_hermit'+suffix+'.png')
 bones=json.loads(g.read_text())['minecraft:geometry'][0]['bones'];atlas=Image.open(p)
 assert len({b['name']for b in bones})==len(bones)
 uv=set()
 for b in bones:
  for c in b['cubes']:
   x,y=c['uv'];w,h,depth=c['size']
   for u in range(x,x+2*(w+depth)):
    for v in range(y,y+h+depth):
     assert 0<=u<256 and 0<=v<256 and (u,v)not in uv
     uv.add((u,v))
 assert all(set(clip['bones'])<={b['name']for b in bones} for clip in anim.values())
 for name,clip in anim.items():
  for b,tracks in clip['bones'].items():
   for kind,frames in tracks.items():
    assert max(map(float,frames))==clip['animation_length']
    if clip['loop']:assert frames['0.0']==frames[str(clip['animation_length'])]
 for vi,(name,t)in enumerate(stages):
  off=75+vi*150;floor=135+i*145
  if i==0:d.text((off-55,5),name+' '+str(t),fill='white')
  boxes=xform(bones,name,t)
  for bone,c,pts in sorted(boxes,key=lambda q:-q[2][:,2].mean()):
   col=atlas.getpixel((c['uv'][0]+c['size'][2],c['uv'][1]+c['size'][2]))[:3]
   # orthographic front projection of actual transformed 3-D box faces.
   for face in [(0,1,3,2),(4,5,7,6),(0,2,6,4),(1,3,7,5)]:
    d.polygon([(off+pts[k,0]*8,floor-pts[k,1]*8)for k in face],fill=col,outline=(12,18,23))
 boxes=xform(bones,'shell',0);pts=np.concatenate([pts for n,c,pts in boxes if n!='shell'])
 assert np.ptp(pts[:,0])<8
 manifest.append(dict(variant=i,bones=len(bones),cubes=sum(len(b['cubes'])for b in bones),geometry_sha=sha(g),texture_sha=sha(p),uv_rect_pixels=len(uv),tucked_span=round(float(np.ptp(pts[:,0])),3)))
canvas.save(E/'actual-keyframes.png')
assert len({m['geometry_sha']for m in manifest})==6
assets=[]
for f in sorted((A/'sounds/entity').glob('wreck_hermit_*.ogg')):
 v=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-of','json',str(f)]))['streams'][0]
 assert v['codec_name']=='vorbis' and v['channels']==1 and v['sample_rate']=='24000'
 assets.append(dict(name=f.stem,sha=sha(f),duration=v['duration']))
assert len(assets)==7
templates=[]
for f in sorted((R/'data/riftstrata/structures/abyss').glob('*.nbt')):
 if f.name=='trench_living_wreck_pocket.nbt':continue
 exact=subprocess.check_output(['git','show',BASE+':'+str(f)])
 assert exact==f.read_bytes()
 data=gzip.decompress(exact);idcount=data.count(b'riftstrata:wreck_hermit')
 templates.append(dict(name=f.name,sha=sha(f),authored_hermit_entities=idcount))
assert len(templates)==4 and sum(x['authored_hermit_entities']for x in templates)==2
# Optional pocket is a replacement of one living layout, never an extra structure or resident.
pocket=R/'data/riftstrata/structures/abyss/trench_living_wreck_pocket.nbt'
assert gzip.decompress(pocket.read_bytes()).count(b'riftstrata:wreck_hermit')==1
f=R/'data/riftstrata/loot_tables/entities/wreck_hermit.json'
assert f.read_bytes()==subprocess.check_output(['git','show',BASE+':'+str(f)])
f=Path('src/main/java/dev/riftstrata/world/abyss/AbyssEcology.java')
baseline=subprocess.check_output(['git','show',BASE+':'+str(f)]).decode()
current=f.read_text()
pattern=r'public static final RegistryObject<EntityType<WreckHermit>> WRECK_HERMIT =.*?;'
assert re.search(pattern,baseline,re.S)[0]==re.search(pattern,current,re.S)[0]
assert current.count('WreckHermitSounds.register(bus);')==1
(E/'static-contract.json').write_text(json.dumps(dict(geometry=manifest,animations=list(anim),sounds=assets,unchanged_templates=templates,status='offline asset checks only; natural AI/render/save/reload require Forge'),indent=2))
print('PASS',len(manifest),'variants',len(anim),'clips',len(assets),'sounds',templates)
