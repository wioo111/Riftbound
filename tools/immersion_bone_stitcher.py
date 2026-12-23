"""Original asymmetrical Bone Stitcher, actual uneven skeleton, authored weight and collision timing."""
from generate_far_rift_creatures import Rig,PALETTE,loop
from rig import ASSETS,save
from pathlib import Path
import json,math,random,struct,subprocess,copy

def stitcher():
    materials={'stitch_chalk':'b6b0a0','stitch_old':'897b66','stitch_seam':'423d39','stitch_thread':'70443c','stitch_dark':'514c48'}
    before={k:PALETTE.get(k) for k in materials};PALETTE.update(materials)
    try:
        r=Rig('bone_stitcher',2.2,3.0,256)
        b=r.bone;box=r.box
        b('root',[0,0,0]);b('body',[0,8,0],'root')
        # Central spine but genuine exposed cage voids. Uneven sources and hand-stitched seams.
        box('body',[-2,7,-8],[4,6,18],'stitch_dark',[0,0,-9])
        box('body',[-5,9,-8],[4,5,7],'stitch_chalk',[0,0,-14])
        box('body',[2,6,-6],[5,5,9],'stitch_old',[0,0,13])
        box('body',[-4,8,5],[8,4,6],'stitch_old',[6,0,0])
        for i,z in enumerate((-6,-2,2,6)):
            n='rib_'+str(i);x=-3 if i%2==0 else 3
            b(n,[x,11,z],'body')
            # Backward-facing rib splinters protrude in alternating directions with a real gap.
            box(n,[x-1,10,z],[2,7-i//2,2],'stitch_chalk',[(-33 if i%2==0 else 42),0,(-19 if i%2==0 else 26)])
            box(n,[x-1,9,z-1],[2,1,5],'stitch_old',[0,0,(-9 if i%2 else 17)])
            box(n,[x-1,10,z-1],[2,1,1],'stitch_thread')
        for z in (-5,1,7):
            box('body',[-3,12,z],[6,1,1],'stitch_thread',[0,0,12 if z%2 else -12])
        b('head',[0,9,-8],'body')
        box('head',[-4,7,-13],[7,6,6],'stitch_old',[4,0,0])
        # Left chalk skull fragment and right horn-bearing source; no ordinary dog muzzle.
        box('head',[-5,9,-15],[4,5,5],'stitch_chalk',[0,0,-13])
        box('head',[1,8,-14],[4,4,6],'stitch_dark',[0,0,12])
        box('head',[2,11,-10],[2,6,2],'stitch_chalk',[28,0,24])
        box('head',[-3,10,-16],[1,1,1],'stitch_dark')
        box('head',[-2,7,-15],[1,3,1],'stitch_old')
        b('jaw',[0,8,-11],'head');box('jaw',[-3,5,-16],[6,2,6],'stitch_chalk',[0,0,7])
        box('jaw',[-3,5,-16],[1,3,2],'stitch_old',[0,0,-18]);box('jaw',[2,5,-15],[1,2,1],'stitch_chalk')
        # Independent foot roots let the shoulder rise on one side without faking identical limbs.
        specs=[('long_front',-4,13,-5,2,'stitch_chalk'),('short_front',4,7,-5,4,'stitch_old'),
               ('rear_peg',-3,8,7,2,'stitch_old'),('rear_bowed',4,10,7,3,'stitch_chalk')]
        for n,x,top,z,w,mat in specs:
            b(n,[x,top,z],'root')
            mid=top//2
            box(n,[x-w/2,mid,z-1],[w,top-mid+1,2],mat,[15 if n=='rear_bowed' else -7,0,0])
            b(n+'_shin',[x,mid,z],n)
            box(n+'_shin',[x-w/2,1,z-1],[w,mid,2],'stitch_dark' if n=='rear_peg' else mat,
                [-11 if n=='rear_bowed' else 6,0,0])
            box(n+'_shin',[x-w/2,0,z-2],[w,2,4],mat)
            box(n+'_shin',[x-w/2,mid-1,z-1],[w,1,2],'stitch_thread')
        # An unused third forelimb hangs from left side, broken short at an asymmetric seam.
        b('residual',[-5,10,-1],'body')
        box('residual',[-7,4,-2],[2,7,2],'stitch_chalk',[0,0,22])
        b('residual_tip',[-6,4,-1],'residual')
        box('residual_tip',[-7,2,-2],[2,3,2],'stitch_old',[27,0,-13])
        b('residual_claw',[-6,3,-1],'residual_tip')
        box('residual_claw',[-9,3,-2],[4,1,2],'stitch_chalk',[0,0,-18])
        box('residual_claw',[-9,2,-3],[1,2,1],'stitch_old',[0,0,13])
        box('residual',[-7,9,-2],[2,1,2],'stitch_thread')
        b('tail_stub',[0,10,9],'body');box('tail_stub',[-1,9,9],[2,2,4],'stitch_chalk',[-24,0,0])
        zero=[0,0,0]
        r.clip('idle',50,{'body':loop(50,[3,0,-4],[3,0,-4]),'head':loop(50,zero,[4,-3,0]),
                           'residual':loop(50,zero,[0,0,3],[0,0,-4])})
        r.clip('crouch',44,{'body':loop(44,[4,0,-5],[4,0,-5]),'head':loop(44,[12,0,0],[12,0,0]),
                            'residual':loop(44,[0,0,-4],[0,0,-4])})
        # Long side bears weight, short side catches up with a distinct late extra hitch.
        tracks={
            'body':{0:[4,0,-7],5:[5,2,-8],11:[-3,-3,8],15:[0,0,5],21:[7,3,-5],25:[3,0,-2],30:[4,0,-7]},
            'body.position':{0:[0,0,0],5:[0,.45,0],11:[0,-.3,0],15:[0,.3,0],21:[0,-.4,0],25:[0,.15,0],30:[0,0,0]},
            'long_front':{0:zero,6:[27,0,0],13:[-14,0,0],19:[-7,0,0],30:zero},
            'short_front':{0:zero,6:[-11,0,0],11:[24,0,0],15:[-14,0,0],19:[15,0,0],23:[-7,0,0],30:zero},
            'rear_peg':{0:zero,7:[-12,0,0],15:[19,0,0],24:[-7,0,0],30:zero},
            'rear_bowed':{0:zero,7:[25,0,0],15:[-16,0,0],22:[7,0,0],30:zero},
            'residual':{0:zero,7:[16,0,-12],12:[-25,-5,10],19:[22,0,-4],26:[-9,3,8],30:zero},
            'residual_tip':{0:zero,8:[13,0,0],14:[-29,0,0],21:[25,0,0],30:zero},
            'tail_stub':loop(30,zero,[0,9,0],[0,-11,0])}
        for i,(n,*_) in enumerate(specs):tracks[n+'_shin']=loop(30,zero,[max(5,14-i*2),0,0],[5,0,0])
        r.clip('walk',30,tracks)
        r.clip('weight_shift',13,{'body':{0:[4,0,-5],7:[-5,0,-16],13:[-13,0,-12]},
             'body.position':{0:zero,7:[-.6,-.4,0],13:[-1,.3,-.4]},'head':{0:zero,7:[-12,0,4],13:[-19,0,0]},
             'residual':{0:zero,8:[-18,0,9],13:[-24,0,12]},'long_front':{0:zero,7:[16,0,0],13:[24,0,0]},
             'short_front':{0:zero,7:[-18,0,0],13:[-24,0,0]}},False)
        r.clip('pounce',12,{'body':loop(12,[-13,0,-12],[10,0,7]),'body.position':loop(12,[-1,.3,-.4],[0,1,0]),
             'head':loop(12,[-19,0,0],[6,0,0]),'jaw':loop(12,[24,0,0],zero),
             'long_front':loop(12,[20,0,0],[-28,0,0]),'short_front':loop(12,[-20,0,0],[31,0,0]),
             'rear_peg':loop(12,zero,[22,0,0]),'rear_bowed':loop(12,zero,[31,0,0]),
             'residual':loop(12,[-24,0,12],[34,0,-18]),'residual_tip':loop(12,zero,[-20,0,0])})
        r.clip('stumble',12,{'body':{0:[8,0,7],3:[14,0,19],7:[-2,0,-13],12:[4,0,-5]},
             'body.position':{0:zero,3:[.7,-1,0],7:[-.4,.2,0],12:zero},
             'long_front':{0:zero,3:[-33,0,0],7:[22,0,0],12:zero},
             'short_front':{0:zero,3:[31,0,0],7:[-24,0,0],12:zero},
             'residual':{0:[22,0,-8],3:[-34,0,15],7:[27,0,-11],12:zero},
             'residual_tip':{0:zero,4:[-36,0,0],8:[25,0,0],12:zero}},False)
        r.clip('hurt',8,{'body':{0:zero,2:[-12,0,12],8:zero},'head':{0:zero,3:[-15,0,0],8:zero},
             'residual':{0:zero,2:[-18,0,22],8:zero}},False)
        r.clip('death',19,{'root':{0:zero,7:[0,0,-24],19:[0,0,-88]},'root.position':{0:zero,19:[0,1,0]},
             'residual':{0:zero,7:[22,0,-10],19:[-24,0,12]},'head':{0:zero,7:[-9,0,0],19:[15,0,0]}},False)
        r.clip('attack',20,{'jaw':{0:zero,4:[32,0,0],12:[6,0,0],20:zero},'head':{0:zero,4:[20,0,0],20:zero}},False)
        r.clip('listen',13,{'body':{0:zero,7:[-12,0,-12],13:zero},'head':{0:zero,7:[-9,0,0],13:zero}},False)
        r.clip('action',17,{'body':{0:zero,6:[-9,0,8],17:zero},'residual':{0:zero,6:[20,0,18],17:zero}},False)
        # Measured actual cuboid floor corrections, no runtime geometry solver.
        floor=json.loads(Path(__file__).with_name('immersion_bone_stitcher_grounding.json').read_text())
        r.animations['death_alt']=copy.deepcopy(r.animations['death'])
        for name,tracks2 in floor.items():
            tracks2={'root':tracks2} if name.startswith('death') else tracks2
            for bone,frames in tracks2.items():
                r.animations[name]['bones'].setdefault(bone,{})['position']={str(int(t)/20):v for t,v in frames.items()}
        save('geo/bone_stitcher.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{
            'identifier':'geometry.bone_stitcher','texture_width':256,'texture_height':256,'visible_bounds_width':3,
            'visible_bounds_height':2.2,'visible_bounds_offset':[0,.7,0]},'bones':list(r.bones.values())}]})
        save('animations/bone_stitcher.animation.json',{'format_version':'1.8.0','animations':r.animations})
        r.texture.save(ASSETS/'textures/entity/bone_stitcher.png')
        # Mirrored residual assembly, with the same physically grounded four load-bearing foot roots.
        d=json.loads((ASSETS/'geo/bone_stitcher.geo.json').read_text());g=d['minecraft:geometry'][0]
        g['description']['identifier']='geometry.bone_stitcher_alt'
        for bone in g['bones']:
            if bone['name'] not in ('residual','residual_tip','residual_claw','rib_3'):continue
            bone['pivot'][0]*=-1
            for c in bone['cubes']:
                c['origin'][0]=-c['origin'][0]-c['size'][0]
                if 'pivot' in c:c['pivot'][0]*=-1
                if 'rotation' in c:c['rotation'][1]*=-1;c['rotation'][2]*=-1
        (ASSETS/'geo/bone_stitcher_alt.geo.json').write_text(json.dumps(d,indent=2)+'\n')
        alt=r.texture.copy()
        for y in range(alt.height):
            for x in range(alt.width):
                px=alt.getpixel((x,y))
                if px[3]:alt.putpixel((x,y),tuple(min(255,max(0,c+d)) for c,d in zip(px[:3],(6,-1,-9)))+(255,))
        alt.save(ASSETS/'textures/entity/bone_stitcher_alt.png')
    finally:
        for k,v in before.items():
            if v is None:PALETTE.pop(k,None)
            else:PALETTE[k]=v

