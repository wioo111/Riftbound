"""Static actual source-grid plan and eye-above projection. No client screenshot."""
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw,ImageFont
import scene as s
from check_scene import check
P=Path(__file__).resolve().parent
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20)
small=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',14)
def color(m):
    n=m.split(':')[0]
    if n=='air':return (24,28,29)
    if 'grass_block' in n:return(70,83,60)
    if any(q in n for q in ('dirt','mud','sand')):return(115,92,66)
    if 'leaves'in n:return(52,69,48)
    if 'dark_oak'in n:return(66,50,36)
    if 'spruce'in n or 'wood'in n or 'log'in n:return(106,78,46)
    if 'terracotta'in n:return(154,144,129)
    if 'mossy'in n:return(84,91,74)
    if 'glass'in n:return(104,133,145)
    if any(q in n for q in ('stone','andesite','brick')):return(110,116,110)
    if 'hay'in n:return(163,137,68)
    if 'water'in n:return(58,105,139)
    if 'soul_lantern'in n:return(70,180,197)
    if 'lantern'in n or 'candle'in n:return(219,155,75)
    return(98,91,80)
colors=np.array([color(p)for p in s.palette],dtype=np.uint8)
top=(s.V!=0).sum(axis=2) # use actual max, not number of solids
y=np.max(np.where(s.V!=0,np.arange(s.H),-1),axis=2)
v=np.take_along_axis(s.V,y[:,:,None],axis=2)[:,:,0]
rgb=colors[v].transpose((1,0,2))
im=Image.fromarray(rgb).resize((1152,1152),Image.Resampling.NEAREST)
board=Image.new('RGB',(1470,1280),(25,30,31));board.paste(im,(48,72));d=ImageDraw.Draw(board)
d.text((48,22),'LOST VILLAGE / EXACT SOURCE PLAN 144 × 144',font=font,fill=(235,223,196))
d.text((48,1235),'Static authored block grid, north up. Terrain and buildings are actual source; no native save or client screenshot.',font=small,fill=(182,190,180))
# Label numbered role extents; actual route floor projected in transparent fine line.
for k,r in s.routes.items():
 if k in ('refuge_main','well_tunnel','well_escape','refuge_to_crypt','crypt_main','east_crypt_return','shelter_descent'):continue
 d.line([(48+x*8+4,72+z*8+4)for x,yy,z in r],fill=(217,189,126),width=2)
for i,(k,r)in enumerate(s.roles.items(),1):
 x0,_,z0,x1,_,z1=r['bounds'];x,z=(x0+x1)/2,(z0+z1)/2
 px,py=48+x*8,72+z*8
 d.ellipse((px-10,py-10,px+10,py+10),fill=(28,31,30),outline=(240,220,177),width=2)
 d.text((px-8,py-9),str(i),font=small,fill=(245,234,210))
 d.text((1220,93+i*49),f'{i:02} {k.replace("_"," ")}',font=small,fill=(228,221,199))
for p in (s.markers['entry'],s.markers['return_side']):
 x,_,z=p;d.ellipse((48+x*8-8,72+z*8-8,48+x*8+8,72+z*8+8),outline=(93,222,174),width=3)
board.save(P/'source-plan.png')
# Axonometric exposed faces in painter ordering. Draw exact outward east/south/top.
out=Image.new('RGB',(1600,1100),(25,30,31));d=ImageDraw.Draw(out);scale=4
def tr(x,y,z):return (800+(x-z)*scale,230+(x+z)*scale*.47-y*scale*1.55)
def shade(c,k):return tuple(int(a*k)for a in c)
for t in range(s.W+s.D-1):
 for x in range(max(0,t-(s.D-1)),min(s.W-1,t)+1):
    z=t-x
    for yy in np.flatnonzero(s.V[x,z,:]):
      m=int(s.V[x,z,yy]);c=tuple(map(int,colors[m]))
      if x==s.W-1 or s.V[x+1,z,yy]==0:d.polygon([tr(x+1,yy,z),tr(x+1,yy,z+1),tr(x+1,yy+1,z+1),tr(x+1,yy+1,z)],fill=shade(c,.72))
      if z==s.D-1 or s.V[x,z+1,yy]==0:d.polygon([tr(x,yy,z+1),tr(x+1,yy,z+1),tr(x+1,yy+1,z+1),tr(x,yy+1,z+1)],fill=shade(c,.84))
      if yy==s.H-1 or s.V[x,z,yy+1]==0:d.polygon([tr(x,yy+1,z),tr(x+1,yy+1,z),tr(x+1,yy+1,z+1),tr(x,yy+1,z+1)],fill=c)
