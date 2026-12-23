"""Static orthographic cuboid preview from the real generated Gecko assets; leaves the game unopened."""
from pathlib import Path
import json,math
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[2]
ART=ROOT/'art/wildlife/mimic_immersion'
ASSET=ROOT/'src/main/resources/assets/riftstrata'
geo=json.loads((ASSET/'geo/mimic.geo.json').read_text())['minecraft:geometry'][0]
an=json.loads((ASSET/'animations/mimic.animation.json').read_text())['animations']
skin=Image.open(ASSET/'textures/entity/mimic.png').convert('RGBA')
bones={b['name']:b for b in geo['bones']}
f=ImageFont.load_default()
assert len(bones)>=24 and set(an)=={"idle","walk","idle_left","walk_left","lure","turn_left","turn_right","exposed_idle","crawl","listen","action","attack","hurt","death","death_exposed"}
assert skin.size==(128,128)
for name,b in bones.items():
    assert not b.get('parent') or b['parent'] in bones and b['parent']!=name
    for c in b['cubes']:
        x,y=c['uv'];w,h,d=c['size']
        assert min(w,h,d)>0 and x+2*(w+d)<=128 and y+h+d<=128
        assert skin.getpixel((x+d,y+d))[3] == 255
for clip in an.values():
    assert set(clip['bones'])<=set(bones)
    for tracks in clip['bones'].values():
        for a in tracks.values():
            assert min(map(float,a))>=0 and max(map(float,a))<=clip['animation_length']+1e-8
for clip in ['turn_left','turn_right']:
    assert 'root' not in an[clip]['bones'] and 'mask' in an[clip]['bones']
    assert an[clip]['bones']['hood']['rotation']['0.8'][1] in (-153,153)
    assert an[clip]['bones']['hunch']['rotation']['0.0']==an[clip]['bones']['hunch']['rotation']['0.8']
    assert an[clip]['animation_length']==1.15
assert an['listen']['animation_length']==1.1 and an['action']['animation_length']==.9
assert an['death']['animation_length']==an['death_exposed']['animation_length']==.95

def frame(ch,t,default):
    if not ch:return np.array(default,float)
    pairs=sorted((float(n),np.array(v,float)) for n,v in ch.items())
    if t<=pairs[0][0]:return pairs[0][1]
    for (ta,a),(tb,b) in zip(pairs,pairs[1:]):
        if t<=tb:return a+(b-a)*(t-ta)/(tb-ta)
    return pairs[-1][1]

def T(x):
    M=np.eye(4);M[:3,3]=x;return M
def S(scale):
    M=np.eye(4);M[:3,:3]=np.diag(scale);return M
def R(angles):
    x,y,z=np.radians(angles);cx,cy,cz=np.cos([x,y,z]);sx,sy,sz=np.sin([x,y,z])
    X=np.array([[1.,0,0],[0,cx,-sx],[0,sx,cx]])
    Y=np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])
    Z=np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])
    M=np.eye(4);M[:3,:3]=Z@Y@X;return M

CORNI=[(x,y,z,1) for x in (0,1) for y in (0,1) for z in (0,1)]
FACES=((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3))
def cubes(clip,time):
    world={}
    for n,b in bones.items():
      q=an[clip]['bones'].get(n,{})
      pivot=np.array(b['pivot'],float)
      mat=world.get(b.get('parent'),np.eye(4))@T(frame(q.get('position'),time,[0,0,0]))@T(pivot)@R(frame(q.get('rotation'),time,[0,0,0]))@S(frame(q.get('scale'),time,[1,1,1]))@T(-pivot)
      world[n]=mat
      for c in b['cubes']:
        pos=np.array(c['origin'],float);w,h,d=c['size']
        points=np.array(CORNI,float)
        points[:,:3]=points[:,:3]*[w,h,d]+pos
        cp=np.array(c.get('pivot',b['pivot']),float)
        points=(mat@T(cp)@R(c.get('rotation',[0,0,0]))@T(-cp)@points.T).T[:,:3]
        if max(np.ptp(points,axis=0))<.2:continue
        u,v=c['uv']; color=skin.getpixel((u+d+w//2,v+d+h//2))[:3]
        yield points,color

def render(draw,rect,clip,sec,azimuth,elevation=0,silhouette=False):
    l,t,w,h=rect;cx=l+w/2;cy=t+h-25
    a=math.radians(azimuth);e=math.radians(elevation)
    right=np.array([math.cos(a),0,math.sin(a)])
    cam=np.array([math.sin(a)*math.cos(e),math.sin(e),-math.cos(a)*math.cos(e)])
    up=np.cross(right,cam)
    draw.rectangle([l+1,t+1,l+w-1,t+h-1],fill=(219,224,229) if silhouette else (25,30,39))
    draw.line((l+16,cy,l+w-16,cy),fill=(150,157,163) if silhouette else (99,107,120))
    order=[]
    for coords,col in cubes(clip,sec):
        for i,face in enumerate(FACES):
            v=coords[list(face)];x=v@right;y=v@up;depth=float(np.mean(v@cam))
            shade=[.85,.64,.59,1,.99,.72][i]
            color=(18,19,22) if silhouette else tuple(min(255,round(c*shade+12)) for c in col)
            order.append((depth,[(cx+valx*6.2,cy-valy*6.2) for valx,valy in zip(x,y)],color))
    for _,points,color in sorted(order,key=lambda q:q[0]):draw.polygon(points,fill=color)

for clip in ("death","death_exposed"):
    for tick in range(20):
        ground=min(float(coords[:,1].min()) for coords,_ in cubes(clip,tick/20))
        assert -.12<=ground<=.12,(clip,tick,ground)
ART.mkdir(parents=True,exist_ok=True)
panel=Image.new('RGB',(1040,560),(10,14,20));d=ImageDraw.Draw(panel)
for row,(clip,sec,label) in enumerate((('idle',.7,'MASK'),('crawl',.35,'EXPOSED'))):
    for col,(a,e,view) in enumerate(((0,0,'front'),(90,0,'side'),(180,0,'back'),(39,13,'three quarter'))):
        x=col*260;y=row*280
        render(d,(x,y+17,260,263),clip,sec,a,e)
        d.text((x+10,y+4),label+' / '+view,font=f,fill='white')
panel.save(ART/'views.png')
panel=Image.new('RGB',(1040,560),(211,219,223));d=ImageDraw.Draw(panel)
for i,(clip,t,label) in enumerate((('lure',0,'Back still'),('turn_left',.45,'Head turns #1'),('turn_left',.8,'Head turns #2'),('turn_left',1.05,'Unfold'),
                                    ('crawl',.25,'Crawl'),('listen',.85,'Crack warning'),('action',.15,'Contact'),('death_exposed',.9,'Death'))):
    x=(i%4)*260;y=(i//4)*280
    render(d,(x,y+17,260,263),clip,t,157,7,True)
    d.text((x+10,y+4),label+'  '+str(t)+'s',font=f,fill=(19,20,24))
panel.save(ART/'silhouette-keyframes.png')
print(f"Validated {len(bones)} bones, {sum(len(b['cubes']) for b in bones.values())} UV cuboids, {len(an)} clips; grayscale pose panels are offline approximations")
