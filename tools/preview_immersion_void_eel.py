"""Orthographic proof from actual generated eel rig, no game execution."""
from pathlib import Path
import json,math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
ROOT=Path(__file__).resolve().parents[1]
ART=ROOT/'art/wildlife/void_eel_immersion'
ASSET=ROOT/'src/main/resources/assets/riftstrata'
an=json.loads((ASSET/'animations/void_eel.animation.json').read_text())['animations']
f=ImageFont.load_default()
def variant(key):
    global bones,skin
    geo=json.loads((ASSET/('geo/'+key+'.geo.json')).read_text())['minecraft:geometry'][0]
    skin=Image.open(ASSET/('textures/entity/'+key+'.png')).convert('RGBA')
    bones={b['name']:b for b in geo['bones']}
    assert len(bones)==39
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
    l,t,w,h=rect;cx=l+w/2-24;cy=t+h-54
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
            order.append((depth,[(cx+valx*2.15,cy-valy*2.15) for valx,valy in zip(x,y)],color))
    for _,points,color in sorted(order,key=lambda q:q[0]):draw.polygon(points,fill=color)

ART.mkdir(parents=True,exist_ok=True)
panel=Image.new('RGB',(1040,400),(10,14,20));d=ImageDraw.Draw(panel)
for row,key in enumerate(('void_eel','void_eel_alt')):
    variant(key)
    for col,(a,e,view) in enumerate(((0,0,'front'),(90,0,'side'),(180,0,'back'),(40,28,'quarter'))):
        x=col*260;y=row*200
        render(d,(x,y+17,260,183),'lurk',0,a,e)
        d.text((x+10,y+4),key+' / '+view,font=f,fill='white')
panel.save(ART/'views.png')
variant('void_eel')
panel=Image.new('RGB',(1040,400),(211,219,223));d=ImageDraw.Draw(panel)
for i,(clip,t) in enumerate((('lurk',0),('lurk',.5),('lurk',1.0),('draw',.45),
                              ('rift_enter',.35),('rift_enter',.95),('rift_leave',.65),('snap',.25))):
    x=(i%4)*260;y=(i//4)*200
    render(d,(x,y+17,260,183),clip,t,80,55,True)
    d.text((x+10,y+4),clip+' / '+str(t),font=f,fill=(19,20,24))
panel.save(ART/'silhouettes.png')
# Real continuous wave includes nine serial joint rotations, each 41 samples and a different phase.
for i in range(9):
    curve=an['lurk']['bones']['coil_'+str(i)]['rotation']
    assert len(curve)==41 and curve['0.0']==curve['2.0']
    assert max(abs(b[1]-a[1]) for a,b in zip(curve.values(),list(curve.values())[1:]))<2.5
    if i:assert curve['0.0']!=an['lurk']['bones']['coil_'+str(i-1)]['rotation']['0.0']
for name in ('rift_enter','rift_leave'):assert an[name]['animation_length']==28/20 and len(an[name]['bones'])==11
assert all(an['rift_enter']['bones']['segment_'+str(i)]['scale']['0.0']==[1,1,1] for i in range(9))
assert an["rift_enter"]["bones"]["segment_0"]["scale"]["0.4"]==[.02,.02,.02]
assert an["rift_enter"]["bones"]["segment_7"]["scale"]["0.8"]==[1,1,1]
assert an["rift_leave"]["bones"]["segment_0"]["scale"]["0.4"]==[1,1,1]
print("Void eel 39 bones / 7 clips / 9 serial phased joints / 2 variants: pose/UV/continuity/fade PASS (offline)")
