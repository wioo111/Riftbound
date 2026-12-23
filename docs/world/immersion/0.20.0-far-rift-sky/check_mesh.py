from pathlib import Path
import math,re,json
from PIL import Image,ImageDraw
src=(Path(__file__).resolve().parents[4]/'src/main/java/dev/riftstrata/client/FarRiftBackdrop.java').read_text()
def arr(key):
 text=src.split('float[][] '+key+' = {',1)[1].split('};',1)[0]
 return [[float(v.strip().rstrip('f')) for v in grp.split(',')] for grp in re.findall(r'\{([^{}]+)\}',text)]
profiles=arr('PROFILES'); scars=arr('SCARS')
def sub(a,b):return tuple(x-y for x,y in zip(a,b))
def cross(a,b):return(a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
def dot(a,b):return sum(x*y for x,y in zip(a,b))
mesh=[]; outlines=[]
for h,w,k,p in scars:
 prof=profiles[int(p)]; assert len(prof)==21 and prof[1]==prof[2] and prof[-1]==prof[-2]
 rows=[tuple(prof[i:i+3])for i in range(0,len(prof),3)]
 assert all(a[0]<b[0] for a,b in zip(rows,rows[1:])) and all(lo<hi for _,lo,hi in rows[1:-1])
 def world(row,upper):
  u,lo,hi=row;theta=math.radians(h+u*w);elev=math.radians(k+(hi if upper else lo))
  assert 0<elev<math.radians(32)
  return(88*math.sin(theta),88*math.tan(elev),88*math.cos(theta))
 for i,(a,b) in enumerate(zip(rows,rows[1:])):
  if i!=0:mesh.append((world(a,False),world(a,True),world(b,False)))
  if i!=len(rows)-2:mesh.append((world(b,False),world(a,True),world(b,True)))
 outlines.append([(h+u*w,k+hi)for u,lo,hi in rows]+[(h+u*w,k+lo)for u,lo,hi in reversed(rows)])
assert len(mesh)==60, len(mesh)
areas=[];depths=[]
for a,b,c in mesh:
 n=cross(sub(b,a),sub(c,a)); area=math.sqrt(dot(n,n))/2;assert area>0
 inward=dot(n,a);assert inward<0
 areas.append(area);depths.extend(math.sqrt(dot(v,v)) for v in (a,b,c))
# Angular non-overlap on full panorama, including 360-degree wrap.
for h,w,k,p in scars:
 for h2,w2,k2,p2 in scars:
  if h!=h2:assert abs((h-h2+180)%360-180)>w+w2
# CPU-only concept preview: sky backdrop with actual biome sky RGB and
# source-over alpha from the production vertices. No game claim.
sky=(56,36,87)
im=Image.new('RGB',(1080,240),sky);over=Image.new('RGBA',im.size);draw=ImageDraw.Draw(over)
for poly in outlines:
 for wrap in (-360,0,360):
  draw.polygon([((x+wrap)*3,(38-y)*6)for x,y in poly],fill=(20,23,39,76))
im=Image.alpha_composite(im.convert('RGBA'),over).convert('RGB')
im.save(Path(__file__).with_name('cpu-panorama.png'))
print(json.dumps({'triangles':len(mesh),'vertices':len(mesh)*3,'min_area':min(areas),'max_radius':max(depths),'all_inward':True,'six_nonoverlapping_profiles':True,'tapered_endpoints':True,'preview':'CPU angular projection only; no Forge compile, no actual game'},indent=2))
