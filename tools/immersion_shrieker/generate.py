"""#300 independent vertical lament rig, articulated open jaw, chest expansion and original audio."""
import argparse,array,json,math,random,subprocess,sys,tempfile,wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2];HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
ID='shriek_wraith';ASSET=ROOT/'src/main/resources/assets/riftstrata';Z=[0,0,0]
def generate(target=ASSET):
    (target/'textures/entity').mkdir(parents=True,exist_ok=True)
    # Ash, ivory, black oral cavity, shredded dull robe, dried throat, dull bone.
    g=base.Rig(ID,'3e3b43 a69e93 09080e 56505c 807376 7a7470')
    j,b=g.joint,g.box
    j('root',[0,0,0]);j('body',[0,13,0],'root')
    b('body',[-2,11,-2],[4,7,4],0)
    j('chest',[0,20,0],'body')
    # One coherent concave chest, no horizontal chest stripe/badge/parallel bars.
    b('chest',[-3,17,-2],[6,9,5],0)
    b('chest',[-2,18,-3],[4,6,1],2)
    for sign in (-1,1):b('chest',[sign*2-1,21,-2],[2,6,5],3,[0,0,-sign*12])
    j('head',[0,26,0],'body')
    # Open hollow asymmetric vertical oral arch. Dark back is recessed from lip tips.
    b('head',[-3,23,0],[6,9,3],2);b('head',[-3,23,3],[6,9,1],0)
    b('head',[-4,30,-5],[8,3,6],1)
    b('head',[-4,23,-4],[2,7,5],1,[3,0,-7])
    b('head',[2,23,-4],[2,7,5],1,[3,0,7])
    b('head',[-2,27,-4],[4,3,1],2)
    for x in (-3,-1,1,2):b('head',[x,29,-5],[1,2,1],5)
    j('jaw',[0,27,0],'head')
    b('jaw',[-3,19,-4],[6,2,5],1,[7,0,0])
    b('jaw',[-4,20,-3],[2,6,2],5,[6,0,-6])
    b('jaw',[2,20,-3],[2,6,2],5,[6,0,6])
    b('jaw',[-2,21,-3],[4,1,3],4)
    for x in (-2,0,2):b('jaw',[x,21,-5],[1,1,1],1)
    j('throat',[0,23,0],'body')
    # Longitudinal folds in the exposed voice tube, never the old parallel chest stripes.
    b('throat',[-2,20,-4],[4,6,2],4)
    for i,x in enumerate((-2,0,2)):
        b('throat',[x-1,21+(i%2),-5],[1,5-(i%2),1],2,[4,0,(i-1)*5])
    j('mark',[0,14,2],'body');b('mark',[-2,9,2],[4,6,1],3)
    # High elbows and palms cupped over ears, thin separated fingertips.
    for sign,side in ((-1,'l'),(1,'r')):
        arm='arm_'+side;j(arm,[sign*4,24,0],'body')
        b(arm,[sign*5-1,22,-1],[2,7,3],0,[0,0,sign*17])
        j('hand_'+side,[sign*5,29,-1],arm)
        b('hand_'+side,[sign*4-1,26,-2],[2,5,4],1,[0,0,-sign*9])
        for i in range(3):
            n=f'finger_{side}_{i}';j(n,[sign*4,29+i,-2],'hand_'+side)
            b(n,[sign*4-1,28+i,-3],[2,1,1],5,[0,sign*11,0])
        # Tight paired legs and disjoint vertical rag tails, no crawling hands.
        leg='leg_'+side;j(leg,[sign,12,0],'root')
        b(leg,[sign-1,2,-1],[2,10,3],0);b(leg,[sign-1,0,-2],[2,2,4],5)
        n='rag_'+side;j(n,[sign*2,13,1],'body')
        b(n,[sign*2-1,5,1],[2,8,2],3,[0,0,sign*5])
        b(n,[sign*2-1,2+(0 if side=='l' else 2),2],[1,5,1],3,[6,0,sign*9])
    j('rag_back',[0,14,3],'body');b('rag_back',[-2,3,3],[4,11,1],3,[8,0,0])
    def r(n,f):return base.r(n,f)
    def p(n,f):return base.p(n,f)
    def s(n,f):return base.s(n,f)
    # Long stillness, hands at ears, upright head and tight leg stride.
    def regular(name,t,moving):
        tracks=[r('body',{0:Z,t:Z}),p('root',{0:Z,t:Z}),r('root',{0:Z,t:Z}),r('head',{0:[7,0,0],t//2:[8,0,1],t:[7,0,0]}),
            r('jaw',{0:[-4,0,0],t//2:[-5,0,0],t:[-4,0,0]}),s('chest',{0:[1,1,1],t:[1,1,1]}),s('throat',{0:[1,1,1],t:[1,1,1]})]
        for sign,side in ((-1,'l'),(1,'r')):
            tracks += [r('leg_'+side,{0:[sign*(9 if moving else 0),0,0],t//2:[-sign*(9 if moving else 0),0,0],t:[sign*(9 if moving else 0),0,0]}),
                       r('arm_'+side,{0:Z,t//2:[1,0,sign],t:Z}),r('hand_'+side,{0:Z,t:Z}),r('rag_'+side,{0:Z,t//2:[5 if moving else 1,0,sign*4],t:Z})]
        tracks.append(r('rag_back',{0:[-5 if moving else 0,0,0],t//2:[-8 if moving else -1,0,3],t:[-5 if moving else 0,0,0]}))
        g.clip(name,t,tracks,True)
    regular('idle',70,False);regular('walk',36,True)
    # Author 30 tick original windup: conspicuous expansion, then backward head before release.
    g.clip('listen',30,[r('body',{0:Z,16:[3,0,0],25:[10,0,0],30:[15,0,0]}),
        r('head',{0:[7,0,0],15:[9,0,0],24:[22,0,0],30:[36,0,0]}),
        r('jaw',{0:[-4,0,0],20:[-9,0,0],27:[-21,0,0],30:[-28,0,0]}),
        s('chest',{0:[1,1,1],10:[1.1,1,1.14],20:[1.27,1.03,1.35],29:[1.38,1.07,1.48],30:[1.38,1.07,1.48]}),
        s('throat',{0:[1,1,1],20:[1.04,1.12,1.05],30:[1.12,1.24,1.15]}),
        r('arm_l',{0:Z,24:[6,0,-5],30:[14,0,-7]}),r('arm_r',{0:Z,24:[6,0,5],30:[14,0,7]}),
        r('hand_l',{0:Z,30:[12,0,0]}),r('hand_r',{0:Z,30:[12,0,0]}),r('rag_back',{0:Z,30:[-5,0,0]})])
    # Start exactly at full-air last pose; actual damage/ally event at tick0.
    g.clip('action',18,[r('body',{0:[15,0,0],4:[18,0,-2],9:[11,0,0],18:Z}),
        r('head',{0:[36,0,0],3:[45,0,0],8:[37,0,-3],18:[7,0,0]}),r('jaw',{0:[-28,0,0],4:[-40,0,0],9:[-23,0,0],18:[-4,0,0]}),
        s('chest',{0:[1.38,1.07,1.48],4:[1.19,1.02,1.2],9:[1.13,1,1.13],18:[1,1,1]}),s('throat',{0:[1.12,1.24,1.15],4:[1.1,1.3,1.12],18:[1,1,1]}),
        r('arm_l',{0:[14,0,-7],5:[22,0,-8],18:Z}),r('arm_r',{0:[14,0,7],5:[23,0,8],18:Z}),
        r('hand_l',{0:[12,0,0],5:[17,0,0],18:Z}),r('hand_r',{0:[12,0,0],5:[16,0,0],18:Z}),
        r('rag_back',{0:[-5,0,0],6:[-13,0,-4],18:Z})])
    g.clip('attack',13,[r('head',{0:[15,0,0],3:[30,0,0],13:[7,0,0]}),r('jaw',{0:[-20,0,0],4:[-33,0,0],13:[-4,0,0]}),
        r('arm_l',{0:[5,0,-4],4:[16,0,-10],13:Z}),r('body',{0:Z,4:[9,0,-3],13:Z})])
    g.clip('hurt',9,[r('body',{0:[5,0,0],2:[-8,0,-10],9:Z}),r('head',{0:[14,0,0],2:[-9,0,4],9:[7,0,0]}),
        r('jaw',{0:[-13,0,0],2:[-3,0,0],9:[-4,0,0]}),s('chest',{0:[1.20,1.02,1.24],2:[1.04,1,1.07],9:[1,1,1]}),
        s('throat',{0:[1,1.08,1],3:[1,1,1],9:[1,1,1]}),r('arm_l',{0:Z,2:[-15,0,13],9:Z}),r('arm_r',{0:Z,2:[-12,0,-14],9:Z})])
    g.clip('death',19,[r('root',{0:Z,8:[-8,0,-25],19:[0,0,-84]}),p('root',{0:Z,19:[0,3,0]}),
        r('body',{0:Z,7:[8,0,-7],19:[8,0,-8]}),r('head',{0:[7,0,0],10:[-13,0,3],19:[-23,0,8]}),r('jaw',{0:[-4,0,0],8:[-12,0,0],19:[-21,0,0]}),
        r('arm_l',{0:Z,9:[-20,0,-15],19:[-57,0,-20]}),r('arm_r',{0:Z,9:[15,0,22],19:[50,0,38]}),r('rag_back',{0:Z,12:[12,0,5],19:[16,0,-8]})])
    # Reset expansion for any transition / attack / death (except explicit windup).
    for name,c in g.clips.items():
        if name in ('listen','action','hurt','idle','walk'):continue
        for n in ('chest','throat'):
            c['bones'].setdefault(n,{})['scale']={'0.0':[1,1,1],str(c['animation_length']):[1,1,1]}
    settle=[0,.16,.31,.45,.59,.73,.87,1,1.13,1.26,1.38,1.50,1.60,1.70,1.79,1.86,1.92,1.98,4.25,6.49]
    g.clips['death']['bones']['root']['position']={str(i/20):[0,y,0] for i,y in enumerate(settle)}
    old=base.ASSET;base.ASSET=target
    try:g.save(3.1,2.6)
    finally:base.ASSET=old
    for idx in (1,2):
        im=g.skin.copy()
        for y in range(im.height):
            for x in range(im.width):
                r,c,b,a=im.getpixel((x,y))
                if a and 25<max(r,c,b)<150:
                    im.putpixel((x,y),(max(0,r+(4 if idx==1 else -5)),max(0,c+(5 if idx==1 else 7)),max(0,b+(0 if idx==1 else 4)),a))
        im.save(target/'textures/entity'/f'{ID}_variant_{idx}.png')
    return g
CUES={'hurt':(.24,'Revenant gasps','尖啸亡灵受击'),'death':(.71,'Hollow breath fades','空息消散'),'alert':(.14,'A hollow inhale','空腔吸气'),'action':(.86,'A tearing shriek','撕裂尖啸'),'inhale':(.14,'Breath gathers','吸气渐盛')}
def audio(target=ASSET):
    sr=24000
    for cue,(dur,*_) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');low=0.;mid=0.
        for i in range(int(sr*dur)):
            t=i/sr;q=t/dur;n=rng.uniform(-1,1);low=.93*low+.07*n;mid=.64*mid+.36*n
            env=math.sin(math.pi*q)**1.3
            if cue=='action':
                # Three overlapping shriek phrases, not one endless hiss.
                peaks=sum(math.exp(-((q-c)/w)**2) for c,w in ((.18,.10),(.44,.14),(.70,.16)))
                f=340+190*q+60*math.sin(math.tau*3*t);phase=math.tau*(f*t+9*math.sin(math.tau*7*t)/math.tau)
                val=peaks*(.37*math.sin(phase)+.19*math.sin(phase*2.14)+.14*math.sin(phase*3.11)+.42*(mid-low))
            elif cue in ('alert','inhale'):
                val=(mid-low)*(.68+.25*q)+.08*math.sin(math.tau*(105*t+57*t*t))
            else:val=.24*math.sin(math.tau*(180*t-40*t*t))+.45*(mid-low)
            out.append(max(-30000,min(30000,int(9000*env*val))))
        dest=target/'sounds/wild'/ID/f'{cue}.ogg';dest.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/'a.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,0,'NONE','not compressed'));f.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest)],check=True)
def fragments():
    en={};zh={};sounds={}
    for cue,(_,english,chinese) in CUES.items():
        ev=f'night.{ID}.{cue}';key='subtitles.riftstrata.'+ev
        en[key]=english;zh[key]=chinese;sounds[ev]={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/{ID}/{cue}','attenuation_distance':10}]}
    for n,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(n+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args();generate();fragments()
    if args.audio:audio()
