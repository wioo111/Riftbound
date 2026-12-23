"Resource-only checks and actual authored model projection; no native/client or Java tests."
from pathlib import Path
import json,math,subprocess,tempfile,hashlib
from PIL import Image,ImageDraw
import numpy as np
from generate import ROOT,ASSET,generate,baseline,habitat,CUES,ID
OUT=ROOT/'docs/world/immersion/night_hag';OUT.mkdir(parents=True,exist_ok=True)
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
old=baseline()
for name in ('listen','action','attack','hurt','death'):
    assert old[name]['animation_length']==anim[name]['animation_length']
    for bone,tracks in old[name]['bones'].items():
        for key,v in tracks.items():
            if (name,bone,key)!=('death','root','position'):assert anim[name]['bones'][bone][key]==v,(name,bone,key)
names=[ID,ID+'_variant_1',ID+'_variant_2'];skins=[Image.open(path/f'textures/entity/{n}.png').convert('RGBA') for n in names];assert len({sha(path/f'textures/entity/{n}.png') for n in names})==3
with tempfile.TemporaryDirectory() as t:
    t=Path(t);generate(t)
    for n in [f'geo/{ID}.geo.json',f'animations/{ID}.animation.json']+[f'textures/entity/{n}.png' for n in names]:assert sha(t/n)==sha(path/n),n
    habitat(t);n='forge/biome_modifier/long_night_night_hag.json';assert sha(t/n)==sha(ROOT/'src/main/resources/data/riftstrata'/n)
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


rows=[('Front / side / back / three-quarter',[(None,0,0),(None,0,90),(None,0,180),(None,0,45)]),('Back seated / raised knees / rocking / rear',[('sit',0,180),('sit',0,90),('sit',2,45),('sit',2,180)]),('Rising real frames',[('rise',0,45),('rise',.35,45),('rise',.9,45),('walk',.8,45)]),('Original cast / release / recoil / death',[('listen',1.4,45),('action',.2,45),('hurt',.1,45),('death',.95,45)])]
sheet=Image.new('RGB',(880,len(rows)*246),(19,23,26));draw=ImageDraw.Draw(sheet)
for i,(label,specs) in enumerate(rows):
    draw.text((8,i*246+6),label,fill=(220,225,218))
    for j,(clip,t,angle) in enumerate(specs):sheet.paste(render(clip,t,angle),(j*220,i*246+25))
sheet.save(OUT/'offline-model-keyframes.png')
sil=Image.new('RGB',(880,440),(196,201,197))
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,0))
saved=bones,anim,skins
other=load(path/'geo/red_clad_ghost.geo.json')['minecraft:geometry'][0];bones={b['name']:b for b in other['bones']};anim=load(path/'animations/red_clad_ghost.animation.json')['animations'];skins=[Image.open(path/'textures/entity/red_clad_ghost.png').convert('RGBA')]
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,220))
bones,anim,skins=saved;sil.save(OUT/'offline-silhouettes.png')
# Ground extent during actual authored seated/rising clips. A standing collision envelope remains authoritative.
min_y={k:min(float(np.min(points[:,1])) for t in np.linspace(0,anim[k]['animation_length'],25) for bone,points,cube in cubes(k,float(t))) for k in ('sit','rise','idle','death')};print('min_y',min_y);assert min(min_y.values())>-.10
audio={}
for cue in CUES:
    f=path/f'sounds/wild/{ID}/{cue}.ogg';data=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_entries','stream=codec_name,sample_rate,channels,duration','-of','json',str(f)]))['streams'][0];assert data['codec_name']=='vorbis' and data['channels']==1;audio[cue]={**data,'sha256':sha(f)}
receipt={'scope':'resource and actual model projection only; no JVM/client/server test','bones':len(bones),'cubes':cube_count,'uv_no_overlap':True,'variants':3,'original_combat_tracks_and_durations_preserved_except_visual_death_root_grounding':True,'seated_rise_idle_min_model_y':min_y,'animations':{k:v['animation_length'] for k,v in anim.items()},'audio':audio,'preview_hashes':{f.name:sha(f) for f in OUT.glob('*.png')}}
(OUT/'static-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt))
