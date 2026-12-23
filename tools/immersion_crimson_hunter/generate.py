"""#321 authored original bone-plated mantid hunter, compact actual scythe pounce and local audio."""
import argparse,array,json,math,random,subprocess,sys,tempfile,wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2];HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
ID='crimson_hunter';ASSET=ROOT/'src/main/resources/assets/riftstrata';Z=[0,0,0]
def generate(target=ASSET):
    (target/'textures/entity').mkdir(parents=True,exist_ok=True)
    # Dark parasitic tissue / dusty exposed ivory / deep seam / blood muscle / blood-orange / worn bone.
    g=base.Rig(ID,'6a282c b59888 351c22 874047 9d3439 806c62')
    j,b=g.joint,g.box
    j('root',[0,0,0]);j('body',[0,7,0],'root')
    b('body',[-3,5,-1],[6,5,7],0)
    b('body',[-2,7,4],[4,3,3],3)
    j('chest',[0,9,-3],'body');b('chest',[-3,7,-5],[6,5,5],3)
    # Tall paired shoulder plates, asymmetrically chipped edges and one narrow dorsal keel.
    for s,side in [(-1,'port'),(1,'starboard')]:
        n='shoulder_'+side;j(n,[s*3,11,-3],'chest')
        b(n,[s*3-1,9,-5],[3,5,5],1,[0,0,-s*12])
        b(n,[s*4-1,10,-4],[2,3,3],5,[0,0,s*8])
    j('keel',[0,10,1],'body');b('keel',[-1,10,-1],[2,2,5],5)
    j('head',[0,8,-5],'body')
    b('head',[-3,5,-8],[6,3,5],0)
    b('head',[-2,7,-8],[4,2,4],1,[12,0,0])
    b('head',[-3,5,-9],[2,2,2],5);b('head',[1,5,-9],[2,2,2],5)
    b('head',[-2,6,-9],[1,1,1],4);b('head',[1,6,-9],[1,1,1],4)
    j('jaw',[0,5,-6],'head');b('jaw',[-2,3,-9],[4,2,3],2);b('jaw',[-2,4,-10],[1,2,2],1);b('jaw',[1,4,-10],[1,2,2],1)
    # Short forked parasitic tail-spur (no canine tail silhouette).
    j('tail',[0,8,6],'body');b('tail',[-2,6,5],[4,3,3],0)
    j('tail_tip',[0,8,8],'tail');b('tail_tip',[-2,7,7],[1,2,3],5,[0,16,0]);b('tail_tip',[1,7,7],[1,2,3],1,[0,-16,0])
    for s,side in [(-1,'port'),(1,'starboard')]:
        x=s*5;n=f'{side}_front'
        j(n,[x,10,-3],'chest');b(n,[x-1,5,-5],[3,5,4],3,[21,0,s*9])
        h=f'{side}_forepaw';j(h,[x,6,-5],n);b(h,[x-1,3,-8],[3,4,4],5,[18,0,0])
        # Two real articulated sickles; inner concave bight, open silhouette.
        claw=f'{side}_sickle';j(claw,[x,5,-8],h)
        b(claw,[x-1,3,-10],[2,3,4],1,[10,0,-s*5])
        b(claw,[x+s*.8-1,2,-12],[2,2,3],1,[5,s*17,0])
        b(claw,[x-s-1,2,-14],[1,2,3],5,[0,s*37,s*9])
        b(claw,[x+(1 if s==1 else -2),3,-11],[2,2,4],1,[0,s*15,0])
        b(claw,[x+(1 if s==1 else -2),2,-14],[1,2,2],5,[0,s*30,0])
        j(f'{side}_thigh',[s*3,8,4],'body')
        b(f'{side}_thigh',[s*3-1,4,3],[3,5,5],3,[-25,0,s*8])
        j(f'{side}_hock',[s*3,4,6],f'{side}_thigh')
        b(f'{side}_hock',[s*3-1,1,5],[2,4,3],0,[24,0,0])
        b(f'{side}_hock',[s*3-1,.3,3],[3,2,4],5)
        b(f'{side}_hock',[s*3,.3,2],[1,1,2],1)
    def r(n,f):return base.r(n,f)
    def p(n,f):return base.p(n,f)
    def clip(name,t,tracks,loop=False):g.clip(ID+'.'+name,t,tracks,loop)
    # Two leg pairs with the long scythes carried open at rest; actual entity footprint stays ground.
    def gait(name,t,stalk,moving):
        low=-1.7 if stalk else 0
        tr=[p('body',{0:[0,low,0],t//2:[0,low+(.25 if moving else .06),0],t:[0,low,0]}),
            r('body',{0:[7 if stalk else 0,0,0],t:[7 if stalk else 0,0,0]}),r('head',{0:[-6 if stalk else 0,0,0],t:[-6 if stalk else 0,0,0]}),
            r('tail',{0:Z,t//2:[1,3,0],t:Z}),r('tail_tip',{0:Z,t//2:[2,-4,0],t:Z})]
        for s,side in [(-1,'port'),(1,'starboard')]:
            a=7*s if moving else 0
            tr += [r(side+'_front',{0:[a+8*(1 if stalk else 0),0,s*4],t//2:[-a+8*(1 if stalk else 0),0,s*4],t:[a+8*(1 if stalk else 0),0,s*4]}),
                   r(side+'_forepaw',{0:[-a,-s*4,0],t//2:[a,-s*4,0],t:[-a,-s*4,0]}),
                   r(side+'_sickle',{0:[0,s*8,0],t//2:[2,s*10,0],t:[0,s*8,0]}),
                   r(side+'_thigh',{0:[-a-12*(1 if stalk else 0),0,0],t//2:[a-12*(1 if stalk else 0),0,0],t:[-a-12*(1 if stalk else 0),0,0]}),
                   r(side+'_hock',{0:[a+18*(1 if stalk else 0),0,0],t//2:[-a+18*(1 if stalk else 0),0,0],t:[a+18*(1 if stalk else 0),0,0]}),p(side+'_hock',{0:[0,2.6 if stalk else 0,0],t:[0,2.6 if stalk else 0,0]}),
                   r('shoulder_'+side,{0:Z,t//2:[1,0,s*2],t:Z})]
        clip(name,t,tr,True)
    gait('idle',30,False,False);gait('move',14,False,True);gait('stalk',20,True,True);gait('stalk_idle',40,True,False)
    # Actual warning remains 13 ticks. Ground-bunched joints and fore-scissors
    # hinge backward while the sound scrapes; launch opens both scythes.
    warn=[p('body',{0:[0,-1.7,0],6:[0,-2.2,0],13:[0,-2.5,.45]}),
          r('body',{0:[7,0,0],6:[11,0,0],13:[13,0,0]}),r('head',{0:[-6,0,0],13:[-12,0,0]}),
          r('tail',{0:Z,13:[-12,0,0]}),r('jaw',{0:Z,13:[-11,0,0]})]
    launch=[p('body',{0:[0,-2.5,.45],2:[0,.5,-.3],5:[0,0,0]}),
            r('body',{0:[13,0,0],2:[-7,0,0],5:[2,0,0]}),r('head',{0:[-12,0,0],2:[4,0,0],5:Z}),
            r('tail',{0:[-12,0,0],2:[16,0,0],5:[4,0,0]}),r('jaw',{0:[-11,0,0],2:[-21,0,0],5:[-5,0,0]})]
    back=[p('body',{0:Z,5:[0,-1.4,.3],11:Z}),r('body',{0:[2,0,0],5:[9,0,0],11:Z}),
          r('head',{0:Z,5:[-2,0,0],11:Z}),r('tail',{0:[4,0,0],5:[-7,0,0],11:Z}),r('jaw',{0:[-5,0,0],11:Z})]
    for s,side in [(-1,'port'),(1,'starboard')]:
        poses={f'{side}_front':([8,0,s*4],[18,0,s*19],[-24,0,s*24],[4,0,s*8]),
               f'{side}_forepaw':([0,-s*4,0],[23,0,-s*14],[-18,0,s*12],[0,0,0]),
               f'{side}_sickle':([0,s*8,0],[16,-s*16,0],[-14,s*32,0],[2,s*12,0]),
               f'{side}_thigh':([-12,0,0],[-35,0,s*4],[22,0,0],[4,0,0]),
               f'{side}_hock':([18,0,0],[58,0,0],[-24,0,0],[6,0,0]),
               'shoulder_'+side:(Z,[5,0,s*8],[-6,0,-s*4],Z)}
        for bone,(a,b,c,d) in poses.items():
            warn.append(r(bone,{0:a,7:[round((x+y)/2,3) for x,y in zip(a,b)],13:b}))
            launch.append(r(bone,{0:b,2:c,5:d}))
            back.append(r(bone,{0:d,5:b,11:Z}))
        warn.extend([p(side+'_hock',{0:[0,2.6,0],7:[0,3.1,0],13:[0,3.2,0]}),p(side+'_forepaw',{0:Z,13:[0,1.2,0]})])
        launch.extend([p(side+'_hock',{0:[0,3.2,0],2:[0,1.4,0],5:Z}),p(side+'_forepaw',{0:[0,1.2,0],2:[0,2.7,0],5:Z})])
        back.extend([p(side+'_hock',{0:Z,5:[0,1.4,0],11:Z}),p(side+'_forepaw',{0:Z,5:[0,1.2,0],11:Z})])
    warn.append(p('root',{0:Z,13:Z}));launch.append(p('root',{0:Z,2:[0,1.5,0],3:[0,1.5,0],4:[0,.6,0],5:[0,.20,0]}));back.append(p('root',{0:[0,.20,0],1:[0,.13,0],3:Z,11:Z}));clip('warning',13,warn);clip('pounce',5,launch);clip('retreat',11,back)
    clip('hurt',8,[r('body',{0:Z,2:[-7,0,7],8:Z}),r('head',{0:Z,2:[-8,0,-6],8:Z}),r('port_sickle',{0:Z,3:[6,-17,0],8:Z})])
    clip('death',20,[r('root',{0:Z,8:[0,0,-30],20:[0,0,-88]}),p('root',{0:Z,20:[0,4,0]}),
        r('body',{0:Z,11:[4,0,8],20:[3,0,12]}),r('port_front',{0:Z,12:[19,0,-32],20:[25,0,-42]}),
        r('starboard_front',{0:Z,12:[14,0,29],20:[20,0,41]}),r('tail_tip',{0:Z,20:[15,0,0]})])
    for name,c in g.clips.items():
        if 'position' not in c.get('bones',{}).get('body',{}):
            c['bones'].setdefault('body',{})['position']={'0.0':Z,str(c['animation_length']):Z}
        for side in ('port','starboard'):
            for n in ('hock','forepaw'):
                c['bones'].setdefault(side+'_'+n,{}).setdefault('position',{'0.0':Z,str(c['animation_length']):Z})
        if 'position' not in c.get('bones',{}).get('root',{}):
            c['bones'].setdefault('root',{})['position']={'0.0':Z,str(c['animation_length']):Z}
    settle=[0,.10,.42,.75,1.09,1.44,1.79,2.14,2.50,2.95,3.40,3.83,4.21,4.57,4.91,5.66,6.56,7.45,8.32,9.17,9.99]
    g.clips[ID+'.death']['bones']['root']['position']={str(i/20):[0,y,0] for i,y in enumerate(settle)}
    old=base.ASSET;base.ASSET=target
    try:g.save(1.8,2.7)
    finally:base.ASSET=old
    for idx in (1,2):
        im=g.skin.copy()
        for y in range(im.height):
            for x in range(im.width):
                r,c,b,a=im.getpixel((x,y))
                if a and r>c*1.2 and r>b*1.1:
                    im.putpixel((x,y),(max(0,r-(5 if idx==1 else 13)),max(0,c+(7 if idx==1 else -2)),max(0,b+(4 if idx==1 else 5)),a))
        im.save(target/'textures/entity'/f'{ID}_variant_{idx}.png')
    return g
CUES={'scrape':(.53,'Scythes scrape','双镰刮响'),'push':(.18,'Hunter springs','猎手蹬地'),'recover':(.34,'Scythes retract','双镰收回'),'hurt':(.24,'Hunter recoils','猎手受击'),'death':(.64,'Hunter collapses','猎手倒毙'),'step':(.18,'Claws tap stone','骨爪轻叩')}
def audio(target=ASSET):
    sr=24000
    for cue,(dur,*_) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');lo=0.;mid=0.
        for i in range(int(sr*dur)):
            t=i/sr;q=t/dur;n=rng.uniform(-1,1);lo=.92*lo+.08*n;mid=.62*mid+.38*n
            env=math.sin(math.pi*q)**1.8
            if cue=='scrape':val=(mid-lo)*(.55+.4*q)+.17*math.sin(math.tau*(390*t+150*t*t))*(.4+.6*q)
            elif cue=='push':val=.45*math.sin(math.tau*(107*t-65*t*t))+.34*(mid-lo)
            elif cue=='step':val=.30*math.sin(math.tau*220*t)+.35*(mid-lo)
            else:val=.22*math.sin(math.tau*(160*t-30*t*t))+.42*(mid-lo)
            out.append(max(-30000,min(30000,int(8500*env*val))))
        dest=target/'sounds/wild'/ID/f'{cue}.ogg';dest.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/'clip.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,0,'NONE','not compressed'));f.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest)],check=True)
def fragments():
    en={};zh={};sounds={}
    for cue,(_,english,chinese) in CUES.items():
        ev=f'crimson_hunter.{cue}';key='subtitles.riftstrata.'+ev
        en[key]=english;zh[key]=chinese;sounds[ev]={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/{ID}/{cue}','attenuation_distance':12}]}
    for n,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(n+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args();generate();fragments()
    if args.audio:audio()
