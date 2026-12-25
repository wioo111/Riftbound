#!/usr/bin/env python3
"""Offline source-voxel projection; no claim of native Minecraft rendering."""
from pathlib import Path
from collections import defaultdict
import argparse
from PIL import Image,ImageDraw,ImageFont
from generate_far_rift_village_district import BASE
from rework_dungeon_spaces import decoded
COLORS={'end_stone':(165,164,125),'end_stone_bricks':(174,173,145),'dark_oak_planks':(99,60,37),
'spruce_planks':(148,103,65),'polished_blackstone_bricks':(65,59,73),'deepslate_brick_stairs':(88,88,98),
'stripped_dark_oak_log':(104,73,49),'dark_oak_slab':(99,62,42),'dark_oak_fence':(105,71,50),
'cobblestone':(113,113,110),'cobbled_deepslate':(86,83,91),'cut_copper':(184,101,70),'chain':(75,76,83),
'lantern':(246,188,88),'soul_lantern':(81,194,194),'barrel':(123,82,49),'chiseled_deepslate':(86,80,88),
'anvil':(79,80,85),'grindstone':(132,125,119),'stonecutter':(132,125,119),'crafting_table':(137,96,51),
'cartography_table':(137,96,51),'smooth_basalt':(86,86,98),'basalt':(91,90,101),'blackstone':(61,56,71),'bookshelf':(127,84,49)}
def rgb(n):return COLORS.get(n,(117,118,125))
def shade(c,m):return tuple(min(255,int(v*m))for v in c)
def font(size):
 try:return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',size)
 except OSError:return ImageFont.load_default()
def render(raw,out):
 _,_,k,_,_=decoded(raw);solid={p:n for p,n in k.items()if n!='air'}
 s=14
 def project(p):
  x,y,z=p;return (1050+(x-z)*s,410+(x+z)*s*.47-y*s*.92)
 im=Image.new('RGB',(2100,1500),(22,25,39));d=ImageDraw.Draw(im)
 faces=[((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.08),((1,0,0),[(1,0,0),(1,1,0),(1,1,1),(1,0,1)],.77),((0,0,1),[(0,0,1),(0,1,1),(1,1,1),(1,0,1)],.62)]
 coords=[]
 for (x,y,z),n in sorted(solid.items(),key=lambda a:sum(a[0])):
  for (dx,dy,dz),verts,m in faces:
   if (x+dx,y+dy,z+dz)not in solid:
    pts=[project((x+a,y+b,z+c))for a,b,c in verts];coords.extend(pts);d.polygon(pts,fill=shade(rgb(n),m))
 x0=min(x for x,y in coords);x1=max(x for x,y in coords);y0=min(y for x,y in coords);y1=max(y for x,y in coords)
 im=im.crop((int(x0)-45,int(y0)-110,int(x1)+45,int(y1)+55));d=ImageDraw.Draw(im)
 d.text((26,20),'SUSPENDED VILLAGE / ACTUAL SOURCE VOXELS',font=font(30),fill=(239,240,247))
 d.text((26,58),'Three floating islands | low workshop | old civic deck | higher archive',font=font(19),fill=(179,190,214))
 im.save(out/'district-axonometric.png')
 im=Image.new('RGB',(1120,1220),(22,25,39));d=ImageDraw.Draw(im);columns=defaultdict(list)
 for (x,y,z),n in solid.items():columns[x,z].append((y,n))
 for (x,z),values in columns.items():
  y,n=max(values);d.rectangle((110+x*14,140+z*14,123+x*14,153+z*14),fill=rgb(n))
 d.text((34,20),'ACTUAL SOURCE TOP VIEW / 65 × 65',font=font(30),fill=(239,240,247));d.text((34,64),'No generated terrain or renderer simulated',font=font(18),fill=(179,190,214))
 d.text((110,105),'NORTH APPROACH',font=font(17),fill=(235,208,146))
 for label,(x,z) in [('Workshop', (4,26)),('Original civic district',(24,15)),('Raised archive',(44,22)),('South return approach',(19,64))]:
  d.text((110+x*14,140+z*14),label,font=font(16),fill=(255,240,195),stroke_width=2,stroke_fill=(22,25,39))
 im.save(out/'district-top.png')
if __name__=='__main__':
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path,required=True);a=p.parse_args();a.output.mkdir(parents=True,exist_ok=True)
 render((BASE/'deck_district.nbt').read_bytes(),a.output)
