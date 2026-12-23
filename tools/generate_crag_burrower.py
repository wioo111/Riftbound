"""Editable original #318 segmented shovel-limbed burrower rig, UV, animation and sounds."""
from pathlib import Path
import math, array, random, tempfile, wave, subprocess
from generate_far_rift_creatures import Rig,loop
from rig import ASSETS,save

def art():
    r=Rig('crag_burrower',2.8,1.7,256)
    r.bone('root',[0,0,0])
    r.bone('thorax',[0,4,-4],'root')
    r.box('thorax',[-5,2,-8],[10,7,10],'slate')
    r.box('thorax',[-4,7,-10],[8,3,8],'shard')
    r.box('thorax',[-6,3,-7],[2,5,7],'shard',[0,0,-12])
    r.box('thorax',[4,3,-7],[2,5,7],'shard',[0,0,12])
    r.bone('head',[0,4,-8],'thorax')
    r.box('head',[-3,2,-12],[6,5,5],'joint')
    r.box('head',[-2,3,-15],[4,3,4],'slate')
    r.bone('drill',[0,4,-14],'head')
    r.box('drill',[-2,2,-17],[4,4,3],'shard')
    r.box('drill',[-1,3,-19],[2,2,2],'vein')
    # Small recessed eyes, not a glowing monster face.
    for sign in (-1,1):
        r.box('head',[min(sign*2,sign*3),5,-12],[1,1,1],'eye')
    prev='thorax'
    for i,(z,w,h,d) in enumerate([(1,8,6,5),(5,7,5,5),(9,6,5,5),(13,5,4,5),(17,4,3,4)]):
        name=f'abdomen_{i}';r.bone(name,[0,4,z],prev)
        r.box(name,[-w//2,2,z],[w,h,d],'chitin')
        r.box(name,[-w//2,2+h-2,z],[w,2,2],'slate')
        r.box(name,[-w//2+1,2+h-1,z+1],[w-2,1,2],'vein')
        prev=name
    r.bone('tail',[0,3,20],prev);r.box('tail',[-1,2,20],[2,2,4],'joint')
    walk={'thorax.position':loop(18,[0,0,0],[0,.35,0]),'head':loop(18,[0,0,0],[3,2,0])}
    idle={'thorax.position':loop(45,[0,0,0],[0,.18,0]),'drill':loop(45,[0,0,0],[0,0,8])}
    dig={'root.position':{0:[0,0,0],3:[0,-.4,0],6:[0,0,0],9:[0,-.4,0],12:[0,0,0]}}
    emerge={'root.position':{0:[0,-1,0],3:[0,1,0],6:[0,0,0]}}
    for sign,label in [(-1,'left'),(1,'right')]:
        r.bone(label+'_arm',[sign*4,5,-6],'thorax')
        r.box(label+'_arm',[min(sign*4,sign*8),3,-9],[4,5,6],'joint',[0,sign*12,0])
        r.bone(label+'_shovel',[sign*7,4,-8],label+'_arm')
        # A broad concave scalloped spade blade and tapered cutting edge.
        r.box(label+'_shovel',[min(sign*5,sign*10),1,-15],[5,4,7],'slate',[0,sign*14,0])
        r.box(label+'_shovel',[min(sign*6,sign*11),0,-18],[5,2,4],'shard',[0,sign*12,0])
        for i in range(3):
            r.box(label+'_shovel',[min(sign*(6+i),sign*(7+i)),0,-19+i],[1,2,2],'vein',[0,sign*10,0])
        walk[label+'_arm']=loop(18,[0,0,0],[12*sign,0,0],[-12*sign,0,0])
        walk[label+'_shovel']=loop(18,[0,0,0],[-4*sign,0,0],[4*sign,0,0])
        # Alternating digging stroke, with opposite phase in the other arm.
        if sign==-1:
            dig[label+'_arm']={0:[-25,0,0],3:[32,4,0],6:[-12,0,0],9:[-24,0,0],12:[-25,0,0]}
            dig[label+'_shovel']={0:[-18,0,0],3:[31,0,0],6:[9,0,0],9:[-8,0,0],12:[-18,0,0]}
        else:
            dig[label+'_arm']={0:[-12,0,0],3:[-24,0,0],6:[-25,0,0],9:[32,-4,0],12:[-12,0,0]}
            dig[label+'_shovel']={0:[9,0,0],3:[-8,0,0],6:[-18,0,0],9:[31,0,0],12:[9,0,0]}
        emerge[label+'_arm']={0:[24,0,0],3:[-28,0,sign*10],6:[0,0,0]}
        emerge[label+'_shovel']={0:[25,0,0],3:[-25,0,0],6:[0,0,0]}
        for i,z in enumerate((1,6,11)):
            n=f'{label}_leg_{i}';r.bone(n,[sign*3,3,z],f'abdomen_{i}')
            r.box(n,[min(sign*3,sign*5),1,z-1],[2,3,2],'chitin',[0,0,sign*15])
            r.box(n,[min(sign*4,sign*6),0,z-1],[2,1,2],'joint')
            walk[n]=loop(18,[0,0,sign*6],[15*sign*(-1)**i,0,0],[-15*sign*(-1)**i,0,0])
            dig[n]=loop(12,[0,0,sign*12],[6*sign,0,sign*18],[-6*sign,0,sign*9])
    for i in range(5):
        n=f'abdomen_{i}'
        walk[n]=loop(18,[0,0,0],[0,3+i,0],[0,-3-i,0])
        idle[n]=loop(45,[0,0,0],[1,0,0])
        dig[n]={0:[0,0,0],3:[6-i,0,0],6:[-3-i,0,0],9:[2+i,0,0],12:[0,0,0]}
        emerge[n]={0:[8-i,0,0],3:[-7+i,0,0],6:[0,0,0]}
    r.clip('burrower.idle',45,idle)
    r.clip('burrower.move',18,walk)
    r.clip('burrower.dig',12,dig)
    r.clip('burrower.emerge',6,emerge,False)
    warn={'head':{0:[0,0,0],5:[-12,0,0],12:[-20,0,0]},
          'drill':{0:[0,0,0],5:[0,0,40],12:[0,0,115]}}
    dash={'head':{0:[-20,0,0],2:[9,0,0],5:[6,0,0]},'drill':{0:[0,0,0],2:[0,0,100],5:[0,0,200]}}
    recover={'head':{0:[6,0,0],8:[10,0,0],18:[0,0,0]}}
    hurt={'thorax':{0:[0,0,0],3:[-7,0,9],8:[0,0,0]},'head':{0:[0,0,0],3:[9,0,0],8:[0,0,0]}}
    death={'root':{0:[0,0,0],7:[0,0,34],16:[0,0,76]},'thorax':{0:[0,0,0],7:[0,0,9],16:[0,0,14]}}
    for sign,l in [(-1,'left'),(1,'right')]:
        warn[l+'_arm']={0:[0,0,0],5:[-16,0,0],12:[-27,0,0]}
        dash[l+'_arm']={0:[-27,0,0],2:[24,0,sign*7],5:[10,0,0]}
        recover[l+'_arm']={0:[10,0,0],8:[4,0,0],18:[0,0,0]}
        hurt[l+'_shovel']={0:[0,0,0],3:[12*sign,0,0],8:[0,0,0]}
        death[l+'_arm']={0:[0,0,0],7:[0,0,sign*12],16:[0,0,sign*32]}
    for i in range(5):
        n=f'abdomen_{i}';warn[n]={0:[0,0,0],12:[-3+i,0,0]}
        dash[n]={0:[0,0,0],2:[7-i,0,0],5:[2,0,0]}
        recover[n]={0:[2,0,0],8:[-3,0,0],18:[0,0,0]}
        death[n]={0:[0,0,0],7:[i+2,0,0],16:[i+6,2,0]}
    for name,ticks,tracks in [('warning',12,warn),('dash',5,dash),('recover',18,recover),('hurt',8,hurt),('death',16,death)]:
        r.clip('burrower.'+name,ticks,tracks,False)
    save('geo/crag_burrower.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.crag_burrower','texture_width':256,'texture_height':256,'visible_bounds_width':2.8,'visible_bounds_height':1.7,'visible_bounds_offset':[0,.45,0]},'bones':list(r.bones.values())}]})
    save('animations/crag_burrower.animation.json',{'format_version':'1.8.0','animations':r.animations})
    r.texture.save(ASSETS/'textures/entity/crag_burrower.png');r.glow.save(ASSETS/'textures/entity/crag_burrower_glowmask.png')
    # Stable independent mottled mineral chitin variation; mesh and UV unchanged.
    alt=r.texture.copy()
    for y in range(256):
        for x in range(256):
            p=alt.getpixel((x,y))
            if p[3] and p[2]>p[0]+3:alt.putpixel((x,y),(min(255,int(p[0]*1.22)),min(255,int(p[1]*1.04)),int(p[2]*.89),p[3]))
    alt.save(ASSETS/'textures/entity/crag_burrower_ochre.png');r.glow.save(ASSETS/'textures/entity/crag_burrower_ochre_glowmask.png')

def sounds():
    rate=24000
    for name,duration,pulses,grit in [('dig',.49,[(0,92),(.22,72)],.92),('emerge',.55,[(.02,115),(.16,94),(.33,180)],.63),('warn',.54,[(.02,68),(.25,92)],.7),('hurt',.34,[(0,132),(.09,83)],.48),('death',.83,[(0,64),(.27,77),(.58,102)],.56)]:
        rng=random.Random(318+len(name));out=array.array('h');slow=0.
        for i in range(round(rate*duration)):
            t=i/rate;noise=rng.uniform(-1,1);slow=.94*slow+.06*noise
            tone=sum(math.exp(-(t-start)*16)*(math.sin(2*math.pi*f*(t-start))+.3*math.sin(2*math.pi*f*2.13*(t-start))) for start,f in pulses if t>=start)
            fade=min(1,t/.01)*min(1,(duration-t)/.05)
            v=(slow*grit*3+.2*(noise-slow)*grit+.31*tone)*fade
            out.append(round(max(-1,min(1,v))*22000))
        with tempfile.TemporaryDirectory() as tmp:
            wav=Path(tmp)/'sound.wav'
            with wave.open(str(wav),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4','-serial_offset','318','-fflags','+bitexact',str(ASSETS/'sounds/entity'/f'crag_burrower_{name}.ogg')],check=True)
if __name__=='__main__':
    art();sounds()
