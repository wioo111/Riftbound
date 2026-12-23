"Resource and actual model projection only; no runtime/game rendering claims."
from pathlib import Path
import json,math,subprocess,tempfile,hashlib
from PIL import Image,ImageDraw
import numpy as np
from generate import ROOT,ASSET,generate,CUES,ID
OUT=ROOT/'docs/world/immersion/shrieker';OUT.mkdir(parents=True,exist_ok=True)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def load(f):return json.loads(f.read_text())
path=ASSET;model=load(path/f'geo/{ID}.geo.json')['minecraft:geometry'][0];bones={b['name']:b for b in model['bones']};anim=load(path/f'animations/{ID}.animation.json')['animations']
uv=set();cube_count=0
for bone in bones.values():
    if 'parent' in bone:assert bone['parent'] in bones
    for cube in bone['cubes']:
        cube_count+=1;u,v=cube['uv'];w,h,d=cube['size'];rect={(x,y) for y in range(v,v+h+d) for x in range(u,u+2*(w+d))};assert not uv&rect and all(x<128 and y<128 for x,y in rect);uv|=rect
for name,clip in anim.items():
    for bone,tracks in clip['bones'].items():
        assert bone in bones
        for channel,keys in tracks.items():
            assert max(map(float,keys))<=clip['animation_length']+1e-8
            if clip['loop']:assert list(keys.values())[0]==list(keys.values())[-1]
for n,t in [('listen',30),('action',18),('attack',13),('hurt',9),('death',19)]:assert round(anim[n]['animation_length']*20)==t
for bone,channel in [('chest','scale'),('head','rotation'),('body','rotation'),('jaw','rotation'),('throat','scale'),('arm_l','rotation'),('arm_r','rotation')]:assert list(anim['listen']['bones'][bone][channel].values())[-1]==list(anim['action']['bones'][bone][channel].values())[0]
assert list(anim['listen']['bones']['chest']['scale'].values())[-1]==[1.38,1.07,1.48]
names=[ID,ID+'_variant_1',ID+'_variant_2'];skins=[Image.open(path/f'textures/entity/{n}.png').convert('RGBA') for n in names];assert len({sha(path/f'textures/entity/{n}.png') for n in names})==3
with tempfile.TemporaryDirectory() as t:
    t=Path(t);generate(t)
    for n in [f'geo/{ID}.geo.json',f'animations/{ID}.animation.json']+[f'textures/entity/{n}.png' for n in names]:assert sha(t/n)==sha(path/n),n
def rot(v):
    a,b,c=np.radians(v);ca,sa=math.cos(a),math.sin(a);cb,sb=math.cos(b),math.sin(b);cc,sc=math.cos(c),math.sin(c)
    return np.array([[cc,-sc,0],[sc,cc,0],[0,0,1]]) @ np.array([[cb,0,sb],[0,1,0],[-sb,0,cb]]) @ np.array([[1,0,0],[0,ca,-sa],[0,sa,ca]])
def read(keys,t,default):
    if not keys:return np.array(default,dtype=float)
    a=sorted((float(k),np.array(v,dtype=float)) for k,v in keys.items())
    if t<=a[0][0]:return a[0][1]
    if t>=a[-1][0]:return a[-1][1]
    for (t1,v1),(t2,v2) in zip(a,a[1:]):
        if t1<=t<=t2:return v1+(v2-v1)*(t-t1)/(t2-t1)
def cubes(clip,t):
    cache={}; tracks=anim[clip]['bones'] if clip else {}
    def xf(b):
        if b in cache:return cache[b]
        pivot=np.array(bones[b]['pivot'],dtype=float);d=tracks.get(b,{})
        R=rot(read(d.get('rotation'),t,[0,0,0]))@np.diag(read(d.get('scale'),t,[1,1,1]))
        trans=pivot-R@pivot+read(d.get('position'),t,[0,0,0])
        if 'parent' in bones[b]:
            par,ptrans=xf(bones[b]['parent']);trans=par@trans+ptrans;R=par@R
        cache[b]=(R,trans);return R,trans
    for b,info in bones.items():
        R,T=xf(b)
        for cube in info['cubes']:
            org=np.array(cube['origin'],dtype=float);sz=np.array(cube['size'],dtype=float)
            coords=np.array([org+sz*np.array([(i>>2)&1,(i>>1)&1,i&1]) for i in range(8)])
            if 'rotation' in cube:
                pr=np.array(cube.get('pivot',info['pivot']));coords=(coords-pr)@rot(cube['rotation']).T+pr
            yield b,coords@R.T+T,cube
