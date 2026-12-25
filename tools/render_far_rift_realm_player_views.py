#!/usr/bin/env python3
"""Exact source perspective for the three revised floating districts.
Missing source cells display as space in this diagnostic only; native terrain,
lighting, partial block silhouette and real GUI are not inferred.
"""
from pathlib import Path
from math import floor,tan,pi
import argparse
from PIL import Image,ImageDraw
from render_far_rift_realm import C,R,D
from rework_dungeon_spaces import decoded
from render_royal_court_player_views import unit,cross
from render_realm_mining_network import rgb as base_rgb,shade,font
BG=(18,19,31);WHITE=(238,240,245);MUTED=(162,177,202)
def rgb(n):return {'dark_oak_planks':(86,59,43),'spruce_planks':(139,101,62),'white_wool':(217,215,201),'cut_copper':(170,102,65),'amethyst_block':(139,98,175),'polished_blackstone_bricks':(57,51,65),'chiseled_deepslate':(116,108,130),'stripped_dark_oak_log':(115,82,56)}.get(n,base_rgb(n))
def source():
 _,_,cells,_,_=decoded((D/'far_rift/sites/village_split/deck_district.nbt').read_bytes());rows=dict(cells)
 for m in C['modules']:
  _,_,cells,_,_=decoded((D/(m['asset'].split(':',1)[1]+'.nbt')).read_bytes());o=m['offset']
  for p,n in cells.items():q=tuple(a+b for a,b in zip(p,o));assert q not in rows;rows[q]=n
 return rows
def sample(rows,eye,d):
 p=[floor(x)for x in eye];steps=[1 if x>=0 else -1 for x in d];dt=[abs(1/x)if abs(x)>1e-9 else float('inf')for x in d]
 tm=[((p[i]+1-eye[i])/d[i]if d[i]>0 else (p[i]-eye[i])/d[i])if abs(d[i])>1e-9 else float('inf')for i in range(3)]
 for _ in range(160):
  a=min(range(3),key=lambda i:tm[i]);t=tm[a];p[a]+=steps[a];tm[a]+=dt[a]
  if t>78:return BG
  n=rows.get(tuple(p))
  if n in (None,'air'):continue
  face=(.76,1.10 if steps[a]<0 else .61,.87)[a];c=shade(rgb(n),face*(.95/(1+t*.015)+.15))
  at=[eye[i]+d[i]*t for i in range(3)]
  if any((at[i]-floor(at[i])<.016 or at[i]-floor(at[i])>.984)for i in range(3)if i!=a):c=shade(c,.74)
  return c
 return BG
def view(rows,eye,target,w=400,h=252):
 foot=(floor(eye[0]),floor(eye[1]-1.62+.001),floor(eye[2]));head=(foot[0],foot[1]+1,foot[2]);below=(foot[0],foot[1]-1,foot[2])
 assert rows.get(foot)=='air'and rows.get(head)=='air'and rows.get(below)not in (None,'air'),('actual stance',eye,foot,rows.get(foot),rows.get(head),rows.get(below))
 f=unit(tuple(b-a for a,b in zip(eye,target)));r=unit(cross(f,(0.,1.,0.)));u=unit(cross(r,f));sx=tan(85*pi/360);sy=sx*h/w
 im=Image.new('RGB',(w,h));data=[]
 for j in range(h):
  v=(1-2*(j+.5)/h)*sy
  for i in range(w):
   q=(2*(i+.5)/w-1)*sx;d=unit(tuple(f[k]+r[k]*q+u[k]*v for k in range(3)));data.append(sample(rows,eye,d))
 im.putdata(data);return im
def main(out):
 rows=source();out.mkdir(parents=True,exist_ok=True)
 cameras=[
  ('Harbor far crossing',(31.5,14.62,-2.5),(31.5,20,-39.5)),
  ('Harbor mid loading approach',(28.5,14.62,-25.5),(33.5,17,-46.5)),
  ('Harbor raised actual hull',(24.5,17.62,-46.5),(35.5,19.5,-47.5)),
  ('Observatory far from harbor',(49.5,14.62,-32.5),(101.5,32,-24.5)),
  ('Observatory gate / tower base',(72.5,19.62,-34.5),(101.5,32,-24.5)),
  ('Actual upper meridian deck',(104.5,31.62,-27.5),(101.5,34,-22.5)),
  ('Watch far on garden bridge',(-34.5,18.62,13.5),(-33.5,27,-37.5)),
  ('Watch mid arrival',(-34.5,18.62,-11.5),(-34.5,29,-28.5)),
  ('Actual covered slit lookout',(-37.5,31.62,-25.5),(-27.5,32,-25.5))]
 sheet=Image.new('RGB',(1870,1350),BG);draw=ImageDraw.Draw(sheet)
 draw.text((25,15),'FAR RIFT / THREE REVISED DISTRICTS AT REAL SOURCE EYE HEIGHT',font=font(30),fill=WHITE)
 draw.text((25,55),'Source voxel geometry only • unauthored cells as void for this view • partial-block silhouettes approximate • native textures/lighting pending',font=font(17),fill=MUTED)
 for idx,(name,eye,target)in enumerate(cameras):
  x=25+(idx%3)*615;y=100+(idx//3)*407
  sheet.paste(view(rows,eye,target).resize((600,378),Image.Resampling.NEAREST),(x,y));draw.text((x,y+380),name,font=font(18),fill=WHITE);print(name,eye,flush=True)
 sheet.save(out/'realm-source-player-views.png')
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args();main(a.output)
