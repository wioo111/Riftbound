"""Independent Silent Miner hunch, hand-coupled pick motion, original sparse impact audio."""
from generate_far_rift_creatures import Rig,loop,PALETTE
from rig import ASSETS
from pathlib import Path
import json,math,random,struct,subprocess

# Own materials; shared generator can import without mutating other palettes.
def miner():
    palette={'miner_cloth':'4d4e47','miner_dust':'827e6b','miner_iron':'676969','miner_boot':'322e2a','miner_wood':'634832','miner_lamp':'c1a263'}
    before={k:PALETTE.get(k) for k in palette};PALETTE.update(palette)
    try:
        r=Rig('silent_miner',2.8,2.3,128)
        b=r.bone;box=r.box
        b('root',[0,0,0]);b('body',[0,13,0],'root')
        box('body',[-4,13,-3],[8,11,6],'miner_cloth',[13,0,0])
        box('body',[-4,13,-3],[8,2,6],'miner_wood')
        box('body',[-3,22,-4],[6,3,4],'miner_dust',[8,0,0])
        b('head',[0,23,-3],'body')
        box('head',[-3,23,-7],[6,5,6],'miner_boot',[12,0,0])
        box('head',[-4,27,-8],[8,2,7],'miner_iron',[12,0,0])
        box('head',[-1.5,26,-9],[3,2,2],'miner_lamp')
        # Buried eyes independently recessed behind projecting hat brim.
        box('head',[-2,25,-7.5],[1,1,1],'miner_dust');box('head',[1,25,-7.5],[1,1,1],'miner_dust')
        b('basket',[0,20,4],'body')
        box('basket',[-4,13,3],[1,8,6],'miner_wood')
        box('basket',[3,13,3],[1,8,6],'miner_wood')
        box('basket',[-3,13,8],[6,8,1],'miner_wood')
        box('basket',[-3,13,4],[6,2,4],'miner_wood')
        box('basket',[-3,15,4],[3,4,4],'miner_dust')
        box('basket',[0,15,4],[3,5,3],'miner_iron',[12,8,0])
        for x in (-3,2):
            box('body',[x,16,-4],[1,8,1],'miner_wood')
        b('arm_l',[5,23,-2],'body')
        box('arm_l',[3,16,-4],[5,8,5],'miner_cloth')
        b('arm_l_fore',[5,16,-2],'arm_l')
        box('arm_l_fore',[3,10,-4],[5,7,5],'miner_dust')
        b('kit',[5.5,11,-2],'arm_l_fore')
        box('kit',[5,9,-3],[1,13,1],'miner_wood',[0,0,-8])
        box('kit',[2,20,-3],[8,2,2],'miner_iron',[0,0,-8])
        box('kit',[2,20,-4],[2,1,3],'miner_iron')
        box('kit',[9,19,-3],[1,3,2],'miner_iron')
        b('arm_r',[-5,22,-2],'body')
        box('arm_r',[-7,14,-3],[3,8,3],'miner_cloth')
        b('arm_r_fore',[-5,14,-2],'arm_r')
        box('arm_r_fore',[-7,9,-3],[3,6,3],'miner_dust')
        for side,x in [('l',2),('r',-2)]:
            n='leg_'+side;b(n,[x,13,0],'root')
            box(n,[x-1.5,3,-2],[3,11,4],'miner_boot')
            box(n,[x-1.5,0,-4],[3,3,6],'miner_iron')
        # A narrow localized amber glint, not the whole miner. Dense grime on clothing/kit.
        for name,bb in r.bones.items():
            for cube in bb['cubes']:
                x,y=cube['uv'];w,h,d=cube['size']
                for u in range(x,x+2*(w+d)):
                    for v in range(y,y+h+d):
                        px=r.texture.getpixel((u,v))
                        if not px[3]:continue
                        if name in ('body','arm_l','arm_l_fore','arm_r','arm_r_fore','basket') and (u*17+v*7)%11<3:
                            r.texture.putpixel((u,v),tuple(round(a*.7+b*.3) for a,b in zip(px[:3],(135,128,111)))+(255,))
            if name=='head':
                c=bb['cubes'][2];x,y=c['uv'];w,h,d=c['size']
                for u in range(x,x+2*(w+d)):
                    for v in range(y,y+h+d):
                        px=r.texture.getpixel((u,v))
                        if px[3]:r.glow.putpixel((u,v),(202,173,90,255))
        zero=[0,0,0]
        r.clip('idle',48,{'body':loop(48,[7,0,0],[7,0,0]),'head':loop(48,[0,0,0],[0,0,0]),
            'arm_l':loop(48,[9,0,-4],[9,0,-4])})
        r.clip('walk',24,{'body':loop(24,[8,0,0],[12,0,2],[12,0,-2]),
            'leg_l':loop(24,zero,[28,0,0],[-28,0,0]),'leg_r':loop(24,zero,[-28,0,0],[28,0,0]),
            'arm_l':loop(24,[10,0,-7],[22,0,-5],[-12,0,-5]),'arm_r':loop(24,zero,[-22,0,0],[22,0,0]),
            'basket':loop(24,zero,[5,0,3],[-5,0,-3])})
        # Actual contact at 12 ticks; the same server phase emits the spatial impact and dust.
        r.clip('dig',28,{'body':{0:[8,0,0],7:[-2,-5,-2],12:[18,8,3],17:[12,0,0],28:[8,0,0]},
            'arm_l':{0:[18,0,-6],7:[-110,-10,-12],12:[30,0,0],17:[48,0,-4],28:[18,0,-6]},
            'arm_l_fore':{0:[-22,0,0],7:[-55,0,0],12:[-20,0,0],17:[-20,0,0],28:[-22,0,0]},
            'kit':{0:[90,0,0],7:[45,0,0],12:[-40,0,0],17:[90,0,0],28:[90,0,0]},
            'head':{0:[4,0,0],7:[-8,0,0],12:[12,0,0],17:[4,0,0],28:[4,0,0]},
            'basket':{0:zero,7:[-8,0,-4],12:[12,0,6],17:[-4,0,-2],28:zero}},True)
        r.clip('listen',13,{'head':{0:zero,4:[-6,22,0],9:[-6,-12,0],13:zero},
          'arm_l':{0:zero,5:[12,0,0],13:zero}},False)
        r.clip('hurt',9,{'body':{0:zero,2:[-12,0,12],9:zero},'basket':{0:zero,3:[-9,0,-15],9:zero}},False)
        r.clip('death',19,{'root':{0:zero,6:[10,0,13],19:[0,0,84]},'root.position':{i:[0,round(y-3*i/19,3),0] for i,y in enumerate([0,.348,.696,1.043,1.389,1.732,2.073,2.518,2.951,3.372,3.777,4.164,4.534,4.882,5.209,5.513,5.793,6.762,7.914,9.021])},
          'arm_l':{0:zero,6:[30,0,-16],19:[-34,0,-23]},'basket':{0:zero,6:[15,0,-9],19:[0,0,-5]}},False)
        for name,ticks in [('attack',16),('action',19)]:
            r.clip(name,ticks,{'arm_l':{0:zero,5:[-92,-10,-8],8:[48,0,0],ticks:zero},
             'body':{0:zero,5:[-5,15,0],8:[17,-16,0],ticks:zero},'kit':{0:[50,0,0],5:[75,0,0],ticks:[50,0,0]}},False)
        # Wildlife lifecycle differs from Far Rift; save directly without the shared Rig lifecycle dictionary.
        from rig import save
        save('geo/silent_miner.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{
            'identifier':'geometry.silent_miner','texture_width':128,'texture_height':128,'visible_bounds_width':2.3,
            'visible_bounds_height':2.8,'visible_bounds_offset':[0,1.05,0]},'bones':list(r.bones.values())}]})
        save('animations/silent_miner.animation.json',{'format_version':'1.8.0','animations':r.animations})
        r.texture.save(ASSETS/'textures/entity/silent_miner.png');r.glow.save(ASSETS/'textures/entity/silent_miner_glowmask.png')
        # Alternate dirt patina (stable UUID), not altered proportions or collision.
        alt=r.texture.copy()
        for y in range(alt.height):
            for x in range(alt.width):
                px=alt.getpixel((x,y))
                if px[3] and r.glow.getpixel((x,y))[3]==0:alt.putpixel((x,y),tuple(min(255,max(0,c+d)) for c,d in zip(px[:3],(10,2,-7)))+(255,))
        alt.save(ASSETS/'textures/entity/silent_miner_alt.png')
        r.glow.save(ASSETS/'textures/entity/silent_miner_alt_glowmask.png')
    finally:
        for k,v in before.items():
            if v is None:PALETTE.pop(k,None)
            else:PALETTE[k]=v

