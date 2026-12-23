"Static and actual three-dimensional model projection; no native Minecraft run."
from pathlib import Path
import json,math,subprocess,tempfile,hashlib
from PIL import Image,ImageDraw
import numpy as np
from generate import ROOT,ASSET,generate,CUES,ID
OUT=ROOT/'docs/world/immersion/abyss_stalker';OUT.mkdir(parents=True,exist_ok=True)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def load(f):return json.loads(f.read_text())
path=ASSET;model=load(path/f'geo/{ID}.geo.json')['minecraft:geometry'][0];bones={b['name']:b for b in model['bones']};anim=load(path/f'animations/{ID}.animation.json')['animations']
uv=set();glowuv=set();cube_count=0
for bone in bones.values():
    if 'parent' in bone:assert bone['parent'] in bones
    for cube in bone['cubes']:
        cube_count+=1;u,v=cube['uv'];w,h,d=cube['size'];rect={(x,y) for y in range(v,v+h+d) for x in range(u,u+2*(w+d))};assert not uv&rect and all(x<160 and y<160 for x,y in rect);uv|=rect
        if bone['name'].startswith('photophore_'):glowuv|=rect
for name,clip in anim.items():
    for bone,tracks in clip['bones'].items():
        assert bone in bones
        for channel,keys in tracks.items():
            assert max(map(float,keys))<=clip['animation_length']+1e-8
            if clip['loop']:assert list(keys.values())[0]==list(keys.values())[-1]
for n,t in [('swim',28),('circle',22),('warning',18),('rush',10),('recover',22),('hurt',10),('death',18)]:assert round(anim[n]['animation_length']*20)==t
for b in ('trunk','head','jaw','tail','peduncle','fluke'):
    for c,k in anim['warning']['bones'][b].items():assert list(k.values())[-1]==list(anim['rush']['bones'][b][c].values())[0],(b,c)
names=[ID,ID+'_variant_1',ID+'_variant_2'];skins=[Image.open(path/f'textures/entity/{n}.png').convert('RGBA') for n in names];masks=[Image.open(path/f'textures/entity/{n}_glowmask.png').convert('RGBA') for n in names];assert len({sha(path/f'textures/entity/{n}.png') for n in names})==3
for skin,mask in zip(skins,masks):
    active={(x,y) for x in range(160) for y in range(160) if mask.getpixel((x,y))[3]};assert active and active<=glowuv;assert all(skin.getpixel(x)[3] for x in active)
with tempfile.TemporaryDirectory() as t:
    t=Path(t);generate(t)
    for n in [f'geo/{ID}.geo.json',f'animations/{ID}.animation.json']+[f'textures/entity/{n}{suffix}.png' for n in names for suffix in ('','_glowmask')]:assert sha(t/n)==sha(path/n),n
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
        for cube in info.get('cubes',[]):
            org=np.array(cube['origin'],dtype=float);sz=np.array(cube['size'],dtype=float)
            coords=np.array([org+sz*np.array([(i>>2)&1,(i>>1)&1,i&1]) for i in range(8)])
            if 'rotation' in cube:
                pr=np.array(cube.get('pivot',info['pivot']));coords=(coords-pr)@rot(cube['rotation']).T+pr
            yield b,coords@R.T+T,cube
