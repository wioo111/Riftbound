"""Same-eye source voxel view before/after and actual deck sections; explicitly not client images."""
import sys,gzip,subprocess,math
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import abyss_districts as g
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
import numpy as np
from PIL import Image,ImageDraw,ImageFont
OUT=Path(__file__).resolve().parents[2]/'docs/world/sea-city-functional-decks';PRE='2c97cb99d52d1a1d086b406561fcece8f30da587d3b162c7066a69cfdbfa471f'
font=ImageFont.load_default();W=320;H=200

def color(n):
 if n in ('sea_lantern','shroomlight'):return (232,181,100) if n=='shroomlight' else (155,225,210)
 if 'prismarine' in n:return(27,98,92) if 'dark' in n else (72,140,128)
 if 'glass' in n:return(104,157,171)
 if 'bone_block' in n or 'calcite' in n:return(185,175,159)
 if 'basalt' in n or 'blackstone' in n:return(57,51,61)
 if 'copper' in n:return(161,91,58)
 if 'oak' in n or 'barrel' in n or 'bookshelf' in n:return(125,91,55)
 if n in ('cartography_table','crafting_table','smithing_table','stonecutter','loom','fletching_table'):return(157,138,93)
 return(96,105,107)

def read(name,before=False):
 asset=f'src/main/resources/data/riftstrata/structures/abyss/district/body_{name}_full.nbt';raw=subprocess.check_output(['git','show',PRE+':'+asset]) if before else (g.R/'district'/f'body_{name}_full.nbt').read_bytes()
 t=parse_spans(gzip.decompress(raw));p=t['palette'][1];rows={tuple(map(number,e['pos'][1])):p[number(e['state'][1])]['Name'][1].split(':')[-1] for e in t['blocks'][1]};names=['unknown','air','water','bubble_column']+sorted(set(rows.values())-{'unknown','air','water','bubble_column'});ids={n:i for i,n in enumerate(names)};grid=np.zeros((31,27,31),np.uint16)
 for q,n in rows.items():grid[q]=ids[n]
 return grid,names,rows

def render(grid,names,eye,target):
 E=np.array(eye);fw=np.array(target)-E;fw/=np.linalg.norm(fw);rt=np.cross(fw,[0,1,0]);rt/=np.linalg.norm(rt);up=np.cross(rt,fw)
 xx,yy=np.meshgrid(np.linspace(-1,1,W),np.linspace(1,-1,H));r=fw+xx[:,:,None]*rt*.7+yy[:,:,None]*up*.45;r/=np.linalg.norm(r,axis=2)[:,:,None];r=r.reshape(-1,3)
 fog=np.array([35,67,78]);out=np.tile(fog,(W*H,1));alive=np.arange(W*H);colors=np.array([color(n) for n in names]);prev=np.tile(np.floor(E).astype(int),(W*H,1))
 for t in np.arange(.1,50,.15):
  if not len(alive):break
  q=np.floor(E+r[alive]*t).astype(int);inside=np.all((q>=0)&(q<np.array(grid.shape)),axis=1);hit=np.zeros(len(alive),bool);idx=np.flatnonzero(inside)
  if len(idx):
   states=grid[tuple(q[idx].T)];take=states>=4;ix=idx[take];hit[ix]=True;face=q[ix]-prev[alive[ix]];shade=np.where(face[:,1]!=0,1.,np.where(face[:,0]!=0,.75,.88));raw=colors[states[take]].astype(float);f=min(.83,t/30);out[alive[ix]]=raw*shade[:,None]*(1-f)+fog*f
  prev[alive]=q;alive=alive[inside&~hit]
 return Image.fromarray(np.uint8(out.reshape(H,W,3)))

def board():
 b=Image.new('RGB',(3*(W+14)+14,5*(H+32)+38),(16,25,29));d=ImageDraw.Draw(b);d.text((12,8),'SEA CITY | fixed old entry BEFORE / AFTER | actual elevated deck near-eye | source only',font=font,fill='white')
 for i,name in enumerate(g.NAMES):
  old,on,_=read(name,True);new,nn,rows=read(name);eye=(12.5,3.62,2.5);target=(13.5,4.5,17.5)
  y,wing,lo,hi,*_=g.DISTRICT_DECKS[i][2];x,z=g.deck_pos(wing,27,lo);a,c=g.deck_pos(wing,29,hi);near=(x+.5,y+2.62,z+.5);aim=(a+.5,y+1.5,c+.5)
  assert rows[tuple(map(math.floor,near))]=='water';assert rows[tuple(map(math.floor,eye))]=='water'
  for j,img in enumerate((render(old,on,eye,target),render(new,nn,eye,target),render(new,nn,near,aim))):
   ox=12+j*(W+14);oz=32+i*(H+32);b.paste(img,(ox,oz));d.text((ox,oz+H+4),f'{name} '+('old' if j==0 else 'new' if j==1 else f'deck Y{y} {near}'),font=font,fill='white')
 b.save(OUT/'same-eye-source.png')
 # Source actual cross sections through the center of each E and S wing. Show visible elevations not opaque volume.
 S=9;b=Image.new('RGB',(5*(31*S+16)+16,2*(27*S+42)+24),(16,25,29));d=ImageDraw.Draw(b)
 for i,name in enumerate(g.NAMES):
  _,_,rows=read(name)
  for j in range(2):
   ox=12+i*(31*S+16);oz=17+j*(27*S+42)
   for n in range(31):
    for y in range(27):
     p=(28,y,n) if j==0 else (n,y,28);v=rows.get(p)
     if v is None:continue
     c=(36,73,82) if v in ('water','bubble_column') else (208,224,200) if v=='air' else color(v)
     d.rectangle((ox+n*S,oz+(26-y)*S,ox+n*S+S-1,oz+(26-y)*S+S-1),fill=c)
   d.text((ox,oz+27*S+3),name+' '+('E x=28' if j==0 else 'S z=28'),font=font,fill='white')
 b.save(OUT/'functional-sections.png')
if __name__=='__main__':board()