def sounds():
    root=ASSETS/'sounds/wild/silent_miner';root.mkdir(parents=True,exist_ok=True)
    frag=Path(__file__).parent/'immersion_silent_miner_fragments';frag.mkdir(exist_ok=True)
    cues={}
    for i,(name,duration) in enumerate((('action',.23),('alert',.35),('hurt',.28),('death',.56))):
        rng=random.Random(312+i);wave=[]
        for j in range(round(32000*duration)):
            t=j/32000;hz=(650,180,140,92)[i]
            env=min(1,t*400)*math.exp(-t*(25 if name=='action' else 7))
            v=.28*math.sin(2*math.pi*(hz*t-27*t*t))+.18*rng.uniform(-1,1)+.11*math.sin(2*math.pi*hz*1.83*t)
            wave.append(round(v*env*23000))
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(root/(name+'.ogg'))],input=struct.pack('<'+'h'*len(wave),*wave),check=True)
        key='wild.silent_miner.'+name;cues[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:wild/silent_miner/'+name,'attenuation_distance':16}]}
    (frag/'sounds.json').write_text(json.dumps(cues,indent=2)+'\n')
    for lang,values in [('en_us',['Pick strikes stone','Miner listens','Miner recoils','Miner falls']),('zh_cn',['镐击岩石','矿工静听','矿工受击','矿工倒下'])]:
        (frag/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.wild.silent_miner.'+n for n in ('action','alert','hurt','death')],values)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':miner();sounds()