def sounds():
    root=ASSETS/'sounds/wild/bone_stitcher';root.mkdir(parents=True,exist_ok=True)
    frag=Path(__file__).parent/'immersion_bone_stitcher_fragments';frag.mkdir(exist_ok=True)
    entries={};names=('action','alert','hurt','death')
    for i,(name,duration) in enumerate(zip(names,(.32,.46,.25,.67))):
        rng=random.Random(323+i);wave=[]
        for j in range(round(duration*32000)):
            t=j/32000;hz=(330,108,186,87)[i]
            # Double knocking pulses of different pitch/decay; alert stretches into a creaking fiber pulse.
            env=min(1,t*(24 if name=='alert' else 430))*math.exp(-t*(7 if name=='alert' else 15))
            if name=='action' and t>.13:env+=.58*min(1,(t-.13)*420)*math.exp(-(t-.13)*23)
            v=.27*math.sin(2*math.pi*(hz*t+37*t*t))+.12*math.sin(2*math.pi*hz*2.27*t)+.13*rng.uniform(-1,1)
            wave.append(round(v*env*22500))
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(root/(name+'.ogg'))],input=struct.pack('<'+'h'*len(wave),*wave),check=True)
        key='wild.bone_stitcher.'+name;entries[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:wild/bone_stitcher/'+name,'attenuation_distance':15}]}
    (frag/'sounds.json').write_text(json.dumps(entries,indent=2)+'\n')
    for lang,values in [('en_us',['Loose bones collide','Stitches strain','Bone stitcher reels','Stitched skeleton collapses']),('zh_cn',['骨节错撞','缝线绷紧','缝骨兽受击','缝骨兽崩倒'])]:
        (frag/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.wild.bone_stitcher.'+n for n in names],values)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':stitcher();sounds()