faces=((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3))
def render(clip,t,angle,variant=0,silhouette=False,waterline=None):
    canvas=Image.new('RGB',(220,220),(196,201,197) if silhouette else (16,25,29));draw=ImageDraw.Draw(canvas)
    camera=np.radians(angle);horizontal=np.array([math.cos(camera),0,-math.sin(camera)]);depth=np.array([math.sin(camera),0,math.cos(camera)]);up=np.array([0.,1.,0.])
    rows=[];skin=skins[variant]
    for bone,points,cube in cubes(clip,t):
        u,v=cube['uv'];w,h,d=cube['size']
        swatches=[(u+d//2,v+d+h//2),(u+d+w+d//2,v+d+h//2),(u+d+w//2,v+d//2),(u+d+w+w//2,v+d//2),(u+d+w//2,v+d+h//2),(u+d+w+d+w//2,v+d+h//2)]
        for i,f in enumerate(faces):
            verts=points[list(f)];dec=float(np.mean(verts@depth));co=skin.getpixel(swatches[i]);colour=(9,11,13) if silhouette else tuple(max(0,min(255,int(z*(.78+.05*i)))) for z in co[:3])
            proj=[(110+float(x@horizontal)*5,185-float(x@up)*5) for x in verts]
            rows.append((dec,proj,colour))
    for _,poly,col in sorted(rows,key=lambda x:x[0],reverse=True):draw.polygon(poly,fill=col,outline=tuple(max(0,c-10) for c in col))
    draw.line((8,185,212,185),fill=(85,85,81));draw.line((10,105,20,105),fill=(110,110,100));draw.text((8,90),'1 block', fill=(170,170,155))
    if waterline is not None:
        y=int(185-waterline*5);draw.line((5,y,215,y),fill=(94,151,168),width=2)
    return canvas


rows=[('Front / side / back / three-quarter',[(None,0,0),(None,0,90),(None,0,180),(None,0,45)]),('Inhale expansion and backward head',[('listen',0,45),('listen',.75,45),('listen',1.5,45),('listen',1.5,90)]),('Release, recoil and death',[('action',.15,45),('action',.4,90),('hurt',.2,45),('death',.95,45)]),('Idle and close paired walking',[('idle',0,45),('idle',1.75,0),('walk',.3,45),('walk',.9,90)])]
sheet=Image.new('RGB',(880,len(rows)*246),(19,23,26));draw=ImageDraw.Draw(sheet)
for i,(label,specs) in enumerate(rows):
    draw.text((8,i*246+6),label,fill=(220,225,218))
    for j,(clip,t,angle) in enumerate(specs):sheet.paste(render(clip,t,angle),(j*220,i*246+25))
sheet.save(OUT/'offline-model-keyframes.png')
sil=Image.new('RGB',(880,440),(196,201,197))
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,0))
def dims():
    pts=np.concatenate([points for _,points,_ in cubes(None,0)],axis=0)
    return [round(float(x),3) for x in np.ptp(pts,axis=0)]
shriek_dims=dims()
saved=bones,anim,skins
other=load(path/'geo/drowner.geo.json')['minecraft:geometry'][0];bones={b['name']:b for b in other['bones']};anim=load(path/'animations/drowner.animation.json')['animations'];skins=[Image.open(path/'textures/entity/drowner.png').convert('RGBA')]
drowner_dims=dims()
assert shriek_dims[1]/shriek_dims[2]>2 and drowner_dims[2]/drowner_dims[1]>.85,(shriek_dims,drowner_dims)
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,220))
bones,anim,skins=saved;sil.save(OUT/'offline-silhouettes.png')
min_y={k:min(float(np.min(points[:,1])) for t in np.linspace(0,anim[k]['animation_length'],30) for bone,points,cube in cubes(k,float(t))) for k in ('idle','listen','action','death')};print('min_y',min_y);assert min(min_y.values())>-.1
audio={}
for cue in CUES:
    f=path/f'sounds/wild/{ID}/{cue}.ogg';data=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_entries','stream=codec_name,sample_rate,channels,duration','-of','json',str(f)]))['streams'][0];assert data['codec_name']=='vorbis' and data['channels']==1;audio[cue]={**data,'sha256':sha(f)}
receipt={'scope':'resource and actual model projection only; no JVM/client/server test','bones':len(bones),'cubes':cube_count,'uv_no_overlap':True,'variants':3,'original_combat_timing_and_listen_action_continuity':True,'chest_peak_scale':[1.38,1.07,1.48],'scale_matched_shrieker_xyz':shriek_dims,'scale_matched_drowner_xyz':drowner_dims,'standing_cast_death_min_model_y':min_y,'animations':{k:v['animation_length'] for k,v in anim.items()},'audio':audio,'preview_hashes':{f.name:sha(f) for f in OUT.glob('*.png')}}
(OUT/'static-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt))