faces=((0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3))
def render(clip,t,angle,variant=0,silhouette=False,night=False,scale=5,width=260,height=220):
    canvas=Image.new('RGB',(width,height),(196,201,197) if silhouette else (5,11,17) if night else (16,25,29));draw=ImageDraw.Draw(canvas)
    camera=np.radians(angle);horizontal=np.array([math.cos(camera),0,-math.sin(camera)]);depth=np.array([math.sin(camera),0,math.cos(camera)]);up=np.array([0.,1.,0.]);rows=[]
    for bone,points,cube in cubes(clip,t):
        if not silhouette:
            u,v=cube['uv'];w,h,d=cube['size'];swatches=[(u+d//2,v+d+h//2),(u+d+w+d//2,v+d+h//2),(u+d+w//2,v+d//2),(u+d+w+w//2,v+d//2),(u+d+w//2,v+d+h//2),(u+d+w+d+w//2,v+d+h//2)]
        for i,f in enumerate(faces):
            verts=points[list(f)];dec=float(np.mean(verts@depth));
            if silhouette:colour=(9,11,13)
            else:
                co=skins[variant].getpixel(swatches[i]);glow=masks[variant].getpixel(swatches[i]);
                if not co[3]:continue
                mul=.11 if night and not glow[3] else .85+.03*i
                colour=tuple(max(0,min(255,int(z*mul))) for z in co[:3])
            proj=[(width/2+float(x@horizontal)*scale,height-32-float(x@up)*scale) for x in verts];rows.append((dec,proj,colour))
    for _,poly,col in sorted(rows,key=lambda x:x[0],reverse=True):draw.polygon(poly,fill=col,outline=tuple(max(0,c-4) for c in col))
    if silhouette:draw.line((8,height-32,width-8,height-32),fill=(85,85,81))
    draw.line((8,height-32-16*scale,18,height-32-16*scale),fill=(110,110,100));draw.text((8,height-47-16*scale),'1 block',fill=(170,170,155));return canvas

rows=[('Front / side / back / three-quarter',[(None,0,0),(None,0,90),(None,0,180),(None,0,45)]),('Slow patrol / gills / warning / jaw extension',[('circle',0,45),('swim',.7,90),('warning',.9,45),('rush',.15,90)]),('Bite / missed turn / hurt / sink',[('rush',.35,45),('recover',.4,45),('hurt',.15,45),('death',.9,45)]),('Dark water - same actual glow mask and solid geometry',[('swim',.2,90),('swim',.5,45),('swim',.8,-90),('circle',.7,45)])]
sheet=Image.new('RGB',(1040,len(rows)*246),(19,23,26));draw=ImageDraw.Draw(sheet)
for i,(label,specs) in enumerate(rows):
    draw.text((8,i*246+6),label,fill=(220,225,218))
    for j,(clip,t,angle) in enumerate(specs):sheet.paste(render(clip,t,angle,variant=j%3 if i==3 else 0,night=i==3),(j*260,i*246+25))
sheet.save(OUT/'offline-model-keyframes.png')
# Common actual unit scale across the much larger Sky Whale; do not resize shark to equal visual height.
sil=Image.new('RGB',(3*400,2*300),(196,201,197))
for j,a in enumerate((0,90,45)):sil.paste(render(None,0,a,silhouette=True,scale=2.5,width=400,height=300),(400*j,0))
saved=bones,anim;other=load(path/'geo/sky_whale.geo.json')['minecraft:geometry'][0];bones={b['name']:b for b in other['bones']};anim={}
for j,a in enumerate((0,90,45)):sil.paste(render(None,0,a,silhouette=True,scale=2.5,width=400,height=300),(400*j,300))
bones,anim=saved;sil.save(OUT/'offline-silhouettes.png')
extent={k:[round(float(v),3) for v in np.ptp(np.concatenate([points for _,points,_ in cubes(k,anim[k]['animation_length']*.5)]),axis=0)] for k in ('swim','warning','rush','recover')}
audio={}
for cue in CUES:
    f=path/f'sounds/wild/{ID}/{cue}.ogg';data=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_entries','stream=codec_name,sample_rate,channels,duration','-of','json',str(f)]))['streams'][0];assert data['codec_name']=='vorbis' and data['channels']==1;audio[cue]={**data,'sha256':sha(f)}
receipt={'scope':'resource and model projection only; no JVM/client/server test','bones':len(bones),'cubes':cube_count,'uv_no_overlap':True,'variants':3,'emission_only_photophore_uv':True,'glow_pixels':[sum(1 for y in range(160) for x in range(160) if m.getpixel((x,y))[3]) for m in masks],'original_windup_rush_recover_intervals':True,'warning_rush_continuity':True,'model_xyz_extent':extent,'comparison_scale_pixels_per_model_unit':2.5,'animations':{k:v['animation_length'] for k,v in anim.items()},'audio':audio,'preview_hashes':{f.name:sha(f) for f in OUT.glob('*.png')}}
(OUT/'static-receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt))
