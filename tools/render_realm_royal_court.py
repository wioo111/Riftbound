#!/usr/bin/env python3
"""Actual native source NBT geometry only: representative weighted member plan."""
from pathlib import Path
import argparse,json
from PIL import Image,ImageDraw
from rework_dungeon_spaces import decoded
from render_realm_mining_network import rgb as mine_rgb,shade,font
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata/structures';C=json.loads((R/'docs/world/reshape/royal-court-contract.json').read_text())
BG=(20,23,34);WHITE=(236,240,245);MUTED=(174,187,206);GOLD=(255,210,133)
MATS={'stone_bricks':(129,128,127),'mossy_stone_bricks':(113,125,103),'cracked_stone_bricks':(111,109,107),
 'chiseled_stone_bricks':(153,150,144),'smooth_sandstone':(184,169,133),'cut_sandstone':(162,144,108),'calcite':(218,221,215),'quartz_pillar':(221,218,213),
 'polished_andesite':(126,129,135),'chiseled_polished_blackstone':(80,72,85),'bookshelf':(128,88,61),'lectern':(165,117,67),'water':(66,113,160),'jigsaw':(139,113,170)}
def rgb(n):return MATS.get(n,mine_rgb(n))
def raw(a):return decoded((D/(a+'.nbt')).read_bytes())[2]
def source():
 rows=raw('ancient/waystation_living_railway');rows={p:('air'if n=='jigsaw'else n)for p,n in rows.items()}
 for name,o in [('living_power',(2,1,-9)),('living_storage',(9,1,-9)),('living_quarters',(16,1,-9)),('rail_station',(-1,10,-11)),('library',(17,10,15)),('mechanical_yard',(6,25,15))]:
  for p,n in raw('ancient/'+name).items():q=tuple(a+b for a,b in zip(p,o));assert q not in rows;rows[q]='air'if n=='jigsaw'else n
 for m in C['modules']:
  o=m['offset']
  for p,n in raw(m['asset'].split(':',1)[1]).items():q=tuple(a+b for a,b in zip(p,o));assert q not in rows;rows[q]=n
 return rows
def render(out):
 rows=source();solid={p:n for p,n in rows.items()if n!='air'};out.mkdir(parents=True,exist_ok=True)
 levels=(-6,0,8,16,24,31);im=Image.new('RGB',(2210,1620),BG);d=ImageDraw.Draw(im)
 d.text((35,15),'ROYAL PRECINCT / SIX ACTUAL SOURCE LEVELS',font=font(34),fill=WHITE);d.text((35,62),'165 × 150 footprint • representative original railway + library combination • every original weighted member preserved',font=font(21),fill=MUTED)
 for i,y in enumerate(levels):
  x0=30+(i%3)*730;z0=125+(i//3)*745;s=4
  d.text((x0,z0-32),f'Level {y:+d} / actual block separation & traversable floors',font=font(21),fill=WHITE)
  for (x,h,z),n in solid.items():
   if h not in (y,y+1):continue
   xx,zz=x0+(x+72)*s,z0+(z+58)*s
   color=rgb(n)if h==y and rows.get((x,y+1,z))=='air'else shade(rgb(n),.55)
   d.rectangle((xx,zz,xx+s-1,zz+s-1),fill=color)
  for m in C['modules']:
   for p in m['caches'].values():
    x,h,z=p
    if h==y+1:d.ellipse((x0+(x+72)*s-3,z0+(z+58)*s-3,x0+(x+72)*s+6,z0+(z+58)*s+6),fill=GOLD)
   for e in m['actors']:
    x,h,z=e['feet']
    if h==y+1:d.rectangle((x0+(x+72)*s-3,z0+(z+58)*s-3,x0+(x+72)*s+6,z0+(z+58)*s+6),fill=(192,77,78))
  if y==31:
   for label,x,z in [('Rotunda',0,-50),('Barracks',-70,-55),('Archive',54,-55)]:d.text((x0+(x+72)*s,z0+(z+58)*s),label,font=font(17),fill=WHITE,stroke_width=2,stroke_fill=BG)
  if y==16:
   for label,x,z in [('Foundry',-68,6),('Tribunal',55,7),('Sanctum',-13,47),('Memorial',-69,53),('Crypt',46,57)]:d.text((x0+(x+72)*s,z0+(z+58)*s),label,font=font(17),fill=WHITE,stroke_width=2,stroke_fill=BG)
 d.text((35,1585),'Gold: actual formal loot. Red: actual authored resident. Native rendering, AI and survival time pending.',font=font(20),fill=MUTED);im.save(out/'court-plans.png')
 sec=Image.new('RGB',(1900,1500),BG);d=ImageDraw.Draw(sec);d.text((30,20),'ROYAL PRECINCT / TRUE SOURCE SECTIONS',font=font(30),fill=WHITE)
 for i,(axis,v,label) in enumerate([('x',12,'X=12 — processional hall, old core, crown sanctum'),('x',-50,'X=−50 — military, foundry, multilevel memorial'),('z',70,'Z=70 — memorial, throne court, royal crypt')]):
  ox=35;oy=115+i*460;s=7;d.text((ox,oy-36),label,font=font(20),fill=WHITE)
  for (x,y,z),n in solid.items():
   if (x if axis=='x'else z)!=v:continue
   u=z if axis=='x'else x;lo=-58 if axis=='x'else -72
   d.rectangle((ox+(u-lo)*s,oy+(44-y)*s,ox+(u-lo+1)*s-1,oy+(45-y)*s-1),fill=rgb(n))
  for y in levels:d.text((1250,oy+(44-y)*s),str(y),font=font(14),fill=MUTED)
 sec.save(out/'court-sections.png')
 # Exact clipped source only: upper rooms at floor+5, lateral middle
 # rooms at lower floor+5, two burial wings at low gallery+4.
 def limit(x,z):
  if z<0:return 36
  if z<45:return 21 if x<-20 or x>40 else 34
  if x<-25 or x>40:return 5
  return 22
 clipped={p:n for p,n in solid.items()if p[1]<=limit(p[0],p[2])}
 im=Image.new('RGB',(2050,1580),BG);d=ImageDraw.Draw(im)
 def proj(p):
  x,y,z=p;return 1020+(x-z)*5.6,780+(x+z)*2.7-y*8
 faces=[((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.08),((1,0,0),[(1,0,0),(1,0,1),(1,1,1),(1,1,0)],.72),((0,0,1),[(0,0,1),(1,0,1),(1,1,1),(0,1,1)],.53)]
 for (x,y,z),n in sorted(clipped.items(),key=lambda a:a[0][0]+a[0][2]+a[0][1]*.3):
  for (dx,dy,dz),vs,m in faces:
   if (x+dx,y+dy,z+dz)not in clipped:d.polygon([proj((x+a,y+b,z+c))for a,b,c in vs],fill=shade(rgb(n),m))
 d.text((32,22),'ROYAL PRECINCT / ACTUAL CLIPPED SOURCE AXONOMETRIC',font=font(33),fill=WHITE)
 d.text((32,68),'Court sequence, radial aisle, archive balcony, ceremonial benches, low burial chambers and loop routes',font=font(21),fill=MUTED)
 d.text((32,1530),'Actual authored voxels with explicit sectional clipping. No human gameplay or native-lighting claim.',font=font(20),fill=MUTED)
 im.save(out/'court-axonometric.png')
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);a=p.parse_args();render(a.output)
