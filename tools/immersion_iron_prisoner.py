"""Independent iron-cage prisoner art, articulated chain, contact and actual drag sounds."""
from generate_far_rift_creatures import Rig,loop,PALETTE
from rig import ASSETS,save
from pathlib import Path
import json,math,random,struct,subprocess

def prisoner():
    materials={'prison_cloth':'45413f','prison_rag':'6c574a','prison_rust':'756252','prison_iron':'818a8b','prison_shadow':'282e30'}
    before={k:PALETTE.get(k) for k in materials};PALETTE.update(materials)
    try:
        r=Rig('iron_mask_prisoner',2.8,2.4,256)
        b=r.bone;box=r.box
        b('root',[0,0,0]);b('body',[0,13,0],'root')
        box('body',[-4,13,-3],[8,9,6],'prison_cloth',[6,0,0])
        box('body',[-4,15,-4],[3,8,1],'prison_rag',[0,0,-12])
        box('body',[1,16,-4],[3,6,1],'prison_rag',[0,0,9])
        b('rag_side',[3,14,0],'body');box('rag_side',[3,8,-3],[2,6,2],'prison_cloth',[0,0,-14])
        b('head',[0,21,-1],'body')
        # The skull is enclosed in actual six-faced cage, with dark inset plates and iron ribs.
        box('head',[-5,22,-6],[10,9,10],'prison_shadow')
        box('head',[-6,30,-7],[12,2,12],'prison_iron')
        box('head',[-6,21,-7],[12,2,12],'prison_rust')
        for x in (-5,-1,3):
            box('head',[x,23,-7],[2,7,1],'prison_iron')
            box('head',[x,23,4],[2,7,1],'prison_rust')
        for side in (-1,1):
            for z in (-5,-1,3):box('head',[side*5-.5,23,z],[1,7,2],'prison_iron')
        # Pale hammered rivets and recessed narrow slit; no exposed face or eyes.
        box('head',[-4,27,-7.5],[8,1,1],'prison_rust')
        box('head',[-4,26,-7.5],[8,1,1],'prison_shadow')
        for side,name in [(-1,'l'),(1,'r')]:
            x=side*5
            arm='arm_'+name;b(arm,[x,21,-1],'body')
            box(arm,[x-1.5,14,-3],[3,8,4],'prison_cloth')
            fore=arm+'_fore';b(fore,[x,14,-1],arm)
            box(fore,[x-1.5,8,-3],[3,7,4],'prison_rag')
            # Ring-shaped cuffs have four separate iron walls around the wrapped wrist.
            cuff='cuff_'+name;b(cuff,[x,10,-1],fore)
            for xx in (x-2.5,x+1.5):box(cuff,[xx,8,-4],[1,5,6],'prison_iron')
            for zz in (-4,1):box(cuff,[x-1.5,8,zz],[3,5,1],'prison_rust')
            b('leg_'+name,[side*2,13,0],'root')
            box('leg_'+name,[side*2-1.5,3,-2],[3,11,4],'prison_cloth')
            box('leg_'+name,[side*2-1.5,0,-3],[3,3,5],'prison_shadow')
            ankle='ankle_'+name;b(ankle,[side*2,3,0],'leg_'+name)
            box(ankle,[side*2-2,2,-3],[4,2,5],'prison_rust')
            parent=ankle
            for i in range(3 if name=='r' else 2):
                n='chain_'+name+str(i);z=3+i*3;y=max(.2,1.5-i*.55)
                b(n,[side*2,y,z],parent)
                # Open ring assembled from four sides: distinct gaps and a broken trailing link.
                x=side*2;box(n,[x-1.5,y-.5,z],[1,1,3],'prison_iron');box(n,[x+.5,y-.5,z],[1,1,3],'prison_iron')
                box(n,[x-.5,y-.5,z],[1,1,1],'prison_rust')
                if i!=(2 if name=='r' else 1):box(n,[x-.5,y-.5,z+2],[1,1,1],'prison_rust')
                parent=n
        zero=[0,0,0]
        r.clip('idle',56,{'body':loop(56,[5,0,0],[5,0,0]),'head':loop(56,zero,[0,-3,0],[0,3,0])})
        walk={'body':loop(32,[9,0,0],[11,0,-4],[7,0,4]),'head':loop(32,[0,0,0],[2,0,4],[-2,0,-4]),
              'leg_l':loop(32,zero,[19,0,0],[-16,0,0]),'leg_r':loop(32,zero,[-9,0,0],[9,0,0]),
              'arm_l':loop(32,[9,0,-4],[16,0,0],[4,0,0]),'arm_r':loop(32,[4,0,4],[2,0,0],[10,0,0]),
              'rag_side':loop(32,zero,[8,0,8],[-4,0,-5])}
        for side,number in [('l',2),('r',3)]:
            for i in range(number):
                n='chain_'+side+str(i)
                frames={t:[round(6*math.sin(2*math.pi*t/32-i*.65),3),round(11*math.sin(2*math.pi*t/32-i*.5+(1 if side=='r' else 0)),3),0] for t in range(33)}
                frames[32]=frames[0];walk[n]=frames
        # Loose shackles counter leg swing so trailing links don't rotate rigidly into the floor.
        for side in ('l','r'):
            walk['ankle_'+side]={t:[-a[0],0,0] for t,a in walk['leg_'+side].items()}
        # Authored floor compensation per tick from actual articulated link bounds.
        for side,heights in [('l',[0]*9+[.037,.132,.177,.173,.122,.029]+[0]*18),
                             ('r',[0,.081,.260,.431,.684,.963,1.202,1.390,1.520,1.648,1.708,1.701,1.626,1.488,1.293,1.052,.773,.469,.152]+[0]*14)]:
            walk['chain_'+side+'0.position']={i:[0,y,0] for i,y in enumerate(heights)}
        r.clip('walk',32,walk)
        r.clip('hide',48,{'body':loop(48,[15,0,0],[15,0,0]),'head':loop(48,[8,0,0],[8,-8,0],[8,8,0]),
            'arm_l':loop(48,[-42,0,-8],[-42,0,-8]),'arm_r':loop(48,[-42,0,8],[-42,0,8])})
        bang={'body':{0:[5,0,0],7:[-3,0,0],14:[5,0,0]},
              'head':{0:zero,7:[-4,0,0],10:[7,0,0],14:zero}}
        for sign,side in [(-1,'l'),(1,'r')]:
            bang['arm_'+side]={0:zero,4:[70,0,0],7:[110,0,0],11:[60,0,0],14:zero}
            bang['arm_'+side+'_fore']={0:zero,4:[45,0,0],7:[70,0,0],11:[40,0,0],14:zero}
        r.clip('mask_bang',14,bang,False)
        r.clip('listen',13,{'head':{0:zero,4:[-9,11,0],9:[3,-8,0],13:zero},
              'arm_l':{0:zero,4:[-36,0,-8],13:zero}},False)
        r.clip('hurt',9,{'body':{0:zero,2:[-12,0,10],9:zero},'head':{0:zero,2:[-9,4,9],9:zero}},False)
        r.clip('death',19,{'root':{0:zero,6:[8,0,10],19:[0,0,84]},'root.position':{i:[0,round(y+i/19,3),0] for i,y in enumerate([.1,.312,.523,.732,.938,1.141,1.34,1.262,1.427,1.58,1.722,1.852,1.97,2.075,2.375,3.774,5.088,6.322,7.49,8.604])},
              'arm_l':{0:zero,7:[26,0,0],19:[-33,0,-15]},'arm_r':{0:zero,7:[18,0,0],19:[-40,0,15]}},False)
        r.clip('attack',16,{'body':{0:zero,5:[-5,8,0],8:[12,-14,0],16:zero},
              'arm_l':{0:zero,5:[-85,0,-8],8:[-30,0,8],16:zero},
              'arm_r':{0:zero,5:[-73,0,7],8:[-22,0,-4],16:zero}},False)
        r.clip('action',19,{'head':{0:zero,7:[9,0,0],19:zero},'arm_l':{0:zero,6:[-75,0,-9],19:zero}},False)
        save('geo/iron_mask_prisoner.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{
              'identifier':'geometry.iron_mask_prisoner','texture_width':256,'texture_height':256,'visible_bounds_width':2.4,
              'visible_bounds_height':2.8,'visible_bounds_offset':[0,1.05,0]},'bones':list(r.bones.values())}]})
        save('animations/iron_mask_prisoner.animation.json',{'format_version':'1.8.0','animations':r.animations})
        r.texture.save(ASSETS/'textures/entity/iron_mask_prisoner.png')
        alt=r.texture.copy()
        for y in range(alt.height):
            for x in range(alt.width):
                px=alt.getpixel((x,y))
                if px[3]:alt.putpixel((x,y),tuple(min(255,max(0,c+d)) for c,d in zip(px[:3],(9,-2,-10)))+(255,))
        alt.save(ASSETS/'textures/entity/iron_mask_prisoner_alt.png')
    finally:
        for k,v in before.items():
            if v is None:PALETTE.pop(k,None)
            else:PALETTE[k]=v

