"""Deterministic Star Deer art; independent call deer() from integration generator."""
from generate_far_rift_creatures import Rig, loop
from rig import ASSETS
import json, math, random, struct, subprocess
from pathlib import Path

def deer():
    r=Rig('star_deer',2.8,3.0,128)
    b=r.bone; box=r.box
    b('root',[0,0,0]); b('torso',[0,18,0],'root')
    box('torso',[-3,16,-8],[6,8,16],'hide')
    box('torso',[-2,15,-8],[4,6,5],'pale')
    b('neck',[0,20,-6],'torso')
    box('neck',[-2,19,-9],[4,8,5],'hide',[-18,0,0])
    box('neck',[-1.5,17,-9],[3,5,2],'pale',[12,0,0])
    b('head',[0,26,-9],'neck')
    box('head',[-2.5,25,-12],[5,4,5],'hide')
    box('head',[-1.5,24,-15],[3,3,4],'pale')
    for s,label in [(-1,'left'),(1,'right')]:
        box('head',[s*2-.5,27,-12],[1,1,1],'joint')
        b(label+'_ear',[s*2,28,-8],'head')
        box(label+'_ear',[s*2-1,28,-8],[2,5,1],'hide',[0,0,-s*38])
        b(label+'_antler',[s*2,28,-9],'head')
        box(label+'_antler',[s*2-.5,28,-10],[1,9,1],'antler',[0,0,-s*26])
        box(label+'_antler',[s*4.5-.5,33,-10],[1,5,1],'antler',[12,0,-s*40],[s*4.5,33,-10])
        box(label+'_antler',[s*4.5-.5,33,-10],[1,5,1],'antler',[-40,0,s*16],[s*4.5,33,-10])
        box(label+'_antler',[s*6-.5,36,-9],[1,4,1],'antler',[0,0,-s*30],[s*6,36,-9])
        for z,which in [(-5,'front'),(6,'back')]:
            n=label+'_'+which;x=s*2.2
            b(n,[x,18,z],'torso');box(n,[x-1,9,z-1],[2,10,2],'hide')
            b(n+'_shin',[x,10,z],n);box(n+'_shin',[x-.5,2,z-.5],[1,8,1],'joint')
            box(n+'_shin',[x-1,0,z-1],[2,3,2],'pale')
    b('tail',[0,20,8],'torso'); box('tail',[-1,18,8],[2,3,4],'pale',[30,0,0])
    # Only stars and crystal antlers glow; bright hooves stay opaque.
    skin=r.texture;glow=r.glow
    torso=r.bones['torso']['cubes'][0];u,v=torso['uv']
    for x,y in [(1,4),(5,7),(6,3),(11,5),(14,8),(17,7),(20,4),(25,10),(30,11),(37,4),(39,8)]:
        xy=(u+x,v+y)
        if skin.getpixel(xy)[3]:
            skin.putpixel(xy,(159,210,237,255));glow.putpixel(xy,(135,202,235,255))
    # Hand paint actual side faces of neck and torso plus the blue-white hoof gradient.
    for target in ('neck','torso'):
        c=r.bones[target]['cubes'][0];u0,v0=c['uv'];w,h,d=c['size']
        for i in range(d):
            for j in range(h):
                if (i*19+j*11)%17==3:
                    for xx in (u0+i,u0+d+w+i):
                        xy=(xx,v0+d+j);skin.putpixel(xy,(136,204,239,255));glow.putpixel(xy,(104,180,220,255))
    for bone in r.bones.values():
        if bone['name'].endswith('_shin'):
            c=bone['cubes'][-1];u0,v0=c['uv'];w,h,d=c['size']
            for y in range(v0,v0+h+d):
                for x in range(u0,u0+2*(w+d)):
                    if skin.getpixel((x,y))[3]:
                        f=(y-v0)/max(1,h+d-1)
                        skin.putpixel((x,y),(round(105+100*f),round(159+75*f),round(211+44*f),255))
    r.clip('idle',60,{'torso.scale':loop(60,[1,1,1],[1.015,1.01,1]),
        'left_ear':loop(60,[0,0,0],[0,0,-17],[0,20,5]),'right_ear':loop(60,[0,0,0],[0,-19,8],[0,0,14]),
        'tail':loop(60,[0,0,0],[0,11,2],[0,-13,-3])})
    for name,ticks,amp in [('walk',22,24),('flee',12,42),('leap',12,32)]:
        tracks={'torso.position':loop(ticks,[0,0,0],[0,.6 if name=='walk' else 1.4,0]),
          'neck':loop(ticks,[0,0,0],[7 if name!='walk' else 3,0,0]),'tail':loop(ticks,[0,0,0],[-13,0,0])}
        for i,n in enumerate(('left_front','right_front','left_back','right_back')):
            a=amp if i in (0,3) else -amp
            tracks[n]=loop(ticks,[0,0,0],[a,0,0],[-a,0,0])
            tracks[n+'_shin']=loop(ticks,[0,0,0],[max(0,a),0,0],[max(0,-a),0,0])
        r.clip(name,ticks,tracks)
    r.clip('drink',40,{'neck':{0:[0,0,0],9:[-65,0,0],31:[-65,0,0],40:[0,0,0]},
      'left_ear':{0:[0,0,0],10:[0,15,5],21:[0,-10,0],40:[0,0,0]},
      'right_ear':{0:[0,0,0],12:[0,-13,-9],24:[0,5,0],40:[0,0,0]}},False)
    r.clip('graze',30,{'neck':{0:[0,0,0],8:[-58,0,0],22:[-54,0,0],30:[0,0,0]}},False)
    r.output()
    # Variant leaves a shared lower perch fork unchanged; upper branches and star placement differ.
    geo=ASSETS/'geo/star_deer.geo.json'; d=json.loads(geo.read_text());g=d['minecraft:geometry'][0]
    g['description']['identifier']='geometry.star_deer_alt'
    for bone in g['bones']:
        if bone['name'].endswith('_antler'):
            bone['cubes'][-1]['rotation'][2]*=.5
            bone['cubes'][-1]['size'][1]=3
    (ASSETS/'geo/star_deer_alt.geo.json').write_text(json.dumps(d,indent=2)+'\n')
    # Texture variant retains atlas and masks, moves torso stars to new occupied pixels.
    for x,y in [(1,4),(5,7),(6,3),(11,5),(14,8),(17,7),(20,4),(25,10),(30,11),(37,4),(39,8)]:
        xy=(u+x,v+y); nx=(u+x,v+y+1)
        if glow.getpixel(xy)[3] and skin.getpixel(nx)[3]:
            a=skin.getpixel(xy);skin.putpixel(xy,skin.getpixel(nx));skin.putpixel(nx,a)
            glow.putpixel(nx,glow.getpixel(xy));glow.putpixel(xy,(0,0,0,0))
    skin.save(ASSETS/'textures/entity/star_deer_alt.png');glow.save(ASSETS/'textures/entity/star_deer_alt_glowmask.png')

