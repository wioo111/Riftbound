"""Independent #301 model, animation, variant and sound authoring. No shared output keys written."""
import argparse, array, json, math, random, sys, tempfile, subprocess, wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2]; HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
ASSET=ROOT/'src/main/resources/assets/riftstrata'
ID='red_clad_ghost'
Z=[0,0,0]
def generate(target=ASSET):
    (target/"textures/entity").mkdir(parents=True,exist_ok=True)
    # A continuous layered skirt, with no legs or feet even from low angles.
    rig=base.Rig(ID,'6c2630 a35b51 22171b b18a65 d4bdb3 51252d')
    j,b=rig.joint,rig.box
    # Extend original custom palette contrast: blackened hair and old gilt embroidery.
    j('root',[0,0,0]);j('body',[0,13,0],'root');j('head',[0,23,0],'body')
    b('body',[-3,13,-2],[6,10,5],0);b('body',[-3,15,-3],[6,2,1],3)
    b('body',[-2,18,-3],[4,4,1],1)
    b('head',[-3,23,-3],[6,6,6],2)
    j('veil_top',[0,29,0],'head');b('veil_top',[-4,28,-4],[8,2,8],0)
    b('veil_top',[-4,23,3],[8,5,1],1);b('veil_top',[-4,23,-4],[1,5,8],0)
    b('veil_top',[3,24,-3],[1,4,6],0)
    j('veil_l',[-3,28,-3],'veil_top');b('veil_l',[-4,24,-4],[4,4,1],1)
    j('veil_r',[2,28,-3],'veil_top');b('veil_r',[0,22,-4],[4,6,1],0)
    # Long, overlapping facing locks obscure face from three sides; no painted face.
    for i,(x,y,h,z) in enumerate([(-3,26,13,-3),(-1,25,12,-4),(1,26,14,-3),(3,25,11,-2),(-3,25,12,3),(1,25,11,3)]):
        n='hair_'+str(i);j(n,[x,y,z],'head');b(n,[x-1,y-h,z],[2,h,1],2)
    j('skirt',[0,14,0],'root')
    b('skirt',[-4,7,-3],[8,8,6],5);b('skirt',[-3,11,-4],[6,4,1],1)
    b('skirt',[-5,1,-4],[10,7,8],0)
    # Concave stepped brocade hem, deliberately covers bottom; no leg geometry.
    b('skirt',[-5,0,-4],[10,1,8],5)
    j('hem_l',[-4,8,0],'skirt');b('hem_l',[-6,1,-3],[2,7,6],0,[0,0,-5]);b('hem_l',[-6,0,-3],[2,2,5],5)
    j('hem_r',[4,8,0],'skirt');b('hem_r',[4,1,-3],[2,7,6],5,[0,0,5]);b('hem_r',[4,0,-2],[2,2,4],0)
    j('train',[0,4,3],'skirt');b('train',[-3,0,3],[6,2,6],0)
    j('train_tip',[0,1,8],'train');b('train_tip',[-2,0,8],[4,1,4],1)
    for side,sgn in [('l',1),('r',-1)]:
        x=sgn*4;n='arm_'+side
        j(n,[x,22,0],'body');b(n,[x-1,14,-2],[2,8,4],0)
        j('sleeve_'+side,[x,18,0],n);b('sleeve_'+side,[x-2,8,-3],[4,10,6],5)
        b('sleeve_'+side,[x-2,9,-4],[4,2,1],1)
        j('fingers_'+side,[x,10,-2],'sleeve_'+side)
        b('fingers_'+side,[x-1,8,-3],[1,3,1],4);b('fingers_'+side,[x+1,8,-3],[1,2,1],4)
    def ro(bone,frames):return base.r(bone,frames)
    def pos(bone,frames):return base.p(bone,frames)
    def loop(name,t,motion):
        tracks=[ro('root',{0:Z,t:Z}),pos('root',{0:Z,t:Z}),ro('body',{0:Z,t:Z}),pos('body',{0:Z,t:Z}),ro('head',{0:Z,t:Z})]
        for i in range(6):
            a=3+i%3 if motion else 0
            tracks.append(ro('hair_'+str(i),{0:[a,0,0],t//2:[a+2,0,(-1)**i*2],t:[a,0,0]}))
        for side,sign in [('l',1),('r',-1)]:
            tracks += [ro('arm_'+side,{0:Z,t:Z}),ro('sleeve_'+side,{0:[8 if motion else 0,0,sign*2],t//2:[12 if motion else 1,0,sign*5],t:[8 if motion else 0,0,sign*2]}),
                       ro('hem_'+side,{0:Z,t//2:[2 if motion else 0,0,sign*2],t:Z})]
        tracks += [ro('train',{0:[-9 if motion else 0,0,0],t//2:[-15 if motion else -2,2,3],t:[-9 if motion else 0,0,0]}),
                   ro('train_tip',{0:Z,t//3:[-13 if motion else -2,0,4],2*t//3:[-5,0,-4],t:Z})]
        rig.clip(name,t,tracks,True)
    loop('idle',80,False);loop('walk',48,True);loop('veil',18,False)
    # Existing melee spell immunity remains visibly distinct: close sleeves into a guard
    # and shift the two veil pieces inward; no body shrinking or levitation.
    guard=rig.clips['veil']['bones']
    for side,sign in [('l',1),('r',-1)]:
        guard['arm_'+side]['rotation']={str(t/20):v for t,v in {0:[-17,0,-sign*22],9:[-24,0,-sign*30],18:[-17,0,-sign*22]}.items()}
        guard['sleeve_'+side]['rotation']={str(t/20):v for t,v in {0:[-5,0,-sign*9],9:[-11,0,-sign*14],18:[-5,0,-sign*9]}.items()}
        guard['veil_'+side]={'rotation':{str(t/20):v for t,v in {0:[3,0,sign*4],9:[7,0,sign*8],18:[3,0,sign*4]}.items()}}
    rig.clip('listen',13,[ro('head',{0:Z,4:[-2,13,0],9:[0,7,0],13:Z}),ro('veil_l',{0:Z,6:[-5,0,0],13:Z})])
    rig.clip('attack',16,[ro('arm_l',{0:Z,5:[-49,0,-14],8:[-28,0,12],16:Z}),ro('body',{0:Z,5:[-10,15,0],8:[13,-19,0],16:Z}),ro('sleeve_l',{0:Z,7:[15,0,-8],12:[-8,0,2],16:Z})])
    rig.clip('action',19,[ro('arm_r',{0:Z,8:[-78,0,15],12:[-30,0,0],19:Z}),ro('body',{0:Z,8:[-8,17,0],19:Z}),ro('train_tip',{0:Z,8:[0,0,9],19:Z})])
    rig.clip('hurt',9,[ro('body',{0:Z,2:[-13,8,10],9:Z}),ro('sleeve_r',{0:Z,3:[5,0,-10],9:Z})])
    rig.clip('death',19,[ro('root',{0:Z,6:[10,0,10],19:[0,0,84]}),pos('root',{0:Z,19:[0,-4,0]}),ro('sleeve_l',{0:Z,10:[12,0,0],19:[20,0,0]})])
    old=base.ASSET;base.ASSET=target
    try:rig.save(2.8,2.35)
    finally:base.ASSET=old
    for idx in (1,2):
        im=rig.skin.copy()
        for y in range(im.height):
            for x in range(im.width):
                r,g,b,a=im.getpixel((x,y))
                if a and r>g*1.22 and r>b*1.15:
                    im.putpixel((x,y),(max(0,r-(5 if idx==1 else 12)),max(0,g+(7 if idx==1 else -4)),max(0,b+(4 if idx==1 else 6)),a))
        im.save(target/'textures/entity'/f'{ID}_variant_{idx}.png')
    return rig

CUES={'hurt':(.24,'Ghost recoils','幽魂受击'),'death':(.72,'Silk falls still','红绸垂落'),'alert':(.40,'A veil rustles','盖头轻响'),'action':(.30,'Sleeves sweep','水袖拂动'),'cloth':(.46,'Dry silk brushes','旧绸摩擦'),'appear':(.52,'A faint silk whisper','远处绸响')}
def audio(target=ASSET):
    sr=24000
    for cue,(duration,_,__) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');lo=0.;mid=0.
        for i in range(int(sr*duration)):
            t=i/sr;q=t/duration;raw=rng.uniform(-1,1);lo=.96*lo+.04*raw;mid=.67*mid+.33*raw
            envelope=math.sin(math.pi*q)**1.4
            brush=(mid-lo)*(.8+.2*math.sin(math.tau*11*t))
            tone=math.sin(math.tau*(176*t-19*t*t))*math.exp(-q*4) if cue in ('appear','alert','death') else 0
            out.append(int(7000*envelope*(.85*brush+.12*tone)))
        dest=target/'sounds/wild'/ID/f'{cue}.ogg';dest.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/'a.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,0,'NONE','not compressed'));f.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest)],check=True)
def fragments():
    en={};zh={};sounds={}
    for cue,(_,english,chinese) in CUES.items():
        ev=f'wild.{ID}.{cue}';key='subtitles.riftstrata.'+ev
        en[key]=english;zh[key]=chinese;sounds[ev]={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/{ID}/{cue}','attenuation_distance':12}]}
    for name,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(name+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args()
    generate();fragments()
    if args.audio:audio()