def sounds():
    root=ASSETS/'sounds/wild/iron_mask_prisoner';root.mkdir(parents=True,exist_ok=True)
    frag=Path(__file__).parent/'immersion_iron_prisoner_fragments';frag.mkdir(exist_ok=True)
    names=('action','alert','hurt','death','drag')
    entries={}
    for i,(name,duration) in enumerate(zip(names,(.47,.32,.29,.64,.34))):
        rng=random.Random(317+i);wave=[]
        for j in range(round(duration*32000)):
            t=j/32000;hz=(430,195,125,93,830)[i]
            env=min(1,t*(14 if name=='drag' else 340))*math.exp(-t*(8 if name=='action' else 12))
            grain=rng.uniform(-1,1)
            v=.23*math.sin(2*math.pi*(hz*t-31*t*t))+.15*math.sin(2*math.pi*hz*2.31*t)+(.24 if name=='drag' else .10)*grain
            wave.append(round(v*env*22500))
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(root/(name+'.ogg'))],input=struct.pack('<'+'h'*len(wave),*wave),check=True)
        key='wild.iron_mask_prisoner.'+name
        entries[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:wild/iron_mask_prisoner/'+name,'attenuation_distance':14}]}
    (frag/'sounds.json').write_text(json.dumps(entries,indent=2)+'\n')
    for lang,values in [('en_us',['Iron cage clangs','Prisoner stirs','Prisoner recoils','Prisoner falls','Broken chain scrapes']),('zh_cn',['铁笼回响','囚徒警觉','囚徒受击','囚徒倒地','断链刮地'])]:
        (frag/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.wild.iron_mask_prisoner.'+n for n in names],values)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':prisoner();sounds()
