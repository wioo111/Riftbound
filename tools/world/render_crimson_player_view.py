"""Flat-material first-person source projection from actual NBT. Not Forge graphics/gameplay."""
import sys,math,subprocess,argparse
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from check_crimson_complex import *
import numpy as np
from PIL import Image,ImageDraw,ImageFont
parser=argparse.ArgumentParser();mode=parser.add_mutually_exclusive_group();mode.add_argument('--before',action='store_true');mode.add_argument('--sculpture-before',action='store_true');mode.add_argument('--sculpture-after',action='store_true');args=parser.parse_args()
sculpture=args.sculpture_before or args.sculpture_after
OUT=Path(__file__).resolve().parents[2]/'docs/world/crimson-complex-recovery'/('sculpture-before.png' if args.sculpture_before else 'sculpture-after.png' if args.sculpture_after else 'player-source-before.png' if args.before else 'player-source-views.png')
RGB={'red_terracotta':(114,36,31),'mud_bricks':(101,71,52),'red_sandstone':(173,79,44),'crimson_planks':(116,44,54),'crimson_hyphae':(107,24,45),'red_mushroom_block':(150,31,29),'nether_wart_block':(117,10,28),'mud_bricks':(123,74,57),'shroomlight':(255,164,65),'ladder':(134,99,50),'chest':(164,106,36),'packed_mud':(125,91,63)}
# eye camera centers chosen at actual walkable feet; direction targets also genuine floor/geometry.
VIEWS=((85,(51,56),(43,64),'Upper capillary entry'),(69,(18,87),(25,76),'Basin: tissue island blocks direct sight'),(53,(79,53),(82,43),'Membrane / bend'),(37,(29,76),(35,83),'Divided pocket'),(21,(57,86),(45,72),'Deep heart: valve clusters'))
reference='5ab0972319f78e71a4cefc7cd16fde1f1dc9aa0ed5da933c6ae2b4f4a523e5fd' if args.sculpture_before else '5d4e4ed29e7ca01af0ef1804bf881fe4c52a4100a641f9a549425fae782fcb3c'
rows=actual(subprocess.check_output(['git','show',reference+':src/main/resources/data/riftstrata/structures/world/corruption/nest_complex_0.nbt']) if args.before or args.sculpture_before else OLD/'nest_complex_0.nbt');names=sorted({v[0].split(':')[1] for v in rows.values()});ids={n:i+1 for i,n in enumerate(names)};vox=np.zeros(SIZE,np.uint8)
for p,v in rows.items():vox[p]=ids[v[0].split(':')[1]]
# Native untyped surroundings are dark neutral geology in this diagnostic; only explicit source solids are visible.
colors=np.zeros((len(names)+1,3),float);colors[0]=(60,49,48)
for n,i in ids.items():colors[i]=RGB.get(n,(99,62,70))
solid=np.ones(len(names)+1,bool)
for n in ('air','ladder'):
 if n in ids:solid[ids[n]]=False
lights=np.ones(SIZE,dtype=np.float32)*.075
for (x,y,z),v in rows.items():
 if v[0] not in ('minecraft:shroomlight','minecraft:redstone_torch','minecraft:glowstone'):continue
 bounds=tuple((max(a-13,0),min(a+14,SIZE[i])) for i,a in enumerate((x,y,z)))
 axes=np.ogrid[tuple(slice(lo,hi) for lo,hi in bounds)];dist=sum(abs(a-b) for a,b in zip(axes,(x,y,z)));sl=tuple(slice(lo,hi) for lo,hi in bounds)
 lights[sl]=np.maximum(lights[sl],np.maximum(.075,(14-dist)/14))

def render(y,start,target,pitch=0):
 sx,sz=start;tx,tz=target;eye=np.array([sx+.5,y+1.62,sz+.5]);f=np.array([tx-sx,pitch*math.hypot(tx-sx,tz-sz),tz-sz],float);f/=np.linalg.norm(f);right=np.cross(f,[0,1,0]);right/=np.linalg.norm(right);up=np.cross(right,f);w,h=240,150
 a,b=np.meshgrid(np.linspace(-1,1,w),np.linspace(1,-1,h));tan=math.tan(math.radians(35));dirs=f+right*a[...,None]*tan+up*b[...,None]*tan*h/w;dirs/=np.linalg.norm(dirs,axis=-1,keepdims=True)
 dirs=dirs.reshape(-1,3);unresolved=np.ones(len(dirs),bool);pic=np.zeros((len(dirs),3),np.float32);last=np.broadcast_to(np.floor(eye),(len(dirs),3)).astype(int).copy()
 for dist in np.arange(.07,38,.10):
  idx=np.flatnonzero(unresolved)
  if not len(idx):break
  q=np.floor(eye+dirs[idx]*dist).astype(int);inside=np.all((q>=0)&(q<np.array(SIZE)),axis=1);safe=np.clip(q,0,np.array(SIZE)-1);mat=vox[tuple(safe.T)];hit=~inside|solid[mat]
  if hit.any():
   ix=idx[hit];cells=safe[hit];m=mat[hit];axis=np.argmax(abs(q[hit]-last[ix]),axis=1);shade=np.array([.82,1.,.68])[axis]
   brightness=np.maximum(.14,lights[tuple(cells.T)])*.80+.14
   c=colors[m]*shade[:,None]*brightness[:,None]
   # Neutral distance haze is diagnostic only; no texture or native lighting claim.
   pic[ix]=c*np.exp(-dist*.025)+np.array([8,4,7])*(1-np.exp(-dist*.025));unresolved[ix]=False
  last[idx]=q
 return Image.fromarray(np.uint8(np.clip(pic.reshape(h,w,3),0,255)),'RGB').resize((480,300))

if __name__=='__main__':
 cols=3 if sculpture else 2;panel=Image.new('RGB',(1490 if sculpture else 1000,1090),(19,14,18));d=ImageDraw.Draw(panel);font=ImageFont.load_default();d.text((12,10),'ACTUAL SOURCE VOXELS | fixed 1.62 eye height, 70deg horizontal FOV | NOT FORGE',font=font,fill='white')
 views=[(*v,0) for v in VIEWS] if not sculpture else [(69,p,(18,76),'Basin '+name,-.18) for p,name in zip(((18,87),(20,84),(19,83)),('far','mid','near'))]+[(53,p,(79,43),'Membrane '+name,0) for p,name in zip(((79,53),(79,50),(79,48)),('far','mid','near'))]+[(21,p,(54,77),'Heart '+name,pitch) for p,name,pitch in zip(((57,86),(56,82),(54,80)),('far','mid','near'),(.26,.40,.65))]
 for i,(y,start,target,label,pitch) in enumerate(views):
  assert rows[start[0],y,start[1]][0]=='minecraft:air' and rows[start[0],y+1,start[1]][0]=='minecraft:air'
  assert rows[start[0],y-1,start[1]][0]!='minecraft:air'
  ox=12+i%cols*494;oz=40+i//cols*347;panel.paste(render(y,start,target,pitch),(ox,oz+20));d.text((ox,oz),f'Y{y} {label} | at {start} -> {target}',font=font,fill='white')
 panel.save(OUT)
