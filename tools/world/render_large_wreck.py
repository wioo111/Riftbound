"""Read exact generated NBT to render a labelled orthographic source blueprint (not a Forge screenshot)."""
from pathlib import Path
import subprocess
from PIL import Image,ImageDraw,ImageFont
import abyss
import large_wreck as wreck
from check_large_wreck import read
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/world/large-wreck-recovery/blueprint.png'
T=6
INK=(225,235,238);MUTE=(151,174,181);BG=(12,27,34)
COLORS={'water':(25,77,103),'bubble_column':(75,188,209),'air':(191,224,229),'dark_oak_planks':(94,53,37),'spruce_planks':(137,92,56),'stripped_spruce_log':(177,137,83),'stripped_dark_oak_log':(115,79,53),'spruce_stairs':(166,111,64),'dark_oak_fence':(114,74,46),'glass':(118,180,192),'sea_lantern':(139,227,227),'shroomlight':(244,171,79),'magma_block':(220,94,54),'soul_sand':(100,70,55),'white_wool':(225,218,188),'light_gray_wool':(150,151,139),'cobbled_deepslate':(60,66,69),'dead_brain_coral_block':(120,116,104),'barrel':(183,129,57),'chest':(215,155,66),'suspicious_sand':(218,195,133),'spruce_sign':(190,151,96),'bookshelf':(151,110,73),'cartography_table':(179,137,66),'lectern':(191,145,76),'oxidized_cut_copper':(79,145,132),'chain':(134,143,145),'polished_deepslate':(90,100,102)}
FONT='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
BOLD='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
def font(size,bold=False):return ImageFont.truetype(BOLD if bold else FONT,size)
def panel(draw,x,y,title,sub):
    draw.text((x,y),title,font=font(16,True),fill=INK);draw.text((x,y+22),sub,font=font(11),fill=MUTE)
    return x,y+43
def tile(draw,origin,u,v,s):
    x,y=origin[0]+u*T,origin[1]+v*T
    draw.rectangle((x,y,x+T-1,y+T-1),fill=COLORS.get(s,(107,113,106)))
def plot(draw,origin,cells,view,index=None):
    if view in ('starboard','port'):
      for x in range(88):
       for y in range(34):
        zs=range(32,-1,-1) if view=='starboard' else range(33)
        if 2<=x<=85 and wreck.keel(x)<=y<=18:
         z=wreck.Z+(1 if view=='starboard' else -1)*wreck.half(x,y);s=cells.get((x,y,z))
        else:s=next((cells[x,y,z] for z in zs if cells.get((x,y,z)) not in (None,'water','bubble_column','air')),None)
        if s:tile(draw,origin,x,33-y,s)
    elif view=='section':
      for x in range(88):
       for y in range(34):
        s=cells.get((x,y,index));
        if s:tile(draw,origin,x,33-y,s)
    elif view=='deck':
      for x in range(88):
       for z in range(33):
        below=cells.get((x,index,z));above=cells.get((x,index+1,z))
        s=above if above not in (None,'water','air','bubble_column') else below if below else above
        if s:tile(draw,origin,x,z,s)
    elif view=='cross':
      for z in range(33):
       for y in range(34):
        s=cells.get((index,y,z));
        if s:tile(draw,origin,z,33-y,s)

def render():
    _,cells,_,_=read(abyss.ROOT/'structures/abyss/large_wreck_hull.nbt')
    im=Image.new('RGB',(1180,970),BG);d=ImageDraw.Draw(im)
    d.text((28,18),'LARGE WRECK / AUTHORED SOURCE BLUEPRINT',font=font(25,True),fill=INK)
    d.text((28,52),'84 × 32 occupied horizon · 33 high · 5 playable levels · source NBT, not native gameplay',font=font(13),fill=MUTE)
    for col,row,title,sub,view,index in [
      (0,0,'STARBOARD ELEVATION','Reef strike amidships, snapped rail and mast','starboard',None),
      (1,0,'PORT ELEVATION','Aft low departure gap; keel and tapered bow','port',None),
      (0,1,'LONGITUDINAL SECTION','z=16 · ballast, bilge, hold, crew, deck and quarterdeck','section',16),
      (1,1,'CARGO DECK PLAN','y=7 · central haul aisle, lower hatches, air refuges','deck',7),
      (0,2,'CREW DECK PLAN','y=12 · broken starboard access, bunks and dry pockets','deck',12),
      (1,2,'CROSS-SECTION AT STRIKE','x=37 · breach and paired circulation passages','cross',37)]:
      ox=28+col*575;oy=90+row*272;origin=panel(d,ox,oy,title,sub);plot(d,origin,cells,view,index)
      if view=='cross':
       xx=origin[0]+33*T+18;d.text((xx,origin[1]+10),'5 levels',font=font(14,True),fill=INK)
       for j,t in enumerate(('Captain cabin','Weather deck','Crew level','Cargo hold','Bilge / keel')):d.text((xx,origin[1]+39+25*j),t,font=font(12),fill=MUTE)
      else:
       for x in (0,20,40,60,80):d.text((origin[0]+x*T,origin[1]+34*T+3),str(x),font=font(9),fill=MUTE)
    x=28;y=934
    for color,label in [('water','Flooded'),('bubble_column','Bubble'),('air','Air refuge'),('dark_oak_planks','Hull'),('stripped_spruce_log','Rib/keel'),('chest','Reward'),('shroomlight','Warm guide')]:
      d.rectangle((x,y,x+14,y+14),fill=COLORS[color]);d.text((x+18,y),label,font=font(11),fill=INK);x+=150
    OUT.parent.mkdir(parents=True,exist_ok=True);im.save(OUT)
def rib_comparison():
    rev='2c97cb99d52d1a1d086b406561fcece8f30da587d3b162c7066a69cfdbfa471f';asset='src/main/resources/data/riftstrata/structures/abyss/large_wreck_hull.nbt'
    _,old,_,_=read(subprocess.check_output(['git','show',rev+':'+asset]));_,new,_,_=read(abyss.ROOT/'structures/abyss/large_wreck_hull.nbt')
    im=Image.new('RGB',(715,530),BG);d=ImageDraw.Draw(im);d.text((15,12),'AUTHORED TIMBER RIBS | ORTHOGONAL SOURCE SECTIONS',font=font(17,True),fill=INK)
    d.text((15,36),'Before (top) / after (bottom) · gold outline = physically attached new source corbel',font=font(11),fill=MUTE)
    for col,x in enumerate((20,38,62)):
      for row,c in enumerate((old,new)):
       origin=(15+col*233,65+row*230);d.text((origin[0],origin[1]-16),f'x={x} '+('before' if row==0 else 'after'),font=font(11),fill=INK);plot(d,origin,c,'cross',x)
       if row:
        for (xx,y,z),state in new.items():
         if xx==x and (xx,y,z) not in old:d.rectangle((origin[0]+z*T,origin[1]+(33-y)*T,origin[0]+z*T+T-1,origin[1]+(33-y)*T+T-1),outline=(250,218,125))
    im.save(OUT.parent/'rib-support.png')
if __name__=='__main__':render();rib_comparison();print(OUT)
