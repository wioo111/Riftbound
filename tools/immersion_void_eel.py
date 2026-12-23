"""Independent procedural rig, phase animation and original audio for Void Eel."""
from generate_far_rift_creatures import Rig,loop
from rig import ASSETS
from pathlib import Path
import json,math,struct,random,subprocess

def eel():
    r=Rig('void_eel',5.2,2.3,256)
    b=r.bone;box=r.box
    b('root',[0,6,0])
    b('head',[0,5,-5],'root')
    b('head_shell',[0,5,-5],'head')
    box('head_shell',[-3,3,-13],[6,5,9],'chitin')
    box('head_shell',[-2,7,-11],[4,2,6],'blue')
    for sign,n in [(-1,'left'),(1,'right')]:
        # Degenerate pinhole eyes, long articulated antennae.
        box('head_shell',[sign*2.5-.5,6,-12],[1,1,1],'joint')
        b('whisker_'+n,[sign*2,5,-12],'head_shell')
        box('whisker_'+n,[sign*2-.5,4.5,-20],[1,1,8],'vein',[0,sign*24,0])
        b('whisker_'+n+'_tip',[sign*4,5,-19],'whisker_'+n)
        box('whisker_'+n+'_tip',[sign*4-.5,4.5,-26],[1,1,8],'joint',[6,sign*8,0])
    for name,origin,size,pivot in [
        ('jaw',[-2,1,-14],[4,2,6],[0,3,-8]),
        ('jaw_up',[-2,7,-14],[4,2,6],[0,7,-8]),
        ('jaw_left',[-4,3,-14],[2,4,6],[-2,5,-8]),
        ('jaw_right',[2,3,-14],[2,4,6],[2,5,-8])]:
        b(name,pivot,'head_shell');box(name,origin,size,'slate')
        x,y,z=origin;box(name,[x+(size[0]-1)//2,y+(size[1]-1)//2,z-1],[1,1,2],'antler')
    idle={};draw={};snap={}
    parent='root'
    shells=['head_shell']
    for i in range(9):
        key='coil_'+str(i);z=-3+i*7
        wide=max(2,6-i//2)
        b(key,[0,5,z],parent);shell='segment_'+str(i);b(shell,[0,5,z],key);shells.append(shell)
        # Every third section opens a real notch; only two slim plates span its back.
        if i in (2,5,7):
            box(shell,[-wide/2,5-wide/2,z],[1,wide,6],'blue')
            box(shell,[wide/2-1,5-wide/2,z+1],[1,wide,6],'chitin')
            box(shell,[-1,5+wide/2-1,z],[2,1,5],'vein')
        else:
            box(shell,[-wide/2,5-wide/2,z],[wide,wide,7],'chitin' if i%2 else 'blue')
        fin='fin_'+str(i);b(fin,[0,5+wide/2,z],shell)
        box(fin,[-.5,5+wide/2,z+1],[1,2 if i>5 else 4,5],'crystal',[-13,0,0])
        # Sample at twice-tick cadence, with progressive phase delay down the chain.
        def wav(ticks,amp,freq):
            result={t:[round(amp*.25*math.sin(2*math.pi*t/ticks-i*.62+.3),4),
                         round(amp*math.sin(2*math.pi*t/ticks-i*.62)*freq,4),0] for t in range(0,ticks+1,1)}
            result[ticks]=result[0];return result
        idle[key]=wav(40,12,1);draw[key]=wav(15,5,.8);snap[key]=wav(10,15,1)
        idle[fin]=loop(40,[0,0,-4],[0,0,7],[0,0,-9])
        draw[fin]=loop(15,[0,0,-10],[0,0,12]);snap[fin]=loop(10,[0,0,0],[0,0,21])
        parent=key
    z=60
    b('tail_fin',[0,5,z],parent);box('tail_fin',[-.5,1,z],[1,8,7],'crystal',[8,0,0])
    idle['tail_fin']=loop(40,[0,-12,0],[0,17,0],[0,-22,0])
    draw['tail_fin']=loop(15,[0,-5,0],[0,5,0]);snap['tail_fin']=loop(10,[0,-20,0],[0,20,0])
    for n in ('left','right'):
        sign=-1 if n=='left' else 1
        for suffix,lag in [('',4),('_tip',10)]:
            idle['whisker_'+n+suffix]=loop(40,[0,0,0],[3,sign*lag,0],[-4,-sign*lag,0])
            draw['whisker_'+n+suffix]=loop(15,[0,0,0],[4,sign*lag,0]);snap['whisker_'+n+suffix]=loop(10,[0,0,0],[-6,-sign*lag,0])
    for n,angle in [('jaw',[32,0,0]),('jaw_up',[-28,0,0]),('jaw_left',[0,-31,0]),('jaw_right',[0,31,0])]:
        idle[n]=loop(40,[0,0,0],[angle[0]*.05,angle[1]*.05,0])
        draw[n]=loop(15,angle,angle);snap[n]=loop(10,angle,[0,0,0])
    # Body shells scale separately from the hierarchical spine; each later shell remains visible until its own window.
    enter={};leave={}
    for i,n in enumerate(shells+['tail_fin']):
        start=i*2;stop=min(28,start+6);small=[.02,.02,.02] if i<8 else [.48,.48,.48]
        normal=[1,1,1]
        enter[n+'.scale']={0:normal,start:normal,stop:small,28:small}
        leave[n+'.scale']={0:small,start:small,stop:normal,28:normal}
        # Avoid key collision when start or stop sits at an endpoint.
        enter[n+'.scale'][0]=normal;leave[n+'.scale'][0]=small
    r.clip('lurk',40,idle);r.clip('draw',15,draw);r.clip('snap',10,snap)
    r.clip('rift_enter',28,enter,False);r.clip('rift_leave',28,leave,False)
    # Transparent thin fin material and faint localized emissive seams only.
    for name,bone in r.bones.items():
        if not(name.startswith('fin_') or name=='tail_fin'):continue
        for c in bone['cubes']:
            u,v=c['uv'];w,h,d=c['size']
            for y in range(v,v+h+d):
                for x in range(u,u+2*(w+d)):
                    px=r.texture.getpixel((x,y))
                    if px[3]:r.texture.putpixel((x,y),(*px[:3],105 if (x+y)%3 else 155))
    r.output()
    geo=ASSETS/'geo/void_eel.geo.json';data=json.loads(geo.read_text());g=data['minecraft:geometry'][0];g['description']['identifier']='geometry.void_eel_alt'
    for bone in g['bones']:
        if bone['name'].startswith('whisker_') and bone['name'].endswith('_tip'):bone['cubes'][0]['rotation'][1]*=1.4
        if bone['name']=='tail_fin':bone['cubes'][0]['rotation'][0]=-10
    (ASSETS/'geo/void_eel_alt.geo.json').write_text(json.dumps(data,indent=2)+'\n')
    r.texture.save(ASSETS/'textures/entity/void_eel_alt.png');r.glow.save(ASSETS/'textures/entity/void_eel_alt_glowmask.png')

def sounds():
    root=ASSETS/'sounds/riftlife/void_eel';root.mkdir(parents=True,exist_ok=True)
    frag=Path(__file__).parent/'immersion_void_eel_fragments';frag.mkdir(exist_ok=True)
    cues={}
    names=('glide','open','snap','rift','hurt','death')
    for i,(name,duration) in enumerate(zip(names,(.91,.26,.18,.58,.28,.75))):
        rng=random.Random(307+i);wave=[]
        for j in range(round(duration*32000)):
            t=j/32000;hz=(98,355,245,124,340,78)[i]
            env=min(1,t*(13 if name in ('glide','rift','death') else 260))*math.exp(-t*(3 if name in ('glide','death') else 10))
            v=.28*math.sin(2*math.pi*(hz*t+36*t*t))+.1*math.sin(2*math.pi*hz*1.47*t)+.08*rng.uniform(-1,1)
            wave.append(round(v*env*22000))
        subprocess.run(['ffmpeg','-v','error','-y','-f','s16le','-ar','32000','-ac','1','-i','-','-map_metadata','-1','-fflags','+bitexact','-flags:a','+bitexact','-c:a','libvorbis',str(root/(name+'.ogg'))],input=struct.pack('<'+'h'*len(wave),*wave),check=True)
        key='rift.void_eel.'+name;cues[key]={'subtitle':'subtitles.riftstrata.'+key,'sounds':[{'name':'riftstrata:riftlife/void_eel/'+name,'attenuation_distance':16}]}
    (frag/'sounds.json').write_text(json.dumps(cues,indent=2)+'\n')
    for lang,names2 in [('en_us',['Void eel glides','Void eel opens jaws','Void eel snaps','Void eel fades into rift','Void eel hurt','Void eel dies']),('zh_cn',['虚空鳗低吟','虚空鳗张颚','虚空鳗合颚','虚空鳗隐入裂隙','虚空鳗受伤','虚空鳗死亡'])]:
        (frag/(lang+'.json')).write_text(json.dumps(dict(zip(['subtitles.riftstrata.rift.void_eel.'+n for n in names],names2)),ensure_ascii=False,indent=2)+'\n')
if __name__=='__main__':eel();sounds()
