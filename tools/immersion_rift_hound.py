"""Deterministic original Rift Hound resources, independent entry hound()."""
from generate_far_rift_creatures import Rig,loop
from rig import ASSETS
from pathlib import Path
import json,math,random,struct,subprocess

def hound():
    r=Rig('rift_hound',2.8,1.9)
    b=r.bone;box=r.box
    b('root',[0,0,0])
    b('shoulder',[0,10,-6],'root')
    box('shoulder',[-4,7,-11],[8,6,8],'chitin')
    box('shoulder',[-3,12,-9],[6,2,5],'slate',[-10,0,0])
    box('shoulder',[-3,8,-4],[6,4,1],'vein')
    b('haunch',[0,7,6],'root')
    box('haunch',[-3,5,4],[6,6,6],'joint')
    box('haunch',[-2,8,8],[4,3,3],'slate',[15,0,0])
    box('haunch',[-2,6,4],[4,3,1],'vein')
    # Discontinuous torso with floating independent tethers; no cube bridges the six-unit gap.
    for i,(x,y,z) in enumerate(((-2,11,-1),(2,8,1),(0,10,2))):
        n='shard_'+str(i); b(n,[x,y,z],'root')
        box(n,[x-.5,y-.5,z-.5],[1,1,1],'vein',[17,32+i*19,21])
    b('head',[0,10,-10],'shoulder')
    for side,n in [(-1,'left'),(1,'right')]:
        k=n+'_skull';b(k,[side*2,11,-12],'head')
        box(k,[side*2-1.5,8+(side+1)*.5,-16+(side+1)*.5],[3,5,7],'slate',[0,side*7,-side*9])
        box(k,[side*2-.5,11,-16],[1,1,2],'vein')
        box(k,[side*3-1,12,-11],[2,4,2],'joint',[-24,0,-side*22])
        for z,end,parent,top,leg in [(-7,'fore','shoulder',10,8),(7,'hind','haunch',7,5)]:
            limb=n+'_'+end;x=side*(3 if end=='fore' else 2)
            b(limb,[x,top,z],parent)
            box(limb,[x-1,top-leg,z-1],[2,leg,2],'slate',[12 if end=='hind' else -9,0,0])
            b(limb+'_paw',[x,2,z],limb);box(limb+'_paw',[x-1,0,z-2],[2,2,4],'joint')
    b('jaw',[0,9,-12],'head')
    box('jaw',[-3,7,-16],[2,2,5],'joint')
    box('jaw',[1,7,-15],[2,2,4],'slate')
    # Two long jaw plates retain a real central vertical slit.
    for i,(z,y) in enumerate(((11,8),(15,10),(19,11))):
        n='tail' if i==0 else 'tail_'+str(i)
        b(n,[0,y,z],'haunch' if i==0 else 'root')
        box(n,[-.5,y-.5,z],[1,2,3],'chitin',[15,0,0])
        box(n,[-.5,y,z],[1,1,1],'vein')
    zero=[0,0,0]
    r.clip('idle',44,{'shoulder.scale':loop(44,[1,1,1],[1.015,1.02,1]),'head':loop(44,zero,[4,-8,0]),
        'tail':loop(44,zero,[0,11,0],[0,-11,0]),'tail_1':loop(44,zero,[0,7,0],[0,-9,0]),'tail_2':loop(44,zero,[0,4,0],[0,-6,0])})
    for name,ticks,amp,offset in [('bound',14,34,1.4),('air',12,27,1.6),('stalk',24,17,.5)]:
        tracks={'shoulder.position':loop(ticks,zero,[offset*.5,.3,-offset]),
                'haunch.position':loop(ticks,zero,[-offset*.5,.5,offset]),
                'left_skull.position':loop(ticks,zero,[-offset*.4,.3,-.3]),
                'right_skull.position':loop(ticks,zero,[offset*.4,-.3,.3]),
                'tail_1.position':loop(ticks,zero,[offset,0,.3]),'tail_2.position':loop(ticks,zero,[-offset,.4,.4])}
        for i in range(3):tracks['shard_'+str(i)+'.position']=loop(ticks,zero,[(-1)**i*offset,.7,.3])
        for i,limb in enumerate(('left_fore','right_fore','left_hind','right_hind')):
            a=amp if i in (0,3) else -amp
            tracks[limb]=loop(ticks,zero,[a,0,0],[-a,0,0])
            tracks[limb+'_paw']=loop(ticks,zero,[max(0,a),0,0],[max(0,-a),0,0])
        if name=='stalk':tracks['root.position']=loop(ticks,[0,-.7,0],[0,-.3,0])
        r.clip(name,ticks,tracks)
    r.clip('gather',8,{'shoulder.position':{0:zero,8:[0,-1,1.8]},'haunch.position':{0:zero,8:[0,-.5,-1.5]},
       'left_skull.position':{0:zero,8:[.5,0,0]},'right_skull.position':{0:zero,8:[-.5,0,0]},
       'head':{0:zero,8:[12,0,0]}},False)
    r.clip('pounce',3,{'shoulder.position':{0:[0,-1,1.8],3:[0,1,-1]},'haunch.position':{0:[0,-.5,-1.5],3:[0,.5,1]},
       'left_fore':{0:[18,0,0],3:[-34,0,0]},'right_fore':{0:[18,0,0],3:[-34,0,0]},'jaw':{0:zero,3:[28,0,0]}},False)
    r.clip('recover',9,{'shoulder.position':{0:[0,1,-1],9:zero},'haunch.position':{0:[0,.5,1],9:zero},
       'jaw':{0:[28,0,0],9:zero},'left_fore':{0:[-34,0,0],9:zero},'right_fore':{0:[-34,0,0],9:zero}},False)
    r.clip('bite',12,{'jaw':{0:zero,3:[24,0,0],12:zero}},False)
    # Only relocate existing already-atlased cubes into dedicated signal bones.
    # Their rest transforms, cube pivots, UVs and original locomotion parents are unchanged.
    for side,name in ((-1,'left'),(1,'right')):
        parent=name+'_skull';ear=name+'_alert_ear'
        b(ear,[side*3,12,-10],parent)
        r.bones[ear]['cubes'].append(r.bones[parent]['cubes'].pop())
    b('hackles',[0,12,-9],'shoulder')
    r.bones['hackles']['cubes'].append(r.bones['shoulder']['cubes'].pop(1))
    r.clip('answer_alarm',22,{
        'left_alert_ear':{0:zero,3:[-24,-25,-14],9:[-23,-11,-10],16:[-13,0,-5],22:zero},
        'right_alert_ear':{0:zero,3:[-22,24,14],9:[-21,14,10],16:[-10,0,5],22:zero},
        'hackles':{0:zero,4:[-53,0,0],11:[-48,0,0],18:[-24,0,0],22:zero}},False)
    r.output()
    # UUID parity variant: preserve joint/paw roots, vary cranial and tail shard silhouette.
    geo=ASSETS/'geo/rift_hound.geo.json';data=json.loads(geo.read_text());g=data['minecraft:geometry'][0]
    g['description']['identifier']='geometry.rift_hound_alt'
    for bone in g['bones']:
        if bone['name']=='right_alert_ear':
            bone['cubes'][0]['rotation'][2]=32
        if bone['name']=='tail_2':
            bone['cubes'][0]['rotation'][0]=-14
    (ASSETS/'geo/rift_hound_alt.geo.json').write_text(json.dumps(data,indent=2)+'\n')
    r.texture.save(ASSETS/'textures/entity/rift_hound_alt.png');r.glow.save(ASSETS/'textures/entity/rift_hound_alt_glowmask.png')

