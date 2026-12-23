"""Editable original #320 translucent blood-sac, six-leg gait and procedural voice."""
from pathlib import Path
import math,array,random,tempfile,wave,subprocess
from generate_far_rift_creatures import Rig,loop
from rig import ASSETS,save

def art():
    r=Rig('blood_sac_crawler',2.25,1.4,256)
    r.bone('root',[0,0,0])
    r.bone('thorax',[0,4,-2],'root')
    r.box('thorax',[-2,2,-5],[4,4,5],'chitin')
    r.bone('head',[0,4,-5],'thorax')
    r.box('head',[-1,3,-8],[2,2,3],'joint')
    r.box('head',[-.5,2,-9],[1,1,2],'joint')
    r.bone('sac',[0,6.5,3],'thorax')
    r.bone('inner_pulse',[0,6.5,4],'sac')
    membrane=[];skin=[];interior=[]
    def region(bone,origin,size,color,group,rot=None):
        r.box(bone,origin,size,color,rot)
        u,v=r.bones[bone]['cubes'][-1]['uv'];w,h,d=size
        group.append((u,v,2*(w+d),h+d,origin,size))
    # A pendent, bulbous abdomen traced in five elliptical longitudinal stations.
    # Actual outer skin is translucent and a dark pulse organ lies inside it.
    for z,d,w,h,cy in [(0,3,6,6,6.5),(3,3,9,8,6.5),(6,3,10,9,6.5),(9,3,8,7,6.5),(12,2,5,5,6.5)]:
        bands=[-1,-.7,-.25,.25,.7,1]
        ys=[round(cy+h*.5*t) for t in bands]
        for i in range(5):
            m=(bands[i]+bands[i+1])*.5
            if ys[i+1]==ys[i]:continue
            wd=max(2,round(w*math.sqrt(1-m*m)))//2*2
            region('sac',[-wd//2,ys[i],z],[wd,ys[i+1]-ys[i],d],'blue',membrane)
    region('inner_pulse',[-2,4,4],[4,4,6],'vein',interior)
    region('inner_pulse',[-1,5,2],[2,2,2],'vein',interior)
    region('thorax',[-2,5,-4],[4,1,4],'chitin',skin)
    for sign in (-1,1):
        r.box('head',[min(sign,sign*2),4,-7],[1,1,1],'eye')
    idle={'sac.scale':loop(42,[1,1,1],[1.045,.96,1.055]),'inner_pulse.scale':loop(42,[1,1,1],[.9,1.14,1.08]),
          'sac.position':loop(42,[0,0,0],[0,.15,0]),'head':loop(42,[0,0,0],[3,4,0])}
    tense={'sac.scale':{0:[1,1,1],3:[.88,.83,.9],6:[.9,.86,.94]},
           'inner_pulse.scale':{0:[1,1,1],3:[.82,.8,.85],6:[.9,.83,.9]},
           'head':{0:[0,0,0],3:[-15,0,0],6:[-8,0,0]}}
    forage={'head':loop(24,[0,0,0],[24,0,0]),'sac.scale':loop(24,[1,1,1],[1.03,.98,1.04]),
            'inner_pulse.scale':loop(24,[1,1,1],[.95,1.08,.97])}
    moves={}
    for kind,ticks,amp in [('walk',20,16),('climb',16,20),('flee',12,32)]:
        moves[kind]={'thorax.position':loop(ticks,[0,0,0],[0,.35,0]),
                     'sac':{0:[-4,0,0],ticks//4:[-2,0,6],ticks//2:[4,0,0],ticks*3//4:[2,0,-6],ticks:[-4,0,0]},
                     'sac.scale':loop(ticks,[1,1,1],[.98,1.035,1.02]),
                     'inner_pulse.scale':loop(ticks,[1,1,1],[1.05,.94,1.02])}
        if kind=='climb':moves[kind]['root']=loop(ticks,[-30,0,0],[-34,0,0])
    hurt={'thorax':{0:[0,0,0],3:[-12,0,8],8:[0,0,0]},'sac.scale':{0:[1,1,1],3:[.83,.81,.88],8:[1,1,1]}}
    death={'root':{0:[0,0,0],5:[0,0,21],16:[6,0,74]},'sac.scale':{0:[1,1,1],7:[.9,.82,.9],16:[.72,.66,.78]},
           'inner_pulse.scale':{0:[1,1,1],8:[.82,.82,.81],16:[.6,.6,.6]}}
    for side,n in [(-1,'left'),(1,'right')]:
        for i,(z,label) in enumerate([(-4,'front'),(-1,'middle'),(3,'rear')]):
            leg=n+'_'+label;shin=leg+'_shin'
            spread=(-20,5,26)[i]
            r.bone(leg,[side*2,4,z],'thorax')
            r.bones[leg]['rotation']=[0,-side*spread,0]
            region(leg,[min(side*2,side*8),4,z-1],[6,1,2],'chitin',skin)
            r.bone(shin,[side*7,4,z],leg)
            region(shin,[min(side*7,side*8),0,z-1],[1,5,2],'joint',skin,[0,0,side*14])
            region(shin,[min(side*8,side*10),0,z-1],[2,1,2],'chitin',skin)
            tripod=side*(-1)**i
            for kind,ticks,amp in [('walk',20,16),('climb',16,20),('flee',12,32)]:
                a=amp*tripod
                moves[kind][leg]=loop(ticks,[0,0,0],[0,a,side*9],[0,-a,-side*5])
                moves[kind][shin]=loop(ticks,[0,0,0],[max(0,a*.5),0,side*8],[max(0,-a*.5),0,-side*4])
            forage[leg]=loop(24,[0,0,0],[0,0,side*3])
            tense[leg]={0:[0,0,0],3:[0,0,side*11],6:[0,0,side*6]}
            hurt[leg]={0:[0,0,0],3:[0,8*side,side*20],8:[0,0,0]}
            death[leg]={0:[0,0,0],7:[0,0,side*-22],16:[0,0,side*-52]}
            death[shin]={0:[0,0,0],7:[-10,0,side*9],16:[-28,0,side*25]}
    # Paint sac membrane with irregular branching capillaries and dark crimson gradient.
    def paint(group,mode,alternate=False):
        for u,v,w,h,origin,size in group:
            ox,oy,oz=origin
            for j in range(h):
                for i in range(w):
                    p=r.texture.getpixel((u+i,v+j))
                    if not p[3]:continue
                    shade=((i*3+j*5+i*j)%13)-6
                    if mode=='membrane':
                        x=ox+i%max(1,size[0]);z=oz+j%max(1,size[2])
                        vessel=abs(math.sin(x*.95+z*.49)+.4*math.sin(z*.81-x*.23))<.22
                        rim=(j==0 or i%max(1,size[0])==0)
                        col=(91+28*vessel+19*rim,20+7*vessel,35+13*vessel)
                        alpha=196 if vessel or rim else 128
                        if alternate:col=(col[0]+12,max(0,col[1]-3),col[2]+15)
                        r.texture.putpixel((u+i,v+j),tuple(max(0,min(255,c+shade)) for c in col)+(alpha,))
                        if vessel:r.glow.putpixel((u+i,v+j),(125,24,48,70))
                    elif mode=='core':
                        r.texture.putpixel((u+i,v+j),(153+shade,26+shade//2,57+shade,255))
                        if (i+j)%3==0:r.glow.putpixel((u+i,v+j),(166,24,44,125))
                    else:r.texture.putpixel((u+i,v+j),(45+shade,20+shade//2,28+shade,255))
    paint(membrane,'membrane');paint(interior,'core');paint(skin,'skin')
    for name,ticks,tracks,repeating in [('idle',42,idle,True),('walk',20,moves['walk'],True),('climb',16,moves['climb'],True),
      ('flee',12,moves['flee'],True),('tense',6,tense,False),('forage',24,forage,True),('hurt',8,hurt,False),('death',16,death,False)]:
        r.clip('blood_sac_crawler.'+name,ticks,tracks,repeating)
    save('geo/blood_sac_crawler.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.blood_sac_crawler','texture_width':256,'texture_height':256,'visible_bounds_width':2.25,'visible_bounds_height':1.4,'visible_bounds_offset':[0,.35,0]},'bones':list(r.bones.values())}]})
    save('animations/blood_sac_crawler.animation.json',{'format_version':'1.8.0','animations':r.animations})
    r.texture.save(ASSETS/'textures/entity/blood_sac_crawler.png');r.glow.save(ASSETS/'textures/entity/blood_sac_crawler_glowmask.png')
    paint(membrane,'membrane',alternate=True)
    r.texture.save(ASSETS/'textures/entity/blood_sac_crawler_violet.png');r.glow.save(ASSETS/'textures/entity/blood_sac_crawler_violet_glowmask.png')
def sounds():
    rate=24000
    for name,duration,pulses,noise_amp in [('pulse',.56,[(0,55),(.21,70)],.1),('feet',.26,[(0,220),(.09,280),(.15,190)],.65),('tense',.31,[(0,95),(.10,125)],.4),('forage',.41,[(0,76),(.16,108)],.34),('hurt',.32,[(0,130),(.09,92)],.48),('death',.62,[(0,61),(.24,47)],.36)]:
        rng=random.Random(320+len(name));out=array.array('h');filt=0.
        for i in range(round(rate*duration)):
            t=i/rate;noise=rng.uniform(-1,1);filt=.9*filt+.1*noise
            tones=sum(math.exp(-(t-start)*19)*(math.sin(2*math.pi*f*(t-start))+.25*math.sin(2*math.pi*f*2.1*(t-start))) for start,f in pulses if t>=start)
            v=(.4*tones+noise_amp*(.5*filt+.25*(noise-filt)))*min(1,t/.01)*min(1,(duration-t)/.05)
            out.append(round(max(-1,min(1,v))*18000))
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/'voice.wav'
            with wave.open(str(path),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes(out.tobytes())
            subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(path),'-c:a','libvorbis','-q:a','4','-serial_offset','320','-fflags','+bitexact',str(ASSETS/'sounds/entity'/f'blood_sac_crawler_{name}.ogg')],check=True)
if __name__=='__main__':art();sounds()