def sounds():
    root=ASSETS/'sounds/riftlife/star_deer'; root.mkdir(parents=True,exist_ok=True)
    cues={}
    for name,duration in [('hoof',.22),('drink',.43),('antler',.48),('hurt',.28),('death',.65)]:
        randomizer=random.Random(302+len(name))
        data=[]
        for i in range(round(duration*32000)):
            t=i/32000;env=math.exp(-t*10)*min(1,t*220)
            if name=='hoof': v=.4*math.sin(2*math.pi*145*t)+.19*randomizer.uniform(-1,1)
            elif name=='drink':v=.15*math.sin(2*math.pi*(330+70*math.sin(t*34))*t)+.22*randomizer.uniform(-1,1)
            elif name in ('hurt','death'):v=.26*math.sin(2*math.pi*(430*t-120*t*t))+.1*randomizer.uniform(-1,1)
            else:v=.36*math.sin(2*math.pi*1500*t)+.11*math.sin(2*math.pi*2130*t)
            data.append(round(v*env*22000))
        target=root/(name+'.ogg')
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(target)],input=struct.pack('<'+'h'*len(data),*data),check=True)
        key='rift.star_deer.'+name
        cues[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:riftlife/star_deer/'+name,'attenuation_distance':12}]}
    out=Path(__file__).parent/'immersion_star_deer_fragments';out.mkdir(exist_ok=True)
    (out/'sounds.json').write_text(json.dumps(cues,indent=2)+'\n')
    for lang,values in [('en_us',['Star deer hoofbeats','Star deer drinks','Antlers chime','Star deer hurt','Star deer dies']),('zh_cn',['星鹿轻蹄','星鹿饮水','晶角轻碰','星鹿受伤','星鹿死亡'])]:
        (out/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.rift.star_deer.'+c for c in ('hoof','drink','antler','hurt','death')],values)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':deer();sounds()