d.text((42,25),'LOST VILLAGE / SOURCE GRID AXONOMETRIC',font=font,fill=(235,223,196))
d.text((42,1052),'Actual authored block heights and faces; palette approximation, no native lighting or client screenshot.',font=small,fill=(182,190,180))
out.save(P/'source-axonometric.png')
print('STATIC SOURCE RENDERS',P/'source-plan.png',P/'source-axonometric.png')

# Four exact eye positions taken from the authored route, simple occupied-voxel
# ray render (full-cell proxy of non-cube states, explicitly not native lighting).
def camera(eye,target,w=680,h=410):
    E=np.array(eye,dtype=float);forward=np.array(target,dtype=float)-E;forward/=np.linalg.norm(forward)
    right=np.cross(forward,np.array([0.,1.,0.]));right/=np.linalg.norm(right);up=np.cross(right,forward)
    xx,yy=np.meshgrid(np.linspace(-1,1,w),np.linspace(1,-1,h))
    ray=forward+xx[:,:,None]*right*.84+yy[:,:,None]*up*.51
    ray/=np.linalg.norm(ray,axis=2)[:,:,None];ray=ray.reshape(-1,3)
    sky=np.zeros((h*w,3),dtype=np.uint8);sky[:]=[112,122,119]
    out=sky.copy();alive=np.arange(h*w);previous=np.broadcast_to(np.floor(E).astype(int),(h*w,3)).copy()
    for t in np.arange(.10,110,.18):
      if not len(alive):break
      q=np.floor(E+ray[alive]*t).astype(int);ok=(q[:,0]>=0)&(q[:,0]<144)&(q[:,2]>=0)&(q[:,2]<144)&(q[:,1]>=0)&(q[:,1]<64)
      hit=np.zeros(len(alive),dtype=bool);valid=np.flatnonzero(ok)
      if len(valid):
        a,b,c=q[valid].T;m=s.V[a,c,b];take=m!=0
        at=valid[take];hit[at]=True
        face=q[at]-previous[alive[at]]
        shade=np.where(face[:,1]!=0,.97,np.where(face[:,0]!=0,.77,.86))
        base=colors[m[take]].astype(float)*shade[:,None]
        # Simple ambient depth cue, no claim of real in-game lighting.
        fog=min(.72,t/165);base=base*(1-fog)+np.array([91,100,96])*fog
        out[alive[at]]=base.astype(np.uint8)
      previous[alive]=q;alive=alive[ok&~hit]
    return Image.fromarray(out.reshape(h,w,3))
views=[('Arrival from southern lane',(72.5,26.62,141.5),(67.5,26,111.5)),
       ('Village commons toward church',(74.5,29.62,79.5),(84.5,40,42.5)),
       ('Refuge / actual ration corridor',(98.5,16.62,76.5),(92.5,16.62,62.5)),
       ('East return stair from crypt',(99.5,16.62,43.5),(99.5,24,34.5))]
board=Image.new('RGB',(1440,1010),(25,30,31));d=ImageDraw.Draw(board);d.text((32,20),'LOST VILLAGE / FOUR ACTUAL SOURCE ROUTE EYES',font=font,fill=(235,223,196))
for i,(label,eye,target) in enumerate(views):
 x=32+(i%2)*704;yy=62+(i//2)*456
 board.paste(camera(eye,target),(x,yy));d.text((x,yy+414),label+'  '+str(eye),font=small,fill=(220,212,196))
d.text((32,975),'Exact source occupancy, approximate full-voxel palette and depth shading; native stairs, glass, lighting and live encounter not simulated.',font=small,fill=(182,190,180))
board.save(P/'source-route-eyes.png')
# Longitudinal cuts through exact cellar and exit; no hidden rooms invented.
cut=Image.new('RGB',(1530,880),(25,30,31));d=ImageDraw.Draw(cut)
d.text((32,20),'LOST VILLAGE / SOURCE VERTICAL SECTIONS',font=font,fill=(235,223,196))
for i,x in enumerate((92,98,99)):
 y0=60+i*258
 panel=Image.fromarray(colors[s.V[x,:,:]].transpose((1,0,2))[::-1]).resize((1152,240),Image.Resampling.NEAREST)
 cut.paste(panel,(42,y0));d.text((1210,y0+25),f'Local X={x}',font=font,fill=(220,214,196))
 for name in ('shelter_descent','refuge_to_crypt','east_crypt_return','well_escape'):
    points=[(42+z*8+4,y0+(63-y)*240/64+2)for xx,y,z in s.routes[name]if xx==x]
    if len(points)>1:d.line(points,fill=(255,181,76),width=3)
d.text((42,850),'Actual cut planes along source Z; orange marks only route floor points intersecting the plane.',font=small,fill=(182,190,180))
cut.save(P/'source-sections.png')
