"""#324 original five-lobe soft worm; no external media."""
import math,random,sys,tempfile,subprocess,wave,struct
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wildlife_assets import Rig,r,p,s,ASSET
Z=[0,0,0]
def model():
 g=Rig("acid_beetle","695744 9c8e44 3a312b 51432d c6d361")
 j,b=g.joint,g.box
 j("root",(0,0,0));j("body",(0,4,0),"root")
 # Five overlapping fleshy lobes: no detached armored plates.
 for i,(center,width,height) in enumerate(((-5,10,5),(-2,12,6),(1,12,6),(4,10,5),(6,8,4))):
  n=f"lobe_{i}";j(n,(0,2,center),"body")
  b(n,(-width//2,2,center-2),(width,height,4),0)
  b(n,(-width//2+1,1,center-2),(width-2,2,4),2)
  b(n,(-width//2+1,2+height-1,center-2),(width-2,2,4),0)
  for side,sign in (("l",-1),("r",1)):
   foot=f"foot_{i}_{side}";x=sign*(width//2-1)
   j(foot,(x,3,center),n)
   b(foot,(x-1,0,center-1),(2,3,2),3)
  if i in (0,1,2,3):
   # Unequal asymmetric pustules, physically inside soft flesh.
   x=(-3,1,-2,2)[i];y=height+2;w=(3,4,3,2)[i];h=(2,2,2,2)[i]
   sac=f"sac_{i}";j(sac,(x+w/2,y-1,center),n)
   b(sac,(x,y-1,center-1),(w,h+1,3),1)
   b(sac,(x+1,y+h-1,center),(w-2 if w>2 else 1,1,1),4)
 j("head",(0,4,-6),"lobe_0")
 b("head",(-3,2,-8),(6,4,3),2)
 b("head",(-4,4,-8),(8,2,2),0)
 b("head",(-2,3,-8),(4,2,1),3)
 b("head",(-3,4,-8),(1,1,1),4);b("head",(2,4,-8),(1,1,1),4)
 j("jaw",(0,3,-7),"head");b("jaw",(-2,2,-8),(4,1,2),3)
 # Sac pressure builds during the existing attack; lethal burst at tick14.
 clips={}
 for name,ticks in (("idle",48),("walk",20),("hurt",8),("death",19),("attack",20),("listen",13),("action",17)):
  tr=[]
  for i in range(5):
   n=f"lobe_{i}"
   if name=="walk":
    pos={};scale={};turn={}
    for t in range(21):
     a=math.tau*(t/20-i/5)
     pos[t]=[0,round(.19*(1+math.sin(a)),5),round(.28*math.cos(a),5)]
     scale[t]=[1+.015*math.cos(a),1+.05*math.sin(a),1+.065*math.cos(a)]
     turn[t]=[0,2.5*math.sin(a),0]
    tr += [p(n,pos),s(n,scale),r(n,turn)]
    for side,offset in (("l",0),("r",math.pi)):
     foot=f"foot_{i}_{side}"
     tr.append(p(foot,{t:[0,round(max(0,math.sin(math.tau*(t/20-i/5)+offset))*.45,5),0] for t in range(21)}))
   elif name=="idle":
    tr += [s(n,{0:[1,1,1],12+i*3:[.99,1.025,1],33+i*2:[1,.99,1],48:[1,1,1]})]
   elif name=="death":
    tr += [s(n,{0:[1,1,1],6:[1,.91,1],13:[1.018,1,1],14:[1.015,.71,1],19:[1,.48,1]})]
   else:
    tr += [s(n,{0:[1,1,1],max(1,ticks//2):[1.01,1.025,1],ticks:[1,1,1]})]
   if i<4:
    if name=="attack":frames={0:[1,1,1],10:[1.17,1.12,1.1],15:[1.2,1.17,1.15],16:[.88,.7,.88],20:[1,1,1]}
    elif name=="death":frames={0:[1,1,1],13:[1.22,1.18,1.2],14:[.8,.55,.8],19:[.72,.35,.72]}
    elif name=="walk":frames={t:[1,1+.07*math.sin(math.tau*(t/20-i/5-.12)),1] for t in range(21)}
    else:frames={0:[1,1,1],ticks//2:[1.04,.94,1.04],ticks:[1,1,1]}
    tr.append(s(f"sac_{i}",frames))
  if name=="attack":tr += [r("jaw",{0:Z,10:[14,0,0],15:[29,0,0],16:[34,0,0],20:Z})]
  elif name=="listen":tr += [r("head",{0:Z,6:[-5,14,0],13:Z})]
  elif name=="hurt":tr += [r("head",{0:Z,2:[-10,-9,0],8:Z})]
  elif name=="idle":tr += [r("head",{0:Z,12:[2,4,0],36:[-2,-4,0],48:Z})]
  tr += [s("root",{0:[1,.96,.89],ticks:[1,.96,.89]}),p("root",{0:[0,.08,0],ticks:[0,.08,0]})]
  g.clip(name,ticks,tr,name in ("idle","walk"))
 g.save(1.6,2.2)
 worn=g.skin.copy()
 for y in range(worn.height):
  for x in range(worn.width):
   a,b,c,alpha=worn.getpixel((x,y))
   if alpha:worn.putpixel((x,y),(max(0,a-12),max(0,b-8),min(255,c+5),alpha))
 worn.save(ASSET/"textures/entity/acid_beetle_ochre.png",optimize=False)
def audio():
 dest=ASSET/"sounds/wild/acid_beetle";sr=24000
 for cue,duration in (("slither",.85),("vent",.78)):
  rng=random.Random("324"+cue);low=0;pcm=[]
  for i in range(int(sr*duration)):
   t=i/sr;noise=rng.uniform(-1,1);low=.91*low+.09*noise
   fade=math.sin(math.pi*t/duration)**1.25
   if cue=="slither":sig=(.68*low+.15*math.sin(math.tau*(57*t-9*t*t))+.09*(noise-low))*(.53+.47*math.sin(math.tau*7*t)**2)*fade
   else:sig=(.42*(noise-low)+.25*low+.18*math.sin(math.tau*(190*t-46*t*t)))*fade*(.8+.2*math.sin(math.tau*12*t))
   pcm.append(int(32767*max(-1,min(1,sig*.72))))
  with tempfile.TemporaryDirectory() as d:
   src=Path(d)/"source.wav"
   with wave.open(str(src),"wb") as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(pcm),*pcm))
   subprocess.run(["ffmpeg","-v","error","-y","-i",str(src),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":model();audio()
