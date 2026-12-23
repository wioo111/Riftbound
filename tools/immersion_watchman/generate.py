"""#315 original empty hood, single broken lantern, tattered cloak and route motions."""
import argparse,array,json,math,random,subprocess,sys,tempfile,wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2];HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
ID='lampless_watchman';ASSET=ROOT/'src/main/resources/assets/riftstrata';Z=[0,0,0]
def generate(target=ASSET):
    (target/'textures/entity').mkdir(parents=True,exist_ok=True)
    g=base.Rig(ID,'40474c 746f6e 080a0c 675746 938372 30383d')
    j,b=g.joint,g.box
    j('root',[0,0,0]);j('body',[0,14,0],'root')
    b('body',[-3,13,-2],[6,13,4],0)
    b('body',[-3,13,-3],[6,2,1],3)
    j('head',[0,26,0],'body')
    # Genuine open hood shell: dark recessed back, rim and cap, no face/eyes/mouth.
    b('head',[-3,25,1],[6,7,2],2);b('head',[-3,25,3],[6,7,1],0)
    b('head',[-4,25,-3],[2,7,7],5,[0,0,-6]);b('head',[2,25,-3],[2,7,7],5,[0,0,6])
    b('head',[-4,31,-3],[8,2,7],0);b('head',[-2,33,-1],[4,1,4],5)
    b('head',[-3,25,-2],[6,1,3],5)
    # Slender long coat, open at the front and cloth attached above shoulders.
    j('cloak',[0,25,2],'body');b('cloak',[-4,13,2],[8,13,2],5)
    for side,sgn in [('l',1),('r',-1)]:
        x=sgn*3;n='cloak_'+side;j(n,[x,19,3],'cloak')
        b(n,[x-2,5,3],[4,14,2],0,[7,0,sgn*4])
        b(n,[x-2,.45,4],[2,6,1],5,[9,0,sgn*8])
        b(n,[x,1.45,4],[2,4,1],0,[7,0,sgn*4])
        arm='arm_'+side;j(arm,[sgn*4,25,0],'body')
        b(arm,[sgn*4-1,15,-2],[2,10,3],0,[0,0,sgn*4])
        hand='hand_'+side;j(hand,[sgn*4,15,-1],arm);b(hand,[sgn*4-1,12,-2],[2,3,3],1)
        leg='leg_'+side;j(leg,[sgn*2,14,0],'root')
        b(leg,[sgn*2-1,3,-1],[3,11,3],5);b(leg,[sgn*2-1,0,-2],[3,3,4],3)
    j('train',[0,7.2,4],'cloak');b('train',[-2,1.2,4],[4,6,2],5,[12,0,0]);b('train',[-2,1.2,6],[4,1,4],0)
    # Lamp handle and 3D hollow shell, intentionally missing one front upright
    # and a smashed roof corner. Dark base, no luminous center or emissive map.
    j('kit',[4,12,-1],'hand_l')
    b('kit',[3,10,-2],[1,3,1],3);b('kit',[5,10,-2],[1,3,1],3)
    b('kit',[3,12,-2],[3,1,1],3)
    b('kit',[2,8,-4],[6,2,5],4);b('kit',[3,9,-4],[4,1,4],3)
    b('kit',[2,3,-4],[6,1,5],3)
    b('kit',[2,4,-4],[1,4,1],4);b('kit',[7,4,0],[1,4,1],3)
    b('kit',[2,4,0],[1,4,1],3)
    b('kit',[4,4,-1],[2,1,2],2)
    j('lamp_ring',[5,10,-2],'kit');b('lamp_ring',[5,9,-3],[1,2,1],4)
    def r(n,f):return base.r(n,f)
    def p(n,f):return base.p(n,f)
    def cloth(t,amp):
        rows=[r('cloak',{0:Z,t//2:[amp,0,0],t:Z}),r('cloak_l',{0:Z,t//3:[amp,0,3],2*t//3:[-amp*.5,0,-2],t:Z}),
            r('cloak_r',{0:Z,t//3:[amp*.5,0,-3],2*t//3:[-amp,0,2],t:Z}),r('train',{0:Z,t//3:[amp*1.6,0,5],2*t//3:[-amp*.4,0,-3],t:Z}),
            r('lamp_ring',{0:Z,t//2:[amp,0,3],t:Z})]
        return rows
    g.clip('idle',80,[r('body',{0:Z,40:[1,0,0],80:Z}),r('head',{0:Z,40:[1,3,0],80:Z}),r('arm_l',{0:Z,80:Z}),r('arm_r',{0:Z,80:Z}),r('kit',{0:Z,40:[1,0,1],80:Z}),*cloth(80,1)],True)
    g.clip('walk',38,[r('leg_l',{0:[18,0,0],19:[-12,0,0],38:[18,0,0]}),r('leg_r',{0:[-15,0,0],19:[17,0,0],38:[-15,0,0]}),
        r('body',{0:[1,0,-2],19:[2,0,2],38:[1,0,-2]}),r('arm_l',{0:[4,0,0],19:[-6,0,0],38:[4,0,0]}),
        r('arm_r',{0:[-10,0,0],19:[12,0,0],38:[-10,0,0]}),r('kit',{0:[-5,0,2],9:[9,0,-3],24:[-12,0,4],38:[-5,0,2]}),*cloth(38,6)],True)
    # True raised and supported lamp, kit counter-rotates so it hangs, not welded sideways.
    g.clip('raise_lamp',14,[r('arm_l',{0:Z,6:[44,0,-9],14:[94,0,-6]}),r('kit',{0:Z,6:[-38,0,8],14:[-94,0,6]}),
        r('arm_r',{0:Z,9:[28,0,13],14:[38,0,12]}),r('head',{0:Z,14:[-4,0,0]}),r('body',{0:Z,14:[-2,0,-1]}),*cloth(14,3)])
    g.clip('wait_lamp',58,[r('arm_l',{0:[94,0,-6],12:[96,0,-5],34:[93,0,-7],58:[94,0,-6]}),r('kit',{0:[-94,0,6],12:[-96,0,5],34:[-93,0,7],58:[-94,0,6]}),
        r('arm_r',{0:[38,0,12],7:[85,0,38],12:[37,0,12],30:[32,0,11],58:[38,0,12]}),r('head',{0:[-4,0,0],29:[1,0,2],58:[-4,0,0]}),r('body',{0:[-2,0,-1],29:[-1,0,0],58:[-2,0,-1]}),*cloth(58,1)],True)
    g.clip('lower_lamp',14,[r('arm_l',{0:[94,0,-6],6:[49,0,-4],14:Z}),r('kit',{0:[-94,0,6],8:[-35,0,7],14:Z}),
        r('arm_r',{0:[38,0,12],8:[15,0,4],14:Z}),r('head',{0:[-4,0,0],8:[9,0,0],14:Z}),r('body',{0:[-2,0,-1],8:[3,0,0],14:Z}),*cloth(14,4)])
    g.clip('yield',40,[r('body',{0:Z,20:[1,0,-2],40:Z}),r('head',{0:[0,-9,0],20:[0,10,0],40:[0,-9,0]}),r('arm_l',{0:[5,0,0],40:[5,0,0]}),
        r('kit',{0:[-5,0,0],20:[-5,0,2],40:[-5,0,0]}),*cloth(40,1)],True)
    g.clip('listen',13,[r('head',{0:Z,4:[-12,16,4],9:[-8,8,0],13:Z}),r('arm_l',{0:Z,4:[13,-8,0],13:Z}),r('kit',{0:Z,5:[-9,0,5],13:Z})])
    g.clip('attack',16,[r('arm_r',{0:Z,5:[-49,0,14],8:[-28,0,-12],16:Z}),r('body',{0:Z,5:[-10,15,0],8:[13,-19,0],16:Z}),r('kit',{0:Z,8:[12,0,-7],16:Z})])
    g.clip('action',19,[r('arm_r',{0:Z,8:[-78,0,15],12:[-30,0,0],19:Z}),r('body',{0:Z,8:[-8,17,0],19:Z}),r('kit',{0:Z,9:[14,0,5],19:Z})])
    g.clip('hurt',9,[r('body',{0:Z,2:[-13,8,10],9:Z}),r('kit',{0:Z,3:[-19,0,8],9:Z}),r('cloak',{0:Z,3:[9,0,0],9:Z})])
    g.clip('death',19,[r('root',{0:Z,6:[10,0,10],19:[0,0,84]}),p('root',{0:Z,19:[0,6,0]}),
        r('arm_l',{0:Z,9:[-23,0,12],19:[-51,0,23]}),r('kit',{0:Z,9:[17,0,-19],19:[35,0,-27]}),r('cloak',{0:Z,11:[-7,0,8],19:[-14,0,16]})])
    # Avoid any raised light lingering in a transition to hurt / ordinary idles.
    for name,c in g.clips.items():
        for bone in ('arm_l','arm_r','kit'):
            if bone not in c['bones']:c['bones'][bone]={'rotation':{'0.0':Z,str(c['animation_length']):Z}}
    old=base.ASSET;base.ASSET=target
    try:g.save(3.1,3.0)
    finally:base.ASSET=old
    for idx in (1,2):
        im=g.skin.copy()
        for y in range(im.height):
            for x in range(im.width):
                r,c,b,a=im.getpixel((x,y))
                if a and 28<max(r,c,b)<150:
                    v=(5 if idx==1 else -6)
                    if r>c and c>b: # worn copper/iron casing, discolor only
                        im.putpixel((x,y),(max(0,r+v),max(0,c+(7 if idx==1 else -2)),max(0,b+v),a))
                    else:im.putpixel((x,y),(max(0,r+v),max(0,c+v),max(0,b+(3 if idx==1 else -2)),a))
        # Actual wear variation: one optional frame rail and one tiny hem flap are
        # transparent in each stable variant; solid authoritative entity size stays.
        for bone,ci in [('kit',7 if idx==1 else 8),('cloak_l' if idx==1 else 'cloak_r',2)]:
            cube=g.bones[bone]['cubes'][ci];u,v=cube['uv'];w,h,d=cube['size']
            for yy in range(v,v+h+d):
                for xx in range(u,u+2*(w+d)):im.putpixel((xx,yy),(0,0,0,0))
        im.save(target/'textures/entity'/f'{ID}_variant_{idx}.png')
    return g
CUES={'hurt':(.24,'Watchman recoils','巡夜人受击'),'death':(.64,'Lantern falls still','残灯坠落'),'alert':(.34,'Watchman pauses','巡夜人驻足'),'action':(.31,'Empty lantern swings','空灯晃响'),'clink':(.37,'Empty lantern clinks','残灯轻碰'),'failure':(.55,'Flint scrapes; no flame','打火未燃')}
def audio(target=ASSET):
    sr=24000
    for cue,(dur,*_) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');low=0.;mid=0.
        for i in range(int(sr*dur)):
            t=i/sr;q=t/dur;n=rng.uniform(-1,1);low=.92*low+.08*n;mid=.63*mid+.37*n
            if cue in ('clink','action'):
                val=sum(math.exp(-max(0,t-start)*29)*math.sin(math.tau*f*(t-start)) for start,f in ((.02,440),(.12,730),(.21,1061)) if t>=start)*.16
            elif cue=='failure':
                bursts=sum(math.exp(-((q-c)/.08)**2) for c in (.14,.38,.67));val=.9*bursts*(mid-low)+.07*bursts*math.sin(math.tau*650*t)
            else:val=(.19*math.sin(math.tau*(160*t-24*t*t))+.27*(mid-low))*math.sin(math.pi*q)
            out.append(max(-30000,min(30000,int(8000*val))))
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
    for n,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(n+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args();generate();fragments()
    if args.audio:audio()
