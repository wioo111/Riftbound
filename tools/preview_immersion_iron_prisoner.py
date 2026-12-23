"""Orthographic proof from actual generated deer rig, no game execution."""
from pathlib import Path
import json,math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parents[1]
ART=ROOT/'art/wildlife/iron_prisoner_immersion'
ASSET=ROOT/'src/main/resources/assets/riftstrata'
an=json.loads((ASSET/'animations/iron_mask_prisoner.animation.json').read_text())['animations']
f=ImageFont.load_default()
def variant(key):
    global bones,skin
    geo=json.loads((ASSET/('geo/iron_mask_prisoner.geo.json')).read_text())['minecraft:geometry'][0]
    skin=Image.open(ASSET/('textures/entity/'+key+'.png')).convert('RGBA')
    bones={b['name']:b for b in geo['bones']}
    assert len(bones)==19
    for name,b in bones.items():
        assert not b.get('parent') or b['parent'] in bones
        for c in b['cubes']:
            x,y=c['uv'];w,h,d=c['size']
            assert min(w,h,d)>0 and x+2*(w+d)<=skin.width and y+h+d<=skin.height
    for clip in an.values():assert set(clip['bones'])<=set(bones)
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
            order.append((depth,[(cx+valx*4.35,cy-valy*4.35) for valx,valy in zip(x,y)],color))
    for _,points,color in sorted(order,key=lambda q:q[0]):draw.polygon(points,fill=color)

ART.mkdir(parents=True,exist_ok=True)
panel=Image.new('RGB',(1040,560),(10,14,20));d=ImageDraw.Draw(panel)
for row,key in enumerate(('iron_mask_prisoner','iron_mask_prisoner_alt')):
    variant(key)
    for col,(a,e,view) in enumerate(((0,0,'front'),(90,0,'side'),(180,0,'back'),(40,10,'quarter'))):
        x=col*260;y=row*280
        render(d,(x,y+17,260,263),'idle',0,a,e)
        d.text((x+10,y+4),key+' / '+view,font=f,fill='white')
panel.save(ART/'views.png')
variant('iron_mask_prisoner')
panel=Image.new('RGB',(1040,560),(211,219,223));d=ImageDraw.Draw(panel)
for i,(clip,t) in enumerate((('idle',0),('walk',.4),('walk',.8),('hide',.25),
                              ('mask_bang',.2),('mask_bang',.35),('mask_bang',.55),('death',.95))):
    x=(i%4)*260;y=(i//4)*280
    render(d,(x,y+17,260,263),clip,t,40,5,True)
    d.text((x+10,y+4),clip+' / '+str(t),font=f,fill=(19,20,24))
panel.save(ART/'silhouettes.png')
assert an['mask_bang']['animation_length']==14/20
for n in ('arm_l','arm_r','arm_l_fore','arm_r_fore'):
    assert '0.35' in an['mask_bang']['bones'][n]['rotation']
for n in ('chain_l0','chain_l1','chain_r0','chain_r1','chain_r2'):
    assert len(an['walk']['bones'][n]['rotation'])==33
def group(clip,t):
    cs=list(cubes(clip,t));out={};i=0
    for n,b in bones.items():
        c=cs[i:i+len(b['cubes'])];i+=len(c)
        if c:out[n]=np.concatenate([x[0] for x in c])
    return out
g=group('mask_bang',.35)
for side,sign in [('l',-1),('r',1)]:
    cuff=g['cuff_'+side].mean(0)
    assert abs(cuff[0]-sign*5)<.3 and 25<cuff[1]<28 and -9<cuff[2]<-7
for tick in range(33):
    assert min(v[:,1].min() for n,v in group('walk',tick/20).items() if n.startswith('chain_'))>=-.01
for tick in range(20):
    assert abs(min(v[:,1].min() for v in group('death',tick/20).values()))<.015
print("Iron prisoner 19 bones / 9 clips / 2 textures: UV, phase, staggered chain PASS (offline)")
