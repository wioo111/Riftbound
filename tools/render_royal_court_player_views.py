#!/usr/bin/env python3
"""Perspective ray casts through exact authored source voxel occupancy.
No native lighting/texture renderer, no hallucinated gameplay screenshot.
"""
from pathlib import Path
from math import floor,sqrt,tan,pi
import argparse
from PIL import Image,ImageDraw
from render_realm_royal_court import source,rgb,shade,font,BG,WHITE,MUTED
R=Path(__file__).resolve().parents[1]
def unit(v):
 n=sqrt(sum(x*x for x in v));return tuple(x/n for x in v)
def cross(a,b):return(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def sample(rows,eye,d):
 p=[floor(x)for x in eye];steps=[1 if x>=0 else -1 for x in d]
 dt=[abs(1/x)if abs(x)>1e-9 else float('inf')for x in d]
 tm=[((p[i]+1-eye[i])/d[i]if d[i]>0 else (p[i]-eye[i])/d[i])if abs(d[i])>1e-9 else float('inf')for i in range(3)]
 for _ in range(112):
  a=min(range(3),key=lambda i:tm[i]);t=tm[a];p[a]+=steps[a];tm[a]+=dt[a]
  if t>58:return BG
  n=rows.get(tuple(p))
  if n is None:return (28,31,37)
  if n in ('air','jigsaw'):continue
  face=(.72,1.05 if steps[a]<0 else .58,.85)[a]
  # Only perspective and source face shading, no fabricated lights.
  f=face*(.92/(1+t*.026)+.14)
  c=shade(rgb(n),f)
  # Thin 1-block voxel boundary marks help read depth without pretending
  # to use Minecraft textures.
  at=[eye[i]+d[i]*t for i in range(3)]
  if any((at[i]-floor(at[i])<.018 or at[i]-floor(at[i])>.982) for i in range(3)if i!=a):c=shade(c,.72)
  return c
 return BG
def view(rows,eye,target,w=480,h=300):
 foot=(floor(eye[0]),floor(eye[1]-1.62+.001),floor(eye[2]));head=(foot[0],foot[1]+1,foot[2]);bearing=(foot[0],foot[1]-1,foot[2])
 assert rows.get(foot)=='air' and rows.get(head)=='air' and rows.get(bearing)not in (None,'air','jigsaw'),('actual stance blocked',eye,foot,rows.get(foot),rows.get(head),rows.get(bearing))
 f=unit(tuple(b-a for a,b in zip(eye,target)));r=unit(cross(f,(0.,1.,0.)));u=unit(cross(r,f))
 # 85-degree horizontal view equals an actual source perspective camera,
 # not an image-generation guess.
 sx=tan(85*pi/360);sy=sx*h/w;im=Image.new('RGB',(w,h));data=[]
 for j in range(h):
  v=(1-2*(j+.5)/h)*sy
  for i in range(w):
   q=(2*(i+.5)/w-1)*sx;d=unit(tuple(f[k]+r[k]*q+u[k]*v for k in range(3)))
   data.append(sample(rows,eye,d))
 im.putdata(data);return im
def main(out):
 rows=source();out.mkdir(parents=True,exist_ok=True)
 cameras=[
  ('01 Narrow processional vestibule',(12.5,33.62,-51.5),(12.5,34.1,-40.0)),
  ('02 High ceremonial vault and suspended lamp',(12.5,33.62,-46.5),(12.5,37.0,-35.5)),
  ('03 Military inspection and separate quarters',(-50.5,33.62,-54.5),(-50.5,33.62,-36.5)),
  ('04 Actual enclosed soldier chamber',(-59.5,33.62,-44.5),(-65.5,33.62,-44.5)),
  ('05 Royal lower sarcophagus',(64.5,-3.38,78.5),(71.5,-4.0,80.5)),
  ('06 Royal side chapel and return',(73.5,-3.38,82.5),(76.5,-4.0,84.5))]
 sheet=Image.new('RGB',(1350,1480),BG);d=ImageDraw.Draw(sheet)
 d.text((25,15),'ROYAL COURT / SIX TRUE SOURCE PERSPECTIVES',font=font(30),fill=WHITE)
 d.text((25,58),'Eye-height source blocks; partial-block silhouettes approximate; no native textures/lighting',font=font(19),fill=MUTED)
 for idx,(label,eye,target)in enumerate(cameras):
  im=view(rows,eye,target).resize((640,400),Image.Resampling.NEAREST);x=25+(idx%2)*665;y=105+(idx//2)*440;sheet.paste(im,(x,y))
  d.text((x,y+405),label,font=font(18),fill=WHITE)
  print(label,eye,flush=True)
 sheet.save(out/'court-source-player-views.png')
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args();main(a.output)
