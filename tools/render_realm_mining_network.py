#!/usr/bin/env python3
"""Actual mine NBT plans/sections/cutaway, never a native client screenshot."""
from pathlib import Path
import argparse,json,gzip
from PIL import Image,ImageDraw
from rework_dungeon_spaces import decoded
from render_far_rift_village_district import rgb as fallback_rgb,shade,font
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata/structures'
C=json.loads((R/'docs/world/reshape/mine-network-contract.json').read_text())
BG=(22,25,37);WHITE=(239,241,245);MUTED=(163,179,199);GOLD=(255,209,140)
MATERIALS={'deepslate':(77,81,87),'cobbled_deepslate':(88,92,96),'deepslate_bricks':(105,108,112),'deepslate_tiles':(78,81,89),
 'cracked_deepslate_bricks':(88,84,91),'cracked_deepslate_tiles':(77,76,83),'polished_deepslate':(125,130,133),'chiseled_deepslate':(145,142,149),
 'tuff':(108,113,103),'polished_blackstone_bricks':(55,49,61),'deepslate_iron_ore':(136,101,78),'deepslate_copper_ore':(116,126,96),
 'cut_copper':(166,102,66),'lantern':(211,153,75),'rail':(178,155,115),'barrel':(140,100,64),'blast_furnace':(146,119,96)}
def rgb(n):return MATERIALS.get(n,fallback_rgb(n))
def source(arm):
 _,_,rows,_,_=decoded((D/f'ancient/expansion_mine_{arm}.nbt').read_bytes());rows=dict(rows)
 if arm==0:
  for z in (14,15):
   for y in (1,2):rows[18,y,z]='air' # exact runtime four-cell old side aperture
 for m in C['variants'][str(arm)]['modules']:
  _,_,cells,_,_=decoded((D/(m['asset'].split(':',1)[1]+'.nbt')).read_bytes());o=m['offset']
  for p,n in cells.items():q=tuple(a+b for a,b in zip(p,o));assert q not in rows;rows[q]=n
 return rows
def render(out,arm):
 rows=source(arm);solid={p:n for p,n in rows.items()if n!='air'};out.mkdir(parents=True,exist_ok=True)
 levels=(-24,-12,-8,0,8,16)
 im=Image.new('RGB',(1840,1350),BG);d=ImageDraw.Draw(im)
 d.text((35,15),'UNDERGROUND MINE / EXACT SIX-LEVEL SOURCE PLANS',font=font(32),fill=WHITE)
 d.text((35,62),'129 × 129 authored xz • actual cutaway floors, source caches, actors and gateways • native render pending',font=font(20),fill=MUTED)
 for i,y in enumerate(levels):
  x0=35+(i%3)*600;z0=125+(i//3)*600;s=4
  d.text((x0,z0-33),f'Level {y:+d} / floor & headroom',font=font(22),fill=WHITE)
  for (x,h,z),n in solid.items():
   if h!=y and h!=y+1:continue
   xx,zz=x0+(x+56)*s,z0+(z+56)*s
   if h==y:
    color=rgb(n) if rows.get((x,y+1,z)) in ('air','rail','powered_rail','ladder') else shade(rgb(n),.4)
   else:color=shade(rgb(n),.68)
   d.rectangle((xx,zz,xx+s-1,zz+s-1),fill=color)
  for m in C['variants'][str(arm)]['modules']:
   for label,p in m['caches'].items():
    x,h,z=p
    if h==y+1:d.ellipse((x0+(x+56)*s-3,z0+(z+56)*s-3,x0+(x+56)*s+6,z0+(z+56)*s+6),fill=GOLD)
   for e in m['actors']:
    x,h,z=e['feet']
    if h==y+1:d.rectangle((x0+(x+56)*s-3,z0+(z+56)*s-3,x0+(x+56)*s+5,z0+(z+56)*s+5),fill=(190,79,75))
 d.text((35,1310),'Gold = authored reward; red = authored native resident. Other elevations and stairs remain in sections.',font=font(18),fill=MUTED)
 im.save(out/'mine-plans.png')
 sec=Image.new('RGB',(1800,1200),BG);d=ImageDraw.Draw(sec)
 d.text((32,15),'ACTUAL VOXEL SECTIONS / SHAFTS, HOISTS AND GALLERIES',font=font(30),fill=WHITE)
 for i,(axis,v,label) in enumerate([('x',10,'X=10: original mine / north hoist / deep shaft'),('x',-35,'X=−35: upper sorting / sloped west ore / transfer'),('z',44,'Z=44: deep shaft / ore hall / branching lower tunnel')]):
  x0=45;y0=115+i*360;s=6;d.text((x0,y0-35),label,font=font(20),fill=WHITE)
  for (x,y,z),n in solid.items():
   if (x if axis=='x'else z)!=v:continue
   u=z if axis=='x'else x
   d.rectangle((x0+(u+56)*s,y0+(24-y)*s,x0+(u+57)*s-1,y0+(25-y)*s-1),fill=rgb(n))
  for h in levels:d.text((x0+810,y0+(24-h)*s),f'{h:+d}',font=font(14),fill=MUTED)
 sec.save(out/'mine-sections.png')
 # Explicit clipping: remove upper voxels above each chosen cut level in
 # three spatial slices; this is a source cross-section, not added geometry.
 im=Image.new('RGB',(1900,1360),BG);d=ImageDraw.Draw(im)
 def cut(x,z):return 10 if x<0 and z<0 else 18 if z<0 else 1 if x<0 else -8
 cutsolid={p:n for p,n in solid.items()if p[1]<=cut(p[0],p[2])}
 def project(p):
  x,y,z=p;return 950+(x-z)*5.6,560+(x+z)*2.8-y*8.3
 faces=[((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.08),((1,0,0),[(1,0,0),(1,0,1),(1,1,1),(1,1,0)],.72),((0,0,1),[(0,0,1),(1,0,1),(1,1,1),(0,1,1)],.53)]
 for (x,y,z),n in sorted(cutsolid.items(),key=lambda a:a[0][0]+a[0][2]+a[0][1]*.3):
  for (dx,dy,dz),vs,m in faces:
   if (x+dx,y+dy,z+dz)not in cutsolid:d.polygon([project((x+a,y+b,z+c))for a,b,c in vs],fill=shade(rgb(n),m))
 d.text((35,20),'ACTUAL SOURCE AXONOMETRIC / CLIPPED ROOFS',font=font(30),fill=WHITE)
 d.text((35,64),'Four explicit section planes reveal the upper work halls and lower ore/deep-relic branches.',font=font(19),fill=MUTED)
 d.text((35,1300),'Source only; native lighting, stability, mob AI and full survival acceptance remain pending.',font=font(19),fill=MUTED)
 im.save(out/'mine-axonometric.png')
if __name__=='__main__':
 a=argparse.ArgumentParser(description=__doc__);a.add_argument('--output',type=Path,required=True);a.add_argument('--arm',type=int,choices=(0,1),default=0);n=a.parse_args();render(n.output,n.arm)
