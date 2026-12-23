"""#326 independent long-bodied dark shark, articulated jaw, gills and original low-frequency audio."""
import argparse,array,json,math,random,subprocess,sys,tempfile,wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2];HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
ID='abyss_stalker';ASSET=ROOT/'src/main/resources/assets/riftstrata';Z=[0,0,0]
def generate(target=ASSET):
    (target/'textures/entity').mkdir(parents=True,exist_ok=True)
    old_n=base.N;base.N=160
    try:return _generate(target)
    finally:base.N=old_n
def _generate(target):
    # Nearly black dorsal, chalk belly, seam, slate flank, muted blue-green photophores, worn ivory, cloudy eyes.
    g=base.Rig(ID,'13191f b0b9b6 080d12 303a43 67a69d c5c4b3 a8b9b9')
    j,b=g.joint,g.box
    j('root',[0,0,0]);j('trunk',[0,6,0],'root')
    b('trunk',[-3,4,-7],[6,5,14],3)
    b('trunk',[-3,3,-7],[6,2,14],1)
    b('trunk',[-3,8,-6],[6,3,12],0)
    b('trunk',[-4,5,-5],[1,3,10],3);b('trunk',[3,5,-5],[1,3,10],3)
    b('trunk',[-2,9,-4],[4,2,9],0)
    # Long taper; slim silhouette rather than barrel-shaped whale.
    j('head',[0,6,-6],'trunk');b('head',[-3,5,-12],[6,4,7],3)
    b('head',[-3,7,-12],[6,2,6],0);b('head',[-2,7,-15],[4,2,4],0)
    b('head',[-2,5,-15],[4,2,4],3)
    b('head',[-2,4,-12],[4,2,5],2)
    # Small cloudy eyes. They are not emissive.
    b('head',[-4,7,-12],[1,1,1],6);b('head',[3,7,-12],[1,1,1],6)
    j('jaw',[0,5,-8],'head')
    b('jaw',[-3,3,-14],[6,2,7],1)
    b('jaw',[-2,3,-17],[4,2,4],1)
    b('jaw',[-2,5,-16],[4,1,5],2)
    # Irregular exposed teeth at both sides, asymmetric lengths, mouth genuinely opens.
    for side,sgn in [('l',-1),('r',1)]:
        for i,(z,h) in enumerate([(-15,2),(-13,3),(-12,1),(-10,2)] if sgn==-1 else [(-16,1),(-14,3),(-12,2),(-11,1)]):
            x=sgn*2
            b('jaw',[x-1 if sgn==-1 else x,5,z],[1,h,1],5,[0,0,-sgn*6])
        for z,h in [(-14,2),(-11,1),(-9,2)]:
            b('head',[sgn*3-1 if sgn==-1 else sgn*2,4,z],[1,h,1],5,[0,0,sgn*5])
        # Three separate gill slits moving only a few degrees each.
        for i,z in enumerate((-7,-5,-3)):
            name=f'gill_{side}_{i}';x=sgn*3;j(name,[x,7,z],'head' if i==0 else 'trunk')
            b(name,[x-1 if sgn==-1 else x,5,z],[1,3,1],2,[0,sgn*4,0])
        w=f'feeler_{side}';j(w,[sgn*2,6,-14],'head')
        b(w,[sgn*2-1,5,-17],[1,1,3],3,[0,sgn*9,0])
        j(w+'_tip',[sgn*2,5,-17],w);b(w+'_tip',[sgn*2-1,5,-19],[1,1,2],5,[8,sgn*12,0])
    j('tail',[0,6,6],'trunk');b('tail',[-2,4,6],[4,4,7],3)
    b('tail',[-2,4,6],[4,1,7],1);b('tail',[-2,7,6],[4,1,6],0)
    j('peduncle',[0,6,12],'tail');b('peduncle',[-1,5,11],[2,2,5],3)
    j('fluke',[0,6,15],'peduncle')
    # Asymmetric upright heterocercal tail, broken rear edge; not whale horizontal fluke.
    b('fluke',[-1,6,15],[2,4,3],0,[15,0,0]);b('fluke',[-1,9,16],[2,4,3],3,[18,0,0])
    b('fluke',[-1,3,15],[2,3,2],0,[-12,0,0]);b('fluke',[-1,2,16],[2,2,2],3,[-17,0,0])
    j('dorsal',[0,10,0],'trunk');b('dorsal',[-1,10,-2],[2,5,4],0,[22,0,0])
    b('dorsal',[-1,13,0],[2,2,2],0,[22,0,0])
    b('dorsal',[-1,11,1.5],[2,2,1],3,[15,0,0]) # rear edge notch
    for side,sgn in [('l',-1),('r',1)]:
        n='fin_'+side;j(n,[sgn*3,5,-2],'trunk')
        b(n,[sgn*3-5 if sgn==-1 else sgn*3,4,-2],[5,1,4],0,[0,sgn*17,sgn*9])
        j(n+'_tip',[sgn*7,5,0],n)
        b(n+'_tip',[sgn*7-3 if sgn==-1 else sgn*7,4,0],[3,1,2],3,[0,sgn*23,sgn*6])
    # Sparse two actual rows of micro-photophores. Dot UV is independently isolated.
    glow=[]
    for side,sgn in [('l',-1),('r',1)]:
        for i,(x,z,body) in enumerate([(4,-4,'trunk'),(4,-1,'trunk'),(4,3,'trunk'),(3,6,'tail'),(2,10,'tail')]):
            n=f'photophore_{side}_{i}';j(n,[sgn*x,6,z],body)
            b(n,[sgn*x-1 if sgn==-1 else sgn*x,6,z],[1,1,1],4)
            glow.append((side,i,g.bones[n]['cubes'][-1]))
    def r(n,f):return base.r(n,f)
    def p(n,f):return base.p(n,f)
    def gills(t,amplitude):
        rows=[]
        for side,sgn in [('l',-1),('r',1)]:
            for i in range(3):rows.append(r(f'gill_{side}_{i}',{0:Z,t//2:[0,sgn*(amplitude+i),0],t:Z}))
            rows.extend([r('feeler_'+side,{0:Z,t//3:[3,sgn*5,0],2*t//3:[-3,-sgn*3,0],t:Z}),
                         r('feeler_'+side+'_tip',{0:Z,t//3:[-5,sgn*7,0],2*t//3:[4,-sgn*4,0],t:Z})])
        return rows
    def loop(name,t,amp,roll):
        g.clip(name,t,[r('trunk',{0:Z,t//2:[0,0,roll],t:Z}),r('head',{0:Z,t//2:[1,-2,0],t:Z}),r('jaw',{0:[-5,0,0],t//2:[-6,0,0],t:[-5,0,0]}),
            r('tail',{0:[0,-amp,0],t//2:[0,amp,0],t:[0,-amp,0]}),
            r('peduncle',{0:[0,-amp/2,0],t//3:[0,amp,0],2*t//3:[0,-amp/2,0],t:[0,-amp/2,0]}),
            r('fluke',{0:[0,-amp,0],t//3:[0,amp*1.45,0],2*t//3:[0,-amp,0],t:[0,-amp,0]}),
            r('fin_l',{0:[0,0,6],t//2:[3,0,11],t:[0,0,6]}),r('fin_r',{0:[0,0,-6],t//2:[-3,0,-11],t:[0,0,-6]}),*gills(t,4)],True)
    loop('swim',28,10,1);loop('circle',22,14,8)
    warning=[r('trunk',{0:Z,10:[0,0,4],18:[0,0,0]}),r('head',{0:Z,12:[-3,0,0],18:[-5,0,0]}),
        p('head',{0:Z,12:[0,0,.5],18:[0,0,1]}),r('jaw',{0:[-5,0,0],12:[-11,0,0],18:[-16,0,0]}),
        p('jaw',{0:Z,18:[0,0,.5]}),r('tail',{0:Z,12:[0,-9,0],18:[0,-17,0]}),r('peduncle',{0:Z,18:[0,-8,0]}),r('fluke',{0:Z,18:[0,-11,0]})]
    rush=[r('trunk',{0:Z,4:[1,0,0],10:Z}),r('head',{0:[-5,0,0],3:[2,0,0],10:Z}),
        p('head',{0:[0,0,1],3:[0,0,-1.3],10:Z}),r('jaw',{0:[-16,0,0],3:[-29,0,0],7:[-12,0,0],10:[-4,0,0]}),
        p('jaw',{0:[0,0,.5],3:[0,0,-1.8],10:Z}),r('tail',{0:[0,-17,0],3:[0,20,0],7:[0,-18,0],10:[0,7,0]}),
        r('peduncle',{0:[0,-8,0],4:[0,16,0],10:Z}),r('fluke',{0:[0,-11,0],4:[0,25,0],10:[0,12,0]})]
    recover=[r('trunk',{0:Z,8:[0,0,13],22:Z}),r('head',{0:Z,7:[0,-8,0],22:Z}),r('jaw',{0:[-4,0,0],7:[-2,0,0],22:[-5,0,0]}),
        r('tail',{0:[0,7,0],6:[0,25,0],13:[0,-20,0],22:Z}),r('peduncle',{0:Z,8:[0,22,0],14:[0,-14,0],22:Z}),
        r('fluke',{0:[0,12,0],8:[0,32,0],15:[0,-22,0],22:Z})]
    g.clip('warning',18,warning+gills(18,7));g.clip('rush',10,rush+gills(10,10));g.clip('recover',22,recover+gills(22,4))
    g.clip('hurt',10,[r('trunk',{0:Z,3:[-5,0,10],10:Z}),r('head',{0:Z,3:[0,9,-5],10:Z}),r('jaw',{0:[-5,0,0],3:[-15,0,0],10:[-5,0,0]}),r('tail',{0:Z,3:[0,-19,0],10:Z})])
    g.clip('death',18,[r('root',{0:Z,8:[0,0,39],18:[0,0,88]}),p('root',{0:Z,18:[0,-2,0]}),
        r('jaw',{0:[-5,0,0],10:[-18,0,0],18:[-22,0,0]}),r('tail',{0:Z,6:[0,15,0],18:[0,-12,0]}),r('fluke',{0:Z,18:[0,-16,0]})])
    for name,c in g.clips.items():
        for n in ('head','jaw'):
            c['bones'].setdefault(n,{}).setdefault('position',{'0.0':Z,str(c['animation_length']):Z})
    old=base.ASSET;base.ASSET=target
    try:g.save(2.2,3.6)
    finally:base.ASSET=old
    def mask_pixel(rect,mask,skin,hide):
        u,v=rect['uv'];w,h,d=rect['size']
        for yy in range(v,v+h+d):
            for xx in range(u,u+2*(w+d)):
                if hide:skin.putpixel((xx,yy),(0,0,0,0))
                elif skin.getpixel((xx,yy))[3]:mask.putpixel((xx,yy),skin.getpixel((xx,yy)))
    for idx in range(3):
        skin=g.skin.copy();mask=Image.new('RGBA',skin.size)
        for y in range(skin.height):
            for x in range(skin.width):
                r,c,b,a=skin.getpixel((x,y))
                if idx and a and max(r,c,b)<90:
                    skin.putpixel((x,y),(max(0,r+(idx-1)*3),max(0,c+idx*2),max(0,b+idx*3),a))
        for side,i,rect in glow:mask_pixel(rect,mask,skin,i==(1 if idx==1 else 3) and idx!=0 and side==('l' if idx==1 else 'r'))
        name=ID if idx==0 else ID+f'_variant_{idx}'
        skin.save(target/'textures/entity'/f'{name}.png');mask.save(target/'textures/entity'/f'{name}_glowmask.png')
    return g
CUES={'rumble':(.73,'Abyssal current rumbles','深水低鸣'),'rush':(.44,'Water breaks around the shark','潜鲨破水'),'bite':(.22,'Jaws crack shut','鲨颚咬合'),'turn':(.43,'Tail sweeps water','尾鳍扫水'),'hurt':(.24,'Shark recoils','潜鲨受击'),'death':(.70,'Abyssal shark sinks','潜鲨沉落')}
def audio(target=ASSET):
    sr=24000
    for cue,(dur,*_) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');lo=0.;mid=0.
        for i in range(int(sr*dur)):
            t=i/sr;q=t/dur;n=rng.uniform(-1,1);lo=.94*lo+.06*n;mid=.70*mid+.30*n
            env=math.sin(math.pi*q)**1.7
            if cue in ('rumble','rush','turn'):
                freq=59 if cue=='rumble' else 95 if cue=='rush' else 72
                val=.43*math.sin(math.tau*(freq*t-12*t*t))+.15*math.sin(math.tau*freq*1.7*t)+.6*lo+.22*(mid-lo)
            elif cue=='bite':
                val=(.55*(mid-lo)+.26*math.sin(math.tau*190*t))*math.exp(-q*3)
            else:val=.25*math.sin(math.tau*(110*t-23*t*t))+.41*(mid-lo)
            out.append(max(-30000,min(30000,int(7700*env*val))))
        dest=target/'sounds/wild'/ID/f'{cue}.ogg';dest.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/'clip.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,0,'NONE','not compressed'));f.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest)],check=True)
def fragments():
    en={};zh={};sounds={}
    for cue,(_,english,chinese) in CUES.items():
        ev=f'abyss_stalker.{cue}';key='subtitles.riftstrata.'+ev
        en[key]=english;zh[key]=chinese;sounds[ev]={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/{ID}/{cue}','attenuation_distance':12}]}
    for n,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(n+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args();generate();fragments()
    if args.audio:audio()
