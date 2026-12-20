"""Software projections of original Eidolon cuboids; not in-game screenshots."""
import argparse
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw
from PIL import ImageFont

ROOT=Path(__file__).resolve().parents[3]
MODEL=ROOT/'src/main/resources/assets/riftstrata/geo/eidolon_wyrm.geo.json'
SKIN=ROOT/'src/main/resources/assets/riftstrata/textures/entity/eidolon_wyrm.png'

def rot(p,deg):
    x,y,z=p
    a,b,c=map(math.radians,deg)
    y,z=y*math.cos(a)-z*math.sin(a),y*math.sin(a)+z*math.cos(a)
    x,z=x*math.cos(b)+z*math.sin(b),-x*math.sin(b)+z*math.cos(b)
    x,y=x*math.cos(c)-y*math.sin(c),x*math.sin(c)+y*math.cos(c)
    return x,y,z

def sample(sections):
    geom=json.loads(MODEL.read_text(encoding='utf8'))['minecraft:geometry'][0]['bones']
    data={}
    points=[]
    with Image.open(SKIN) as skin:
        for b in geom:
            off,ry=(0,0,0),0
            parent=b.get('parent')
            if parent is not None:
                if parent not in data:continue
                off,ry=data[parent]
            if b['name'].startswith('section_'):
                n=int(b['name'].split('_')[1])+1
                if n>sections:continue
                ang=-n*.075
                off=(110*(1-math.cos(ang)),-1.65*n,310*math.sin(ang))
                ry=math.degrees(-ang)/2.7
            if parent is not None and parent not in data:continue
            data[b['name']]=off,ry
            for c in b['cubes']:
                at=c['origin'];scale=c['size'];u,v=c['uv']
                color=skin.getpixel((u+scale[2]+scale[0]//2,v+scale[2]+scale[1]//2))
                cube=[]
                for k in range(8):
                    point=tuple(a+sz*(1 if k & (1<<j) else 0) for j,(a,sz) in enumerate(zip(at,scale)))
                    if c.get('rotation'):
                        pivot=c['pivot']
                        local=tuple(a-b for a,b in zip(point,pivot))
                        point=tuple(a+b for a,b in zip(rot(local,c['rotation']),pivot))
                    cube.append(tuple(a+b for a,b in zip(rot(point,(0,ry,0)),off)))
                points.append((cube,color))
    return points

def panel(boxes,angles,magnify,coord,scale):
    im=Image.new('RGB',(630,335),'#142531')
    d=ImageDraw.Draw(im)
    if coord is None:
        points=[rot(p,angles) for cube,_ in boxes for p in cube]
        low_x=min(p[0] for p in points);high_x=max(p[0] for p in points)
        low_y=min(p[1] for p in points);high_y=max(p[1] for p in points)
        scale=min(532/max(1,high_x-low_x),244/max(1,high_y-low_y))
        coord=(315-(high_x+low_x)*scale/2,153+(high_y+low_y)*scale/2)
    faces=[]
    for cube,col in boxes:
        oriented=[rot(p,angles) for p in cube]
        for ni,ids in enumerate(((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3))):
            quad=[oriented[i] for i in ids]
            z=sum(p[2] for p in quad)/4
            coords=[(coord[0]+x*scale,coord[1]-y*scale) for x,y,_ in quad]
            shade=(-22,4,-17,22,-13,-4)[ni]
            faces.append((z,coords,tuple(max(0,min(255,x+shade)) for x in col[:3])))
    for z,ps,fill in sorted(faces,key=lambda f:f[0]):
        d.polygon(ps,fill=fill)
    d.text((12,310),magnify,fill='#d2edf3',font=ImageFont.load_default(size=16))
    return im

def main():
    p=argparse.ArgumentParser()
    p.add_argument('out',type=Path)
    a=p.parse_args()
    src=sample(16)
    panels=[
     panel(src,(6,0,0),'FRONT - forward jaws and gills',(315,157),4.6),
     panel(src,(8,92,0),'SIDE - curved torso and taper',None,0),
     panel(src,(12,180,0),'BACK - tail fan and dorsal plates',(363,167),3.7),
     panel(src,(35,73,11),'OBLIQUE - fins and held turning arc',None,0),
     panel(sample(3),(4,-13,0),'CLOSE - off-center swimmer preview',(395,115),8.8)]
    out=Image.new('RGB',(1260,1005),'#0d1d27')
    for i,im in enumerate(panels):out.paste(im,((i%2)*630,(i//2)*335))
    draw=ImageDraw.Draw(out);draw.text((650,698),'SOFTWARE PROJECTIONS',fill='#d2edf3',font=ImageFont.load_default(size=22))
    draw.text((650,737),'Deterministic authored mesh; no Minecraft rendering.',fill='#b1ccd2',font=ImageFont.load_default(size=16))
    a.out.parent.mkdir(parents=True,exist_ok=True)
    out.save(a.out)
    print(f'PASS {len(panels)} projection angles; {len(src)} cuboids; {a.out}')

if __name__=='__main__':main()
