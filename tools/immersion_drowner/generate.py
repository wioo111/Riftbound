"""#299 original Drowner overlay. Rebuild approved base rig then layer authored extras.
No shared generator, registry or locale files are changed here. Integration calls generate().
"""
from __future__ import annotations
import argparse, json, math, random, sys, tempfile, subprocess, wave, array
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
import long_night_creatures as night
ASSET=ROOT/'src/main/resources/assets/riftstrata'
HERE=Path(__file__).resolve().parent
ZERO=[0,0,0]
def save(path,value):
    path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(value,indent=2,ensure_ascii=False)+'\n')
def baseline():
    with tempfile.TemporaryDirectory() as t:
        tmp=Path(t)
        for sub in ('geo','animations','textures/entity'): (tmp/sub).mkdir(parents=True)
        old=base.ASSET;base.ASSET=tmp
        try:night.rig_for('drowner',night.MODELS['drowner'][2],24,18)
        finally:base.ASSET=old
        return (json.loads((tmp/'geo/drowner.geo.json').read_text()),json.loads((tmp/'animations/drowner.animation.json').read_text()),Image.open(tmp/'textures/entity/drowner.png').convert('RGBA').copy())
def generate(target=ASSET):
    geo,animation,skin=baseline(); model=geo['minecraft:geometry'][0]
    bones={b['name']:b for b in model['bones']}; clips=animation['animations']; rng=random.Random(299)
    # Desaturate approved fleshy materials, leaving existing silhouette and UV positions intact.
    for y in range(skin.height):
        for x in range(skin.width):
            r,g,b,a=skin.getpixel((x,y))
            if not a:continue
            grey=(r+g+b)/3
            skin.putpixel((x,y),(round(grey*.65+r*.35+7),round(grey*.65+g*.35+4),round(grey*.65+b*.35+7),a))
    pos=[0,65,0]; variants={}
    pal={'hair':(36,43,46),'weed':(65,76,57),'rope':(100,91,69),'shell':(137,128,105),'silt':(82,83,78),'skin':(113,123,123),'eye':(183,190,181),'cloth':(70,79,83),'web':(91,112,111)}
    def joint(name,pivot,parent):
        b={'name':name,'pivot':list(pivot),'parent':parent,'cubes':[]};bones[name]=b;model['bones'].append(b)
    def box(name,origin,size,mat,rot=None):
        w,h,d=size;u,v,row=pos;stride=2*(w+d);height=h+d
        if u+stride>=128:u,v,row=0,v+row+1,0
        assert v+height<128,(name,v,height)
        rect=(u,v,u+stride,v+height);variants.setdefault(mat,[]).append(rect)
        c=pal[mat]
        for yy in range(v,v+height):
            for xx in range(u,u+stride):
                noise=rng.randrange(-9,10)+(5 if (xx-u)%3==0 else 0)- (14 if (yy-v)%5==0 else 0)
                skin.putpixel((xx,yy),(*[max(0,min(255,n+noise)) for n in c],255))
        cube={'origin':origin,'size':size,'uv':[u,v]}
        if rot:cube.update(pivot=bones[name]['pivot'],rotation=rot)
        bones[name]['cubes'].append(cube);pos[:]=[u+stride+1,v,max(row,height)]
    # Attached, wet three-dimensional locks; no camera-facing sheets.
    for i,(x,y,z,l,angle) in enumerate([(-4,19,-2,8,11),(-2,20,-1,10,6),(0,19,0,8,-5),(2,20,-1,9,-9),(4,18,-2,6,-16)]):
        n=f'hair_{i}';joint(n,[x,y,z],'head');box(n,[x-1,y-l,z],[2,l,2],'hair',[0,0,angle]);box(n,[x-1,y-l-2,z+1],[1,3,2],'hair',[8,0,angle])
    # Clouded protruding eyes, asymmetrical veil at cheek; original eye pixels remain.
    joint('eye_l',[-3,17,-11],'head'); box('eye_l',[-4,17,-12],[2,2,1],'eye')
    joint('eye_r',[3,17,-11],'head');box('eye_r',[2,17,-12],[2,2,1],'eye')
    # Water-soaked broad palms with damaged webbing, long fingers (not spikes).
    for side,sgn in [('l',-1),('r',1)]:
        n='hand_'+side;x=sgn*6
        box(n,[x-1,5,-10],[2,1,2],'web')
        box(n,[x-2,5,-11],[1,1,2],'skin')
        box(n,[x+2,5,-10],[1,1,2],'skin')
        # A short proximal wrist seat keeps the complete hand attached under all original clips.
        for cube in bones[n]['cubes']:
            cube['origin'][1]+=.75;cube['origin'][2]+=.75
            if 'pivot' in cube:
                cube['pivot'][1]+=.75;cube['pivot'][2]+=.75
    # One shoulder has a small organic debris load; other remains unobstructed.
    joint('weed_root',[-5,17,3],'body')
    box('weed_root',[-7,15,3],[4,2,3],'silt',[0,0,-12])
    box('weed_root',[-6,16,5],[2,2,1],'shell',[0,0,14])
    box('weed_root',[-8,15,4],[2,1,2],'shell',[0,13,0])
    for i,(x,z) in enumerate([(-7,4),(-5,5),(-3,5)]):
        n=f'weed_{i}';joint(n,[x,16,z],'weed_root');box(n,[x,10-i,z],[1,6+i,1],'weed',[5,0,i*8]);box(n,[x,9-i,z+1],[1,3,2],'weed',[16,0,-8])
    joint('ankle_rope',[-3,2,1],'leg_l')
    box('ankle_rope',[-5,1,-1],[5,1,6],'rope')
    box('ankle_rope',[-5,2,0],[5,1,4],'rope',[0,0,-6])
    joint('rope_tail',[-4,2,3],'ankle_rope');box('rope_tail',[-4,1,3],[1,1,6],'rope',[0,17,0])
    joint('rag',[4,12,3],'body');box('rag',[3,7,4],[3,5,1],'cloth',[12,0,8]);box('rag',[3,5,4],[1,3,1],'cloth',[19,0,9])
    # Preserve original combat, hurt, death tracks and timings. Add inertial locks/weed/rope.
    def key(t):return str(t/20)
    def track(clip,bone,channel,frames):clips[clip]['bones'].setdefault(bone,{})[channel]={key(t):v for t,v in frames.items()}
    def mk(name,length,tracks,loop=True):
        clips[name]={'loop':loop,'animation_length':length/20,'bones':{}}
        for bone,channel,frames in tracks:track(name,bone,channel,frames)
    def rot(b,f):return (b,'rotation',f)
    def tr(b,f):return (b,'position',f)
    def idleLocks(length,wet):
        arr=[]
        for i in range(5):
            a=(-115,-130,-145,-125,-112)[i] if wet else (-8,-4,0,5,7)[i]
            arr.append(rot(f'hair_{i}',{0:[a,0,4-i*2],length//2:[a+(-8 if wet else 4),5-i,0],length:[a,0,4-i*2]}))
        for i in range(3):arr.append(rot(f'weed_{i}',{0:[-45 if wet else 0,0,0],length//2:[-70 if wet else 8,5-i*3,7],length:[-45 if wet else 0,0,0]}))
        arr.extend([rot('rag',{0:[-30 if wet else 0,0,0],length//2:[-50 if wet else 5,3,4],length:[-30 if wet else 0,0,0]}),rot('rope_tail',{0:[-9 if wet else 0,0,-4],length//2:[-27 if wet else 8,0,6],length:[-9 if wet else 0,0,-4]})])
        return arr
    # Terrain: slow uneven hand-led crawl and asymmetric hind foot drag.
    mk('walk',30,[rot('body',{0:[10,0,-4],8:[16,1,6],15:[7,-1,3],24:[14,0,-6],30:[10,0,-4]}),rot('head',{0:[-9,5,0],8:[-16,-4,0],15:[-7,-5,0],24:[-14,3,0],30:[-9,5,0]}),rot('arm_l',{0:[-14,0,-9],8:[-30,0,-4],15:[14,0,-10],24:[6,0,-12],30:[-14,0,-9]}),rot('arm_r',{0:[13,0,8],8:[4,0,9],15:[-16,0,3],24:[-29,0,5],30:[13,0,8]}),rot('hand_l',{0:[0,0,0],8:[-13,0,0],15:[9,0,0],30:[0,0,0]}),rot('leg_l',{0:[5,0,-3],10:[-11,0,1],20:[8,0,2],30:[5,0,-3]}),rot('leg_r',{0:[-4,0,4],13:[9,0,-4],22:[-9,0,1],30:[-4,0,4]}),*idleLocks(30,False)])
    mk('idle',56,[rot('body',{0:[6,0,0],19:[7,0,-2],37:[6,0,1],56:[6,0,0]}),rot('head',{0:[-6,0,0],19:[-6,0,0],28:[-5,11,0],37:[-6,10,0],56:[-6,0,0]}),*idleLocks(56,False)])
    # Actual fluid state chooses these loops. Surface waterline offset is handled
    # by Integration's client-only bone hook, never by hitbox or teleport.
    mk('surface_peek',52,[rot('body',{0:[57,0,0],26:[54,0,1],52:[57,0,0]}),rot('head',{0:[-54,0,0],24:[-52,4,0],52:[-54,0,0]}),tr('head',{0:[0,2,-2],26:[0,2,-2],52:[0,2,-2]}),rot('arm_l',{0:[-55,0,-7],26:[-52,0,-10],52:[-55,0,-7]}),rot('arm_r',{0:[-52,0,10],26:[-55,0,7],52:[-52,0,10]}),*idleLocks(52,True)])
    for i in range(5):
        a=(-90,-94,-100,-91,-88)[i]
        track('surface_peek',f'hair_{i}','rotation',{0:[a,0,4-i*2],26:[a-3,5-i,0],52:[a,0,4-i*2]})
    mk('swim',42,[rot('body',{0:[52,0,-3],10:[54,0,4],21:[51,0,3],31:[54,0,-4],42:[52,0,-3]}),rot('head',{0:[-43,0,0],21:[-47,0,0],42:[-43,0,0]}),rot('arm_l',{0:[-29,0,-13],10:[12,0,-15],21:[20,0,-9],31:[-5,0,-18],42:[-29,0,-13]}),rot('arm_r',{0:[20,0,9],10:[-5,0,18],21:[-29,0,13],31:[12,0,15],42:[20,0,9]}),rot('leg_l',{0:[-8,0,0],21:[12,0,0],42:[-8,0,0]}),rot('leg_r',{0:[12,0,0],21:[-8,0,0],42:[12,0,0]}),*idleLocks(42,True)])
    mk('submerged_idle',54,[rot('body',{0:[49,0,0],27:[51,0,1],54:[49,0,0]}),rot('head',{0:[-43,0,0],25:[-44,11,0],54:[-43,0,0]}),*idleLocks(54,True)])
    # Explicit root reset for each movement loop; client applies waterline offset after animated root pose.
    for name in ('idle','walk','surface_peek','swim','submerged_idle'):
        ticks=round(clips[name]['animation_length']*20);track(name,'root','position',{0:ZERO,ticks:ZERO})
    for name in ('listen','action','attack','hurt','death'):
        ticks=round(clips[name]['animation_length']*20);end=ticks if name=='death' else 0
        for i in range(5):track(name,f'hair_{i}','rotation',{0:ZERO,max(1,ticks//3):[14+i*3,0,5-i*2],ticks:[end*2,0,8-i*3] if end else ZERO})
        for i in range(3):track(name,f'weed_{i}','rotation',{0:ZERO,max(1,ticks//2):[-16-i*4,0,5],ticks:[16,0,6] if end else ZERO})
        track(name,'rope_tail','rotation',{0:ZERO,max(1,ticks//2):[-25,0,11],ticks:[11,0,-8] if end else ZERO})
    save(target/'geo/drowner.geo.json',geo);save(target/'animations/drowner.animation.json',animation)
    dest=target/'textures/entity';dest.mkdir(parents=True,exist_ok=True);skin.save(dest/'drowner.png')
    for n, shifts in [(1,{'weed':(-12,7,-14),'rope':(16,1,-12),'cloth':(-10,-8,5)}),(2,{'weed':(9,-10,-10),'rope':(-15,-12,-7),'cloth':(12,5,-8)})]:
        alt=skin.copy()
        for mat,delta in shifts.items():
            for u,v,x1,y1 in variants[mat]:
                for y in range(v,y1):
                    for x in range(u,x1):
                        c=alt.getpixel((x,y));alt.putpixel((x,y),(*[max(0,min(255,k+z)) for k,z in zip(c[:3],delta)],c[3]))
        alt.save(dest/f'drowner_variant_{n}.png')
    return geo,animation

CUES={'reverse':('Water ripples backward','水纹逆涌',.92),'swim':('Water slips','水下轻涌',.75),'shore':('Wet dragging','湿重拖行',.70),'enter':('Water folds','水声沉落',.62),'leave':('Water drips','水珠滴落',.76),
      'alert':('Water coils','水声骤紧',.82),'action':('Water grabs','水花猛攫',.66),'hurt':('Water sputters','水鬼呛颤',.43),'death':('Water drains','残水泄落',.98)}
def audio():
    dest=ASSET/'sounds/wild/drowner';dest.mkdir(parents=True,exist_ok=True)
    for cue,(en,zh,duration) in CUES.items():
        rng=random.Random('drowner299-'+cue);sr=24000;length=int(duration*sr);lo=0.;slow=0.; samples=array.array('h')
        for i in range(length):
            t=i/sr;u=i/length;n=rng.uniform(-1,1);lo=.86*lo+.14*n;slow=.985*slow+.015*n
            # Distinct wet friction and resonant bubble accents, never voice or sampled third party audio.
            pulse=sum(math.exp(-((u-f)/w)**2) for f,w in ((.17,.055),(.48,.085),(.79,.035)))
            if cue=='reverse':x=.23*lo*(.15+u)+.12*math.sin(2*math.pi*(75*t+45*t*t))*u+.1*slow*pulse
            elif cue=='swim':x=.18*lo*(.35+.65*math.sin(math.pi*u)**2)+.12*slow*pulse
            elif cue=='shore':x=.30*lo*(.15+.85*pulse)+.13*math.sin(2*math.pi*(51*t+13*t*t))*pulse
            elif cue=='enter':x=.40*lo*math.exp(-7*u)+.10*math.sin(2*math.pi*(170*t-70*t*t))*math.exp(-4*u)
            elif cue=='leave':x=.30*lo*pulse+.18*math.sin(2*math.pi*(280*t-110*t*t))*pulse
            elif cue=='alert':x=.34*lo*u+.15*math.sin(2*math.pi*(73*t+85*t*t))*u
            elif cue=='action':x=.43*lo*math.exp(-5*u)+.20*math.sin(2*math.pi*(89*t-35*t*t))*math.exp(-5*u)
            elif cue=='hurt':x=.41*lo*pulse+.12*math.sin(2*math.pi*(97*t-45*t*t))*(1-u)
            else:x=.29*lo*(1-u)+.14*slow*pulse+.11*math.sin(2*math.pi*(57*t-15*t*t))*(1-u)
            env=min(1,u*35,(1-u)*22);samples.append(int(max(-1,min(1,x*env))*32767))
        with tempfile.TemporaryDirectory() as t:
            wav=Path(t)/'source.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,length,'NONE','not compressed'));f.writeframes(samples.tobytes())
            subprocess.run(['ffmpeg','-nostdin','-hide_banner','-loglevel','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest/f'{cue}.ogg')],check=True)
def fragments():
    en={};zh={};sound={}
    for cue,(e,z,_) in CUES.items():
        key=f'subtitles.riftstrata.night.drowner.{cue}';en[key]=e;zh[key]=z
        sound[f'night.drowner.{cue}']={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/drowner/{cue}','attenuation_distance':12}]}
    for filename,content in [('en_us.json',en),('zh_cn.json',zh),('sounds.json',sound)]:save(HERE/filename,content)
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('--audio',action='store_true');a=parser.parse_args()
    generate();fragments()
    if a.audio:audio()
