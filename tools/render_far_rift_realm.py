#!/usr/bin/env python3
"""Offline exact realm source voxel diagrams. Native player rendering pending."""
from pathlib import Path
from collections import defaultdict
from PIL import Image,ImageDraw
import argparse,json
from rework_dungeon_spaces import decoded
from render_far_rift_village_district import rgb,shade,font
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata/structures'
C=json.loads((R/'docs/world/reshape/far-rift-realm-contract.json').read_text())
def source():
 _,_,rows,_,_=decoded((D/'far_rift/sites/village_split/deck_district.nbt').read_bytes())
 for m in C['modules']:
  _,_,cells,_,_=decoded((D/(m['asset'].split(':',1)[1]+'.nbt')).read_bytes());o=m['offset']
  for p,n in cells.items():rows[tuple(a+b for a,b in zip(p,o))]=n
 return {p:n for p,n in rows.items()if n!='air'}
def render(out):
 solid=source();out.mkdir(parents=True,exist_ok=True)
 bg=(22,25,39);light=(241,241,247)
 # Top: actual source occupied cells at their highest authored solid.
 top=Image.new('RGB',(1340,1400),bg);d=ImageDraw.Draw(top);cols=defaultdict(list);s=6;ox=90+60*s;oz=150+60*s
 for (x,y,z),n in solid.items():cols[x,z].append((y,n))
 for (x,z),values in cols.items():
  y,n=max(values);d.rectangle((ox+x*s,oz+z*s,ox+x*s+s-1,oz+z*s+s-1),fill=rgb(n))
 d.text((45,24),'FAR RIFT REALM / ACTUAL SOURCE TOPOGRAPHY',font=font(35),fill=light)
 d.text((45,75),'185 × 185 occupied extent • central district + eight satellites • ten connected bridges',font=font(19),fill=(178,190,214))
 labels=[('North harbor',(10,-57)),('NE observatory',(73,-57)),('East court',(76,19)),('SE foundry',(75,84)),('South waypoint',(5,85)),('SW refuge',(-59,84)),('West crystal garden',(-59,18)),('NW watch',(-59,-58)),('Original civic district',(5,1))]
 for text,(x,z)in labels:d.text((ox+x*s,oz+z*s),text,font=font(19),fill=(255,238,181),stroke_width=2,stroke_fill=bg)
 d.text((45,1320),'Source plan only: no native terrain, lighting, creature AI or survival timing claimed.',font=font(18),fill=(178,190,214))
 top.save(out/'realm-overview.png')
 # Axonometric: actual exposed voxel faces, simple fixed material palette.
 scale=5
 def project(p):
  x,y,z=p;return (1150+(x-z)*scale,580+(x+z)*scale*.47-y*scale*.92)
 im=Image.new('RGB',(2300,1450),bg);draw=ImageDraw.Draw(im)
 faces=[((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],1.08),((1,0,0),[(1,0,0),(1,1,0),(1,1,1),(1,0,1)],.77),((0,0,1),[(0,0,1),(0,1,1),(1,1,1),(1,0,1)],.62)]
 coords=[]
 for (x,y,z),n in sorted(solid.items(),key=lambda q:sum(q[0])):
  for (dx,dy,dz),verts,m in faces:
   if (x+dx,y+dy,z+dz)not in solid:
    pts=[project((x+a,y+b,z+c))for a,b,c in verts];coords.extend(pts);draw.polygon(pts,fill=shade(rgb(n),m))
 x0=min(x for x,y in coords);x1=max(x for x,y in coords);y0=min(y for x,y in coords);y1=max(y for x,y in coords)
 im=im.crop((int(x0)-35,int(y0)-110,int(x1)+35,int(y1)+55));draw=ImageDraw.Draw(im)
 draw.text((26,20),'FAR RIFT REALM / ACTUAL SOURCE VOXELS',font=font(32),fill=light)
 draw.text((26,60),'Distinct docks, watch, archive, court, foundry, shelter and garden silhouettes',font=font(19),fill=(178,190,214))
 im.save(out/'realm-axonometric.png')
 # Longitudinal section through the exact central north/south axis and a
 # separate refuge section at the actual two-entry lower chamber.
 sec=Image.new('RGB',(1450,1020),bg);d=ImageDraw.Draw(sec);d.text((30,20),'ACTUAL SOURCE SECTIONS',font=font(30),fill=light)
 def section(points,axis,minh,maxh,origin,scale,label):
  x0,y0=origin;d.text((x0,y0-35),label,font=font(19),fill=light)
  for p,n in points:
   a,b=p;d.rectangle((x0+(a-minh)*scale,y0+(33-b)*scale,x0+(a-minh+1)*scale-1,y0+(34-b)*scale-1),fill=rgb(n))
  d.line((x0,y0+34*scale,x0+(maxh-minh+1)*scale,y0+34*scale),fill=(138,150,174))
 section([((z,y),n)for (x,y,z),n in solid.items()if x==31],0,-60,124,(45,90),7,'North harbour → original civic deck → south waypoint (x=31)')
 section([((x,y),n)for (x,y,z),n in solid.items()if z==107 and -60<=x<=-13],0,-60,-13,(45,460),13,'SW refuge lower hidden chamber + both stairs (z=107)')
 sec.save(out/'realm-sections.png')
 # Equal-scale individual island source projections: independent reviewers
 # can compare actual silhouettes rather than the aggregate ring thumbnail.
 sheet=Image.new('RGB',(1680,970),bg);sd=ImageDraw.Draw(sheet)
 sd.text((25,15),'SATELLITE MODULES / EQUAL-SCALE ACTUAL VOXELS',font=font(28),fill=light)
 for i,m in enumerate(C['modules'][:8]):
  _,_,cells,_,_=decoded((D/(m['asset'].split(':',1)[1]+'.nbt')).read_bytes());blocks={p:n for p,n in cells.items()if n!='air'}
  cx=(i%4)*420+210;cy=(i//4)*450+160;scale=5.0
  def pp(p):
   x,y,z=p;return (cx+(x-z)*scale,cy+(x+z)*scale*.47-y*scale*.92)
  for (x,y,z),n in sorted(blocks.items(),key=lambda q:sum(q[0])):
   for (dx,dy,dz),verts,mul in faces:
    if (x+dx,y+dy,z+dz)not in blocks:sd.polygon([pp((x+a,y+b,z+c))for a,b,c in verts],fill=shade(rgb(n),mul))
  sd.text(((i%4)*420+20,(i//4)*450+400),m['asset'].rsplit('/',1)[-1].replace('_',' ').title(),font=font(17),fill=light)
 sheet.save(out/'realm-module-sheet.png')
if __name__=='__main__':
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path,required=True);a=p.parse_args();render(a.output)
