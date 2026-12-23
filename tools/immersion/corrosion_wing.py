"""#319 independent broken-membrane wing, hooked body and actual inverted roost clips."""
from pathlib import Path
import sys,random,math,struct,wave,tempfile,subprocess
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wildlife_assets import Rig,r,p,s,ASSET
Z=[0,0,0]
prefix="corrosion_wing."
def model():
 g=Rig("corrosion_wing","412d3b 72545b 241c28 7c4971 9dbd48");j,b=g.joint,g.box
 # 9.6 model pixels is the existing .60block hitbox; inverted claws top at9.6.
 j("root",(0,4.8,0));j("body",(0,5,0),"root")
 b("body",(-3,3,-4),(6,5,8),0);b("body",(-2,1,-2),(4,4,5),4)
 j("head",(0,6,-3),"body");b("head",(-2,4,-7),(4,4,4),1);b("head",(-1,4,-11),(2,2,5),2,(-12,0,0))
 for x in (-2,1):b("head",(x,6,-7),(1,1,1),4)
 j("tail",(0,5,4),"body");b("tail",(-1,4,4),(2,2,7),0,(5,0,0))
 j("hook",(0,5,10),"tail");b("hook",(-1,4,9),(2,2,5),2,(18,0,0));b("hook",(-1,3,12),(2,2,3),2,(-38,0,0))
 # Acid bag is a true separate hanging luminal gland, not a painted stomach.
 j("sac",(0,3,0),"body");b("sac",(-2,1,-2),(4,3,5),4);b("sac",(-1,0,0),(2,2,3),3)
 for sign,side in ((-1,"l"),(1,"r")):
  x=sign*3;j("wing_"+side,(x,6,0),"body")
  # Staggered thickness and genuine gaps between outer membrane strips.
  corner=lambda near,w: sign*near if sign>0 else -near-w
  b("wing_"+side,(corner(3,7),5,-2),(7,2,3),2)
  b("wing_"+side,(corner(4,6),4,0),(6,1,8),3)
  j("wing_tip_"+side,(sign*9,5,0),"wing_"+side)
  b("wing_tip_"+side,(corner(9,8),5,-1),(8,1,2),2)
  b("wing_tip_"+side,(corner(10,5),4,1),(5,1,6),3)
  b("wing_tip_"+side,(corner(15,3),4,1),(3,1,3),3)
  if side=="r":
   j("torn_web",(sign*14,4,4),"wing_tip_"+side);b("torn_web",(14,4,5),(3,1,2),3)
  else:b("wing_tip_"+side,(corner(11,2),4,7),(2,1,2),1)
  j("claw_"+side,(sign*2,2,3),"body")
  b("claw_"+side,(sign*2-1,0,2),(2,3,3),2)
  b("claw_"+side,(sign*2-1,0,4),(1,1,2),4)
 def clip(name,t,tracks,loop=False):g.clip(prefix+name,t,tracks,loop)
 def wings(amplitude,end,half): return tuple(r("wing_"+side,{0:[0,0,sign*amplitude],half:[0,0,-sign*amplitude],end:[0,0,sign*amplitude]})for side,sign in (("l",1),("r",-1)))
 clip("fly",12,(*wings(23,12,6),r("tail",{0:[0,-4,0],6:[0,4,0],12:[0,-4,0]}),r("hook",{0:Z,6:[0,9,0],12:Z}),s("sac",{0:[1,1,1],6:[1,1.04,1],12:[1,1,1]})),True)
 for side,sgn in (("left",1),("right",-1)):
  clip("warn_"+side,12,(r("body",{0:Z,6:[13,0,sgn*7],12:[23,0,sgn*7]}),r("head",{0:Z,12:[-20,0,0]}),
    *[r("wing_"+part,{0:Z,6:[0,sgn*8,sign*22],12:[0,sgn*10,sign*31]})for part,sign in (("l",1),("r",-1))],s("sac",{0:[1,1,1],12:[1.07,1.06,1.07]})))
  clip("dive_"+side,8,(r("body",{0:[23,0,sgn*7],4:[35,0,sgn*10],8:[32,0,sgn*6]}),
    *[r("wing_"+part,{0:[0,sgn*10,sign*31],4:[0,sign*24,sign*8],8:[0,sign*30,0]})for part,sign in (("l",1),("r",-1))],
    r("tail",{0:Z,4:[-13,0,sgn*7],8:[-9,0,0]}),r("hook",{0:Z,4:[-9,0,0],8:Z})))
 clip("recover",18,(r("body",{0:[32,0,0],5:[-9,0,0],12:[-14,0,0],18:Z}),
   *[r("wing_"+part,{0:[0,sign*30,0],5:[0,0,sign*31],10:[0,0,-sign*24],15:[0,0,sign*27],18:Z})for part,sign in (("l",1),("r",-1))],r("tail",{0:[-9,0,0],9:[12,0,0],18:Z})))
 clip("hurt",8,(r("body",{0:Z,2:[-12,0,14],8:Z}),r("wing_l",{0:Z,2:[0,12,30],8:Z}),r("wing_r",{0:Z,2:[0,-10,-26],8:Z}),r("hook",{0:Z,2:[14,0,0],8:Z})))
 clip("death",20,(r("root",{0:Z,7:[0,0,-28],20:[0,0,-77]}),r("wing_l",{0:Z,7:[0,45,22],20:[0,69,15]}),r("wing_r",{0:Z,7:[0,-45,-22],20:[0,-69,-15]}),r("tail",{0:Z,7:[12,6,7],20:[23,13,9]}),r("hook",{0:Z,7:[5,0,0],20:[15,0,0]})))
 # Inverted pose follows actual confirmed ceiling contact (never on normal
 # flight before the physical move succeeds); folded span hugs the body.
 clip("perched",48,(r("root",{0:[0,0,180],48:[0,0,180]}),
    *[r("wing_"+part,{0:[0,sign*84,0],48:[0,sign*84,0]})for part,sign in (("l",1),("r",-1))],
    *[r("wing_tip_"+part,{0:[0,sign*18,0],48:[0,sign*18,0]})for part,sign in (("l",1),("r",-1))],
    r("tail",{0:[16,-5,0],24:[19,3,0],48:[16,-5,0]}),s("sac",{0:[1,1,1],24:[1.02,1.05,1.02],48:[1,1,1]})),True)
 clip("unfold",8,(r("root",{0:[0,0,180],2:[0,0,142],5:[0,0,42],8:Z}),
    *[r("wing_"+part,{0:[0,sign*84,0],2:[0,sign*66,0],5:[0,sign*21,sign*14],8:[0,0,sign*23]})for part,sign in (("l",1),("r",-1))],
    *[r("wing_tip_"+part,{0:[0,sign*18,0],8:Z})for part,sign in (("l",1),("r",-1))],r("tail",{0:[16,-5,0],8:Z})))
 g.save(2.1,3.2)
def audio():
 dest=ASSET/"sounds/wild/corrosion_wing";dest.mkdir(parents=True,exist_ok=True);sr=24000
 for cue,duration,seed in (("membrane",.53,31901),("drip",.42,31902)):
  rng=random.Random(seed);y=0.;pcm=[]
  for i in range(int(sr*duration)):
   t=i/sr;w=rng.uniform(-1,1);y=.86*y+.14*w
   if cue=="membrane":
    sig=sum((.5*y+.35*(w-y)+.13*math.sin(2*math.pi*(90*(t-a)-21*(t-a)**2)))*math.exp(-16*(t-a))for a in (.025,.23) if t>=a)
   else:sig=(.24*math.sin(2*math.pi*(470*t-460*t*t))+.6*(w-y))*math.exp(-t*17)
   pcm.append(int(max(-1,min(1,sig*.58))*32767))
  with tempfile.TemporaryDirectory()as d:
   src=Path(d)/"s.wav"
   with wave.open(str(src),"wb")as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(pcm),*pcm))
   subprocess.run(["ffmpeg","-nostdin","-v","error","-y","-threads","1","-i",str(src),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":
 model()
 if "--audio" in sys.argv:audio()