def sounds():
    root=ASSETS/'sounds/riftlife/rift_hound';root.mkdir(parents=True,exist_ok=True)
    frag=Path(__file__).parent/'immersion_rift_hound_fragments';frag.mkdir(exist_ok=True)
    cues={}
    names=('tear','close','claw','bite','hurt','death')
    for j,(name,dur) in enumerate(zip(names,(.38,.19,.17,.23,.31,.65))):
        noise=random.Random(306+j);wave=[]
        for i in range(round(32000*dur)):
            t=i/32000
            env=min(1,t*(160 if name=='tear' else 370))*math.exp(-t*(6 if name in ('tear','death') else 20))
            hz=(170,640,230,106,270,95)[j];tone=math.sin(2*math.pi*(hz*t+(-180 if name=='tear' else 30)*t*t))
            v=.32*tone+.15*noise.uniform(-1,1)+(.1*math.sin(2*math.pi*hz*2.17*t))
            wave.append(round(v*env*21000))
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(root/(name+'.ogg'))],input=struct.pack('<'+'h'*len(wave),*wave),check=True)
        key='rift.rift_hound.'+name
        cues[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:riftlife/rift_hound/'+name,'attenuation_distance':14}]}
    (frag/'sounds.json').write_text(json.dumps(cues,indent=2)+'\n')
    for lang,values in [('en_us',['Space tears','Rift hound snaps together','Rift hound claws','Rift hound bites','Rift hound hurt','Rift hound dies']),('zh_cn',['裂隙撕响','猎犬合拢','猎犬爪响','猎犬撕咬','猎犬受伤','猎犬死亡'])]:
        (frag/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.rift.rift_hound.'+n for n in names],values)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':hound();sounds()
