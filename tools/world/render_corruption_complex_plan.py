#!/usr/bin/env python3
"""Source-derived orthographic section atlas; explicitly not a Forge screenshot."""
from pathlib import Path
import sys,hashlib
R=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(R/'tools'))
from rework_dungeon_spaces import decoded
from PIL import Image,ImageDraw,ImageFont
p=R/'src/main/resources/data/riftstrata/structures/world/corruption/rift_complex_0.nbt'
raw=p.read_bytes();size,states,kinds,be,entities=decoded(raw)
assert size==(121,45,121)
out=R/'docs/world/reshape/corruption-complex-plan.png'
im=Image.new('RGB',(1630,660),'#171923');d=ImageDraw.Draw(im)
title=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',24)
label=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',15)
small=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',13)
d.text((24,19),'CORRUPTION RIFT | AUTHORED SOURCE SECTIONS',fill='#e4dfed',font=title)
d.text((25,54),'121 × 121 cells  ·  three new walking levels + original deep sanctum  ·  source, not game screenshot  ·  '+hashlib.sha256(raw).hexdigest()[:12],fill='#b9b0c9',font=label)
colors={'source':'#343249','air':'#8a7e9a','floor':'#65528b','stone':'#554958','old':'#b88b49','loot':'#e2c46b','mob':'#c6555c'}
def present(q):return kinds.get(q)in ('air','cave_air','ladder')
for i,(y,name)in enumerate([(34,'A | Surface approach'),(26,'B | Mine and archive'),(18,'C | Deep nursery / ring')]):
    ox=28+i*540;oz=106;scale=4
    d.text((ox,83),name+f' | feet Y={y}',fill='#ded8ed',font=label)
    for x in range(121):
        for z in range(121):
            q=(x,y,z);under=kinds.get((x,y-1,z));k=kinds.get(q)
            if k is None and under is None:continue
            if present(q) and under not in (None,'air','cave_air','ladder'):col=colors['floor']
            elif present(q):col=colors['air']
            elif k:col=colors['stone']
            else:col=colors['source']
            d.rectangle((ox+x*scale,oz+z*scale,ox+x*scale+3,oz+z*scale+3),fill=col)
    if i==0:d.rectangle((ox+45*scale,oz+48*scale,ox+75*scale+3,oz+72*scale+3),outline=colors['old'],width=2)
    for q,v in be.items():
        x,by,z=q
        if abs(by-y)<=1:d.ellipse((ox+x*scale-3,oz+z*scale-3,ox+x*scale+6,oz+z*scale+6),fill=colors['loot'])
    for ent in entities[1][1]:
        import struct
        q=tuple(struct.unpack('>i',val)[0] for val in ent[b'blockPos'][1][1]);x,by,z=q
        if abs(by-y)<=2:d.ellipse((ox+x*scale-2,oz+z*scale-2,ox+x*scale+5,oz+z*scale+5),fill=colors['mob'])
    d.rectangle((ox,oz,ox+484,oz+484),outline='#716882')
    d.text((ox,601),'1 square = 1 Minecraft block | north ↑',fill='#b9b0c9',font=small)
for n,(name,col) in enumerate([('walking floor',colors['floor']),('air',colors['air']),('authored solid',colors['stone']),('old core border',colors['old']),('cache',colors['loot']),('resident',colors['mob'])]):
    x=25+n*245;d.rectangle((x,632,x+12,644),fill=col);d.text((x+19,630),name,fill='#ccc4d7',font=small)
im.save(out,optimize=True)
print(out)
