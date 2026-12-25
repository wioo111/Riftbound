"""Offline actual NBT plans and true vertical section. No game image claim."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from check_crimson_complex import *
from PIL import Image,ImageDraw,ImageFont
OUT=Path(__file__).resolve().parents[2]/'docs/world/crimson-complex-recovery/blueprint.png'
S=4;W=117*S;pad=25;im=Image.new('RGB',(3*(W+pad)+pad,2*(W+60)+pad),(20,15,18));d=ImageDraw.Draw(im);font=ImageFont.load_default()
rows=actual(OLD/'nest_complex_0.nbt');old=original(0)
for j,y in enumerate(reversed(LEVELS)):
 ox=pad+(j%3)*(W+pad);oz=40+(j//3)*(W+60)
 d.text((ox,oz-20),f'Y={y}   source floor / walkable air / solid core',fill='white',font=font)
 for x,z in product(range(117),repeat=2):
  at=rows.get((x,y,z));floor=rows.get((x,y-1,z));c=None
  if at:
   name=at[0].split(':')[1]
   if name=='air':c=(173,111,103) if floor and floor[0]!='minecraft:air' else (82,60,72)
   elif name=='ladder':c=(255,222,133)
   elif name=='chest':c=(255,190,40)
   else:c=(99,32,41) if (x,y,z) not in old else (83,104,115)
  if c:d.rectangle((ox+x*S,oz+z*S,ox+x*S+S-1,oz+z*S+S-1),fill=c)
 for x,z in PORTS:d.rectangle((ox+x*S-4,oz+z*S-4,ox+x*S+7,oz+z*S+7),outline='white')
# Section across both ladder centers, actual local z midpoint and ladder strips.
ox=pad+2*(W+pad);oz=40+(W+60);d.text((ox,oz-20),'VERTICAL SECTION   z=53 (original shaft)',fill='white',font=font)
for x,y in product(range(117),range(113)):
 at=rows.get((x,y,53));
 if at:
  name=at[0].split(':')[1];color=(173,111,103) if name=='air' else (255,222,133) if name=='ladder' else (99,32,41) if (x,y,53) not in old else (83,104,115)
  d.rectangle((ox+x*S,oz+(112-y)*S,ox+x*S+S-1,oz+(112-y)*S+S-1),fill=color)
im.save(OUT)
