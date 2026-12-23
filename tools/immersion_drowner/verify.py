"""Resource-only QA: deterministic regen, actual 3D cube/keyframe projection and audio metadata.
Not a game renderer or native gameplay test.
"""
from pathlib import Path
import json, math, subprocess, tempfile, hashlib, sys
from PIL import Image, ImageDraw
import numpy as np
from generate import ROOT,ASSET,generate,baseline,HERE,CUES
OUT=ROOT/'docs/world/immersion/drowner';OUT.mkdir(parents=True,exist_ok=True)
def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def load(f):return json.loads(f.read_text())
path=ASSET
model=load(path/'geo/drowner.geo.json')['minecraft:geometry'][0]
bones={x['name']:x for x in model['bones']};anim=load(path/'animations/drowner.animation.json')['animations']
basegeo,baseanim,_=baseline();oldbones=basegeo['minecraft:geometry'][0]['bones']
assert all(bones[b['name']]['pivot']==b['pivot'] and bones[b['name']].get('parent')==b.get('parent') and bones[b['name']]['cubes'][:len(b['cubes'])]==b['cubes'] for b in oldbones)
for name in ('listen','action','attack','hurt','death'):
    old=baseanim['animations'][name];new=anim[name]
    assert old['animation_length']==new['animation_length']
    assert all(new['bones'][bone]==tracks for bone,tracks in old['bones'].items())
uv=set();cube_count=0
for bone in bones.values():
    if 'parent' in bone:assert bone['parent'] in bones
    for cube in bone['cubes']:
        cube_count+=1
        u,v=cube['uv'];w,h,d=cube['size']
        assert all(isinstance(i,int) and i>0 for i in (w,h,d))
        rect={(x,y) for y in range(v,v+h+d) for x in range(u,u+2*(w+d))}
        assert not uv&rect,(bone['name'],cube);assert all(x<128 and y<128 for x,y in rect);uv|=rect
for clip,c in anim.items():
    assert all(b in bones for b in c['bones'])
    for bone,tracks in c['bones'].items():
        for channel,keys in tracks.items():
            assert 0<=min(map(float,keys))<=max(map(float,keys))<=c['animation_length']+1e-8
            if c['loop']:
                assert list(keys.values())[0]==list(keys.values())[-1],(clip,bone,channel)
with tempfile.TemporaryDirectory() as t:
    t=Path(t);generate(t)
    for name in ('geo/drowner.geo.json','animations/drowner.animation.json','textures/entity/drowner.png','textures/entity/drowner_variant_1.png','textures/entity/drowner_variant_2.png'):
        assert sha(t/name)==sha(path/name),name
skins=[Image.open(path/f'textures/entity/{n}.png').convert('RGBA') for n in ('drowner','drowner_variant_1','drowner_variant_2')]
assert len({sha(path/f'textures/entity/{n}.png') for n in ('drowner','drowner_variant_1','drowner_variant_2')})==3
for skin in skins: assert skin.size==(128,128)
# transform actual model cubes around authored pivots and hierarchical keyframe bones.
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
rows=[('Approved rig + details',[(None,0,0),(None,0,90),(None,0,180),(None,0,45)]),
      ('Variant swatches',[(None,0,45),(None,0,45),(None,0,45),(None,0,90)]),
      ('Crawl / glance', [('walk',0,45),('walk',.4,45),('walk',.75,45),('idle',1.4,45)]),
      ('Water modes', [('surface_peek',.6,0),('surface_peek',.6,90),('swim',.5,45),('submerged_idle',1.25,45)]),
      ('Combat timing', [('listen',.45,45),('listen',.9,45),('action',.25,45),('death',.95,45)])]
sheet=Image.new('RGB',(4*220,5*246),(19,23,26));draw=ImageDraw.Draw(sheet)
for i,(label,specs) in enumerate(rows):
    draw.text((8,i*246+6),label,fill=(220,225,218))
    for j,(clip,t,angle) in enumerate(specs):
        sheet.paste(render(clip,t,angle,j if i==1 and j<3 else 0,waterline=18.5 if clip=='surface_peek' else None),(j*220,i*246+25))
sheet.save(OUT/'offline-model-keyframes.png')
# Actual scale silhouette vs separate distinct comparison model, using its real geometry.
# Front/side/back/oblique silhouettes; name intentionally not rendered on each specimen.
surface={}
for t in np.linspace(0,anim['surface_peek']['animation_length'],53):
    for bone,points,cube in cubes('surface_peek',float(t)):
        high=float(max(points[:,1]));surface[bone]=max(surface.get(bone,-1e5),high)
assert all(y<18.5 for b,y in surface.items() if b!='head' and not b.startswith(('hair_','eye_'))),surface
assert min(surface['eye_l'],surface['eye_r'])>18.5
sil=Image.new('RGB',(880,440),(196,201,197))
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,0))
# Comparison with the separate actual #300 existing resource, not a made-up mouth icon.
saved_bones,saved_anim,saved_skins=bones,anim,skins
other=load(path/'geo/shriek_wraith.geo.json')['minecraft:geometry'][0]
bones={b['name']:b for b in other['bones']};anim=load(path/'animations/shriek_wraith.animation.json')['animations']
skins=[Image.open(path/'textures/entity/shriek_wraith.png').convert('RGBA')]
for j,a in enumerate((0,90,180,45)):sil.paste(render(None,0,a,silhouette=True),(220*j,220))
bones,anim,skins=saved_bones,saved_anim,saved_skins
sil.save(OUT/'offline-silhouettes.png')
audio={}
for cue in CUES:
    f=path/f'sounds/wild/drowner/{cue}.ogg'
    data=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_entries','stream=codec_name,sample_rate,channels,duration','-of','json',str(f)]))['streams'][0]
    assert data['codec_name']=='vorbis' and data['channels']==1 and 0.3<float(data['duration'])<1.2
    audio[cue]={**data,'sha256':sha(f)}
receipt={'scope':'static checks and offline three-dimensional keyframe projections, not game renderer or native tests','bone_count':len(bones),'cube_count':cube_count,'all_original_pivots_and_cubes_preserved':True,'all_original_combat_keyframes_and_timings_preserved':True,'uv_no_overlap':True,'variants':3,'body_height':'unchanged entity registration','animations':{k:v['animation_length'] for k,v in anim.items()},'surface_waterline_model_units':18.5,'surface_nonhead_max':max(y for b,y in surface.items() if b!='head' and not b.startswith(('hair_','eye_'))),'offline_scope':'top row Drowner; bottom prior #300 actual resource; name-hidden comparison','audio':audio,'deterministic_generated_geometry_animation_textures':True,'actual_runtime_tests':'pending integration sole game slot','preview_hashes':{f.name:sha(f) for f in OUT.glob('*.png')}}
(OUT/'static-receipt.json').write_text(json.dumps(receipt,ensure_ascii=False,indent=2)+'\n');print(json.dumps(receipt,ensure_ascii=False))
