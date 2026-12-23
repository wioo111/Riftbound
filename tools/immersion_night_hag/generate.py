"""#298 standalone authored geometry, keyframes, original sound and locale fragments."""
import argparse,array,json,math,random,subprocess,sys,tempfile,wave
from pathlib import Path
from PIL import Image
ROOT=Path(__file__).resolve().parents[2];HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(ROOT/'tools'))
import wildlife_assets as base
import long_night_creatures as prior
ID='night_hag';ASSET=ROOT/'src/main/resources/assets/riftstrata';Z=[0,0,0]
def baseline():
    with tempfile.TemporaryDirectory() as t:
        t=Path(t)
        for sub in ('geo','animations','textures/entity'):(t/sub).mkdir(parents=True)
        old=base.ASSET;base.ASSET=t
        try:prior.rig_for(ID,prior.MODELS[ID][2],29,28)
        finally:base.ASSET=old
        return json.loads((t/f'animations/{ID}.animation.json').read_text())['animations']
def generate(target=ASSET):
    (target/'textures/entity').mkdir(parents=True,exist_ok=True)
    g=base.Rig(ID,'504a4e 8a817e 292425 6e5032 c3b7aa a49687 4a3c37')
    j,b=g.joint,g.box
    # Rounded stacked shoulder and hump geometry, low unsupported head, stretched limbs.
    j('root',[0,0,0]);j('body',[0,13,1],'root')
    b('body',[-3,12,-2],[6,10,6],0)
    b('body',[-4,19,0],[8,6,8],0,[9,0,0])
    b('body',[-3,24,2],[6,4,5],6,[12,0,0])
    b('body',[-2,12,-3],[4,8,2],2)
    j('head',[0,20,-4],'body');b('head',[-3,15,-7],[6,6,5],1,[18,0,0])
    b('head',[-1,16,-9],[2,3,3],1,[18,0,0])
    b('head',[-2,18,-8],[1,1,1],2);b('head',[1,18,-8],[1,1,1],2)
    # Sparse hair, each thin irregular strand, over cheek rather than flat old hat.
    for i,(x,z,h,angle) in enumerate([(-3,-5,8,12),(-1,-7,8,7),(1,-7,9,-5),(3,-4,7,-9),(-3,-2,5,14),(2,-2,6,-14)]):
        n=f'hair_{i}';j(n,[x,22,z],'head');b(n,[x-1,22-h,z],[1,h,1],5,[9,0,angle])
    j('shawl',[0,24,2],'body');b('shawl',[-5,20,0],[10,5,6],0)
    for side,sgn in [('l',-1),('r',1)]:
        x=sgn*5;n='shawl_'+side;j(n,[x,23,2],'shawl')
        b(n,[x-1,13,-1],[2,10,6],6,[9,0,sgn*9])
        b(n,[x-1,12,1],[1,4,2],0,[12,0,sgn*10])
        # Long upper arm and very long forearm, thin near-ground fingers.
        n='arm_'+side;j(n,[sgn*4,20,-1],'body');b(n,[sgn*4-1,10,-3],[3,10,4],0,[0,0,sgn*3])
        h='hand_'+side;j(h,[sgn*4,10,-1],n)
        b(h,[sgn*4-1,5,-3],[3,5,3],1)
        for i in range(3):
            f=f'finger_{side}_{i}';j(f,[sgn*4-1+i,5,-2],h)
            b(f,[sgn*4-1+i,1+(i%2),-3],[1,4-(i%2),1],4,[7+i*3,0,0])
        # Bare left and linen-wrapped right.
        leg='leg_'+side;j(leg,[sgn*2,13,1],'root');b(leg,[sgn*2-1,7,-1],[3,6,3],6)
        shin='shin_'+side;j(shin,[sgn*2,7,1],leg);b(shin,[sgn*2-1,3,-1],[3,4,3],6)
        b(shin,[sgn*2-1,0,-3],[3,3,5],4 if side=='l' else 5)
        if side=='r':b(shin,[sgn*2-1,3,-2],[3,3,4],5)
    j('mark',[0,22,4],'body')
    j('basket',[0,20,7],'mark')
    # Basket open at top; real 3D wicker sides and handle, not painted backpack square.
    b('basket',[-3,13,5],[6,2,5],3);b('basket',[-3,15,5],[1,6,5],3);b('basket',[2,15,5],[1,6,5],3)
    b('basket',[-2,15,5],[4,6,1],3);b('basket',[-2,15,9],[4,6,1],3)
    b('basket',[-3,20,5],[6,1,5],3);b('basket',[-2,21,7],[1,4,1],3);b('basket',[1,21,7],[1,4,1],3)
    b('basket',[-2,24,7],[4,1,1],3)
    j('strap',[0,22,3],'body');b('strap',[-3,17,-3],[1,7,1],3,[0,0,-17])
    # Real loop, asymmetric shallow steps and seated folded legs.
    def r(n,f):return base.r(n,f)
    def p(n,f):return base.p(n,f)
    def attachments(t,mode):
        rows=[]
        for i in range(6):
            rows.append(r(f'hair_{i}',{0:[0,0,0],t//2:[2 if mode=='idle' else 7,0,(-1)**i*3],t:Z}))
        for side,sgn in [('l',-1),('r',1)]:
            rows.append(r('shawl_'+side,{0:Z,t//2:[2,0,sgn*(2 if mode=='idle' else 6)],t:Z}))
        rows.append(r('basket',{0:Z,t//3:[-3 if mode=='idle' else -8,0,3],2*t//3:[2,0,-3],t:Z}))
        return rows
    g.clip('idle',66,[r('body',{0:Z,30:[2,0,-1],66:Z}),r('head',{0:Z,24:[4,7,0],48:[1,-3,0],66:Z}),*attachments(66,'idle')],True)
    g.clip('walk',32,[r('leg_l',{0:[12,0,0],16:[-17,0,0],32:[12,0,0]}),r('leg_r',{0:[-14,0,0],16:[10,0,0],32:[-14,0,0]}),
       r('body',{0:[2,0,-3],16:[6,0,3],32:[2,0,-3]}),r('arm_l',{0:[-4,0,-5],16:[10,0,-5],32:[-4,0,-5]}),r('arm_r',{0:[8,0,5],16:[-3,0,5],32:[8,0,5]}),*attachments(32,'walk')],True)
    # Sitting body reduces height but never scales or changes authoritative entity bounds.
    sitpose={'body':{'rotation':[14,0,0],'position':[0,-6,0]},'head':{'rotation':[12,0,0]},'leg_l':{'rotation':[85,0,-3],'position':[0,-6,0]},'leg_r':{'rotation':[82,0,4],'position':[0,-6,0]},'shin_l':{'rotation':[-127,0,0]},'shin_r':{'rotation':[-121,0,0]},'arm_l':{'rotation':[-64,0,-5]},'arm_r':{'rotation':[-61,0,5]},'basket':{'rotation':[8,0,0]}}
    sit=[]
    for bone,channels in sitpose.items():
        for channel,value in channels.items():
            middle=list(value)
            if bone=='body' and channel=='rotation':middle[2]+=2
            if bone=='basket':middle[0]-=4
            sit.append((bone,channel,{0:value,40:middle,80:value}))
    sit.extend(v for v in attachments(80,'idle') if v[0]!='basket')
    sit.append(p('root',{0:[0,1.9,0],80:[0,1.9,0]}));g.clip('sit',80,sit,True)
    rise=[]
    for bone,channels in sitpose.items():
        for channel,v in channels.items():
            mid=[round(x*.55,3) for x in v]
            rise.append((bone,channel,{0:v,7:mid,18:Z}))
    for i in range(6):rise.append(r('hair_'+str(i),{0:Z,8:[12,0,(-1)**i*4],14:[-5,0,0],18:Z}))
    for s,sgn in [('l',-1),('r',1)]:rise.append(r('shawl_'+s,{0:Z,7:[13,0,sgn*8],15:[-4,0,0],18:Z}))
    rise.append(p('root',{0:[0,1.9,0],3:[0,2.5,0],5:[0,2.7,0],8:[0,2.6,0],10:[0,2.4,0],12:[0,2.1,0],14:[0,1.7,0],16:[0,.95,0],18:Z}));g.clip('rise',18,rise)
    # Exact existing cast, damage and reaction keyframe tracks; only attached material inertia.
    old=baseline()
    for name in ('listen','action','attack','hurt','death'):
        g.clips[name]=old[name]
        clip=g.clips[name];t=round(clip['animation_length']*20)
        for bone,channel,frames in attachments(t,'walk'):
            if bone not in clip['bones']:clip['bones'][bone]={channel:{str(k/20):v for k,v in frames.items()}}
    # Ensure loop transitions reset seated position and rotation channels.
    for name in ('idle','walk','listen','action','hurt','attack','death'):
        c=g.clips[name]
        if 'position' not in c['bones'].get('root',{}):c['bones'].setdefault('root',{})['position']={'0.0':Z,str(c['animation_length']):Z}
        for bone,chs in sitpose.items():
            for channel in chs:
                if channel not in c['bones'].get(bone,{}):
                    c['bones'].setdefault(bone,{})[channel]={'0.0':Z,str(c['animation_length']):Z}
    # Re-anchor the remodeled collapsed body to ground using transformed-cube
    # sample values; only visual root translation changes, all old reaction timing
    # and limb rotations stay identical.
    settle=[0,.40,.74,1.06,1.35,1.62,1.88,2.03,2.08,2.24,2.36,2.45,2.66,2.85,3.04,3.42,6.25,9.32,12.58,15.98]
    g.clips['death']['bones']['root']['position']={str(i/20):[0,y,0] for i,y in enumerate(settle)}
    oldroot=base.ASSET;base.ASSET=target
    try:g.save(2.9,2.8)
    finally:base.ASSET=oldroot
    for idx in (1,2):
        im=g.skin.copy()
        for y in range(im.height):
            for x in range(im.width):
                r,c,b,a=im.getpixel((x,y))
                if a and max(r,c,b)-min(r,c,b)<28 and max(r,c,b)<150:
                    im.putpixel((x,y),(max(0,min(255,r+(7 if idx==1 else -5))),max(0,min(255,c+(4 if idx==1 else 8))),max(0,min(255,b-(3 if idx==1 else 4))),a))
        im.save(target/'textures/entity'/f'{ID}_variant_{idx}.png')
    return g
CUES={'hurt':(.24,'Hag recoils','夜婆受击'),'death':(.70,'Hag collapses','夜婆倒下'),'alert':(.14,'Hag begins muttering','夜婆起咒'),'action':(.30,'Hag casts a curse','夜婆施咒'),'hum':(1.34,'Distant hoarse humming','林间低哼'),'basket':(.38,'Wicker creaks','藤篓轻响'),'curse':(.13,'Hag mutters a curse','夜婆低咒')}
def audio(target=ASSET):
    sr=24000
    for cue,(dur,*_) in CUES.items():
        rng=random.Random(ID+cue);out=array.array('h');low=0.;mid=0.
        for i in range(int(sr*dur)):
            t=i/sr;q=t/dur;n=rng.uniform(-1,1);low=.95*low+.05*n;mid=.60*mid+.40*n
            env=math.sin(math.pi*q)**1.5
            f=115+7*math.sin(math.tau*1.8*t)
            voice=sum(math.sin(math.tau*(f*t)*p)/p**1.4 for p in (1,2,3,4))
            if cue=='basket':val=(mid-low)*1.1*(.7+.3*math.sin(math.tau*23*t))
            elif cue=='hum':val=.5*voice+.24*low
            elif cue in ('alert','curse'):val=.35*voice+.6*(mid-low)
            else:val=.3*voice+.35*(mid-low)
            out.append(max(-30000,min(30000,int(7000*env*val))))
        dest=target/'sounds/wild'/ID/f'{cue}.ogg';dest.parent.mkdir(parents=True,exist_ok=True)
        with tempfile.TemporaryDirectory() as temp:
            wav=Path(temp)/'a.wav'
            with wave.open(str(wav),'wb') as f:f.setparams((1,2,sr,0,'NONE','not compressed'));f.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dest)],check=True)
def habitat(target=ROOT/'src/main/resources/data/riftstrata'):
    biomes=list(prior.BIOMES[ID])
    for b in ('forest','birch_forest','dark_forest','old_growth_birch_forest','old_growth_pine_taiga','old_growth_spruce_taiga'):
        if b not in biomes:biomes.append(b)
    base.dump(target/'forge/biome_modifier'/f'long_night_{ID}.json',{'type':'forge:add_spawns','biomes':['minecraft:'+b for b in biomes],'spawners':{'type':'riftstrata:'+ID,'weight':4,'minCount':1,'maxCount':1}})
def fragments():
    en={};zh={};sounds={}
    for cue,(_,english,chinese) in CUES.items():
        ev=f'night.{ID}.{cue}';key='subtitles.riftstrata.'+ev
        en[key]=english;zh[key]=chinese;sounds[ev]={'subtitle':key,'sounds':[{'name':f'riftstrata:wild/{ID}/{cue}','attenuation_distance':16 if cue=='hum' else 12}]}
    for n,v in [('en_us',en),('zh_cn',zh),('sounds',sounds)]:base.dump(HERE/(n+'.json'),v)
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--audio',action='store_true');args=a.parse_args();generate();fragments();habitat()
    if args.audio:audio()
