"""#296 independent original werewolf rig, animation and synthesized cues."""
import sys, math, random, tempfile, wave, struct, subprocess
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wildlife_assets import Rig, r, p, s, ASSET
Z=[0,0,0]
def model():
 g=Rig("werewolf","4c4037 8e7860 272428 7e6251 c5bab0"); j,b=g.joint,g.box
 j("root",(0,0,0));j("body",(0,15,0),"root")
 # recognizable muscular canine wedge, low head in front of shoulder ridge,
 # narrow pelvis and torn belt; no stag skull, antlers or upright human hand.
 b("body",(-6,18,-4),(12,9,8),0)
 b("body",(-4,12,-3),(8,7,6),2)
 b("body",(-3,10,-3),(6,4,6),3)
 b("body",(-5,26,-2),(10,3,6),0)
 j("mark",(0,25,3),"body");b("mark",(-2,22,3),(4,7,3),2,(-14,0,0))
 j("mane",(0,26,4),"body")
 for y in (21,24,27): b("mane",(-1,y,4),(2,4,3),0,(-20,0,0))
 j("head",(0,25,-4),"body")
 b("head",(-4,23,-9),(8,6,6),0)
 b("head",(-3,23,-14),(6,4,6),1)
 b("head",(-2,24,-15),(4,2,1),2)
 for x in (-3,2):b("head",(x,27,-10),(1,1,1),4)
 j("jaw",(0,23,-6),"head")
 b("jaw",(-3,21,-13),(6,2,7),1)
 for x in (-2,1):b("jaw",(x,23,-13),(1,1,2),4)
 for sign,side in ((-1,"l"),(1,"r")):
  x=sign*3
  j("ear_"+side,(x,28,-4),"head");b("ear_"+side,(x-1,28,-5),(2,4,3),0,(0,0,sign*13))
  if side=="r":
   j("ear_tip",(x,31,-4),"ear_r");b("ear_tip",(x-1,31,-5),(2,2,2),3,(0,0,sign*13))
  else:b("ear_l",(x-1,31,-5),(1,2,2),0)
  x=sign*7
  j("arm_"+side,(x,25,0),"body")
  b("arm_"+side,(x-2,15,-3),(4,11,5),0,(0,0,sign*8))
  b("arm_"+side,(x-2,8,-4),(4,9,5),1,(-6,0,-sign*4))
  j("hand_"+side,(x,9,-3),"arm_"+side)
  b("hand_"+side,(x-2,5,-5),(5,4,5),0,(-8,0,0))
  for i in (-1,1,3):b("hand_"+side,(x-2+i,3,-6),(1,3,3),4,(-12,0,0))
  x=sign*3
  j("leg_"+side,(x,14,0),"body")
  b("leg_"+side,(x-2,7,-3),(4,8,6),0,(-13,0,0))
  j("hock_"+side,(x,7,1),"leg_"+side)
  b("hock_"+side,(x-1,1,1),(3,7,3),1,(12,0,0))
  b("hock_"+side,(x-2,0,-2),(4,3,5),2)
  for i in (-1,1):b("hock_"+side,(x+i,0,-3),(1,1,2),4)
  j("rag_"+side,(x,13,0),"body");b("rag_"+side,(x-1,8,2),(2,5,2),3,(0,0,sign*12))
 j("tail",(0,13,3),"body");b("tail",(-2,10,3),(4,4,8),0,(25,0,0))
 j("tail_tip",(0,11,10),"tail");b("tail_tip",(-1,9,9),(3,3,7),1,(16,0,0))
 # Seven exact historical clip durations; 17-tick windup before the real
 # server's 8-tick sprint. Use planted forelimbs/rear hocks in the sprint.
 g.clip("idle",48,(r("body",{0:[2,0,0],24:[4,0,0],48:[2,0,0]}),
  r("ear_l",{0:Z,8:[-6,18,7],16:Z,48:Z}),r("ear_r",{0:Z,10:[-7,-22,-9],18:Z,48:Z}),
  r("head",{0:Z,10:Z,22:[0,13,0],34:Z,48:Z}),r("tail",{0:[0,-7,0],24:[0,8,0],48:[0,-7,0]}),
  r("tail_tip",{0:[0,-9,0],28:[0,12,0],48:[0,-9,0]})),True)
 g.clip("walk",22,(r("body",{0:[8,0,-2],11:[8,0,2],22:[8,0,-2]}),
  r("head",{0:[-8,0,0],11:[-8,0,0],22:[-8,0,0]}),
  *[r(f"{n}_{side}",{0:[a*v,0,0],11:[-a*v,0,0],22:[a*v,0,0]})for side,v in (("l",1),("r",-1))for n,a in (("leg",26),("arm",-23),("hock",-10),("rag",7))],
  r("tail",{0:[0,12,0],11:[0,-12,0],22:[0,12,0]}),r("tail_tip",{0:[0,7,0],6:[0,17,0],16:[0,-17,0],22:[0,7,0]})),True)
 g.clip("listen",17,(r("body",{0:[2,0,0],5:[-9,0,0],9:[-11,0,0],16:[54,0,0],17:[54,0,0]}),
  r("head",{0:Z,4:[-6,10,0],9:[11,0,0],17:[-48,0,0]}),r("jaw",{0:Z,4:Z,9:[25,0,0],17:[14,0,0]}),
  r("ear_l",{0:Z,2:[-12,17,4],5:Z,17:[-19,0,0]}),r("ear_r",{0:Z,3:[-12,-20,-5],6:Z,17:[-19,0,0]}),
  *[r("arm_"+side,{0:Z,5:[-10,0,-sign*22],9:[-26,0,-sign*21],17:[-67,0,-sign*6]})for side,sign in (("l",1),("r",-1))],
  *[r("leg_"+side,{0:Z,9:Z,17:[-29,0,sign*6]})for side,sign in (("l",1),("r",-1))],
  r("tail",{0:Z,9:[-13,0,0],17:[-27,0,0]}),r("tail_tip",{0:Z,9:[-7,0,0],17:[-22,0,0]})))
 g.clip("action",18,(r("body",{0:[54,0,0],2:[61,0,0],6:[53,0,1],8:[51,0,0],11:[35,0,0],14:[13,0,0],18:Z}),
  r("head",{0:[-48,0,0],2:[-51,0,0],6:[-46,0,0],8:[-46,0,0],18:Z}),
  r("jaw",{0:[14,0,0],3:[28,0,0],8:[17,0,0],18:Z}),
  *[r("arm_"+side,{0:[-67,0,-sign*6],2:[-67+sign*20,0,-sign*6],5:[-67-sign*20,0,-sign*6],8:[-62,0,-sign*6],12:[-31,0,-sign*12],18:Z})for side,sign in (("l",1),("r",-1))],
  *[r("leg_"+side,{0:[-29,0,sign*6],2:[-23-sign*20,0,sign*5],5:[-23+sign*20,0,sign*5],8:[-20,0,0],18:Z})for side,sign in (("l",1),("r",-1))],
  r("tail",{0:[-27,0,0],4:[-22,13,0],8:[-29,-5,0],12:[-11,-15,0],18:Z}),
  r("tail_tip",{0:[-22,0,0],6:[-16,18,0],10:[-18,-10,0],15:[-3,-8,0],18:Z})))
 g.clip("attack",13,(r("body",{0:[28,0,0],4:[46,0,0],13:Z}),r("arm_l",{0:[-54,0,-13],4:[-89,0,-18],13:Z}),r("arm_r",{0:[-49,0,13],4:[-70,0,18],13:Z}),r("head",{0:[-22,0,0],4:[-35,0,0],13:Z}),r("jaw",{0:[14,0,0],4:[29,0,0],13:Z}),r("tail",{0:[-11,0,0],4:[-25,0,0],13:Z})))
 g.clip("hurt",9,(r("body",{0:Z,2:[-12,0,8],9:Z}),r("head",{0:Z,2:[17,0,-5],9:Z}),r("arm_l",{0:Z,2:[-9,0,-21],9:Z}),r("arm_r",{0:Z,2:[-9,0,21],9:Z}),r("tail_tip",{0:Z,2:[9,13,0],9:Z})))
 g.clip("death",19,(r("root",{0:Z,7:[0,0,-28],19:[0,0,-82]}),
  r("body",{0:Z,7:[-3,0,-5],19:[-11,0,-8]}),r("head",{0:Z,7:[-8,0,12],19:[-20,0,24]}),r("arm_l",{0:Z,7:[13,0,-15],19:[48,0,-22]}),
  r("arm_r",{0:Z,7:[20,0,15],19:[52,0,18]}),r("leg_l",{0:Z,7:[17,0,0],19:[55,0,0]}),
  r("leg_r",{0:Z,7:[-14,0,0],19:[-44,0,0]}),r("tail",{0:Z,7:[8,8,0],19:[23,17,0]})))
 # Per-tick visual root grounding from authored cuboid poses, never changes gameplay motion.
 offsets={'idle': [0.1756, 0.1791, 0.1827, 0.1862, 0.1897, 0.1932, 0.1966, 0.2, 0.2033, 0.2067, 0.21, 0.2132, 0.2165, 0.2197, 0.2228, 0.226, 0.2291, 0.2321, 0.2352, 0.2382, 0.2412, 0.2441, 0.247, 0.2499, 0.2527, 0.2499, 0.247, 0.2441, 0.2412, 0.2382, 0.2352, 0.2321, 0.2291, 0.226, 0.2228, 0.2197, 0.2165, 0.2132, 0.21, 0.2067, 0.2033, 0.2, 0.1966, 0.1932, 0.1897, 0.1862, 0.1827, 0.1791, 0.1756], 'walk': [0.2028, 0.228, 0.1863, 0.1847, 0.3, 0.3508, 0.3539, 0.3095, 0.2005, 0.1863, 0.228, 0.2028, 0.228, 0.1863, 0.2005, 0.3095, 0.3539, 0.3508, 0.3, 0.1847, 0.1863, 0.228, 0.2028], 'listen': [0.1756, 0.0904, 0.1925, 0.2723, 0.3297, 0.3646, 0.3694, 0.3731, 0.3755, 0.3768, 0.3229, 0.1352, 0.3389, 0.3733, 0.2385, -0.063, 0.4881, -0.2755], 'action': [-0.2755, 1.756, 2.7109, 1.7947, 1.3824, 1.7743, 1.23, 0.5097, -0.3817, -0.4289, -0.1653, 0.0444, 0.2557, 0.3287, 0.2626, 0.2318, 0.1911, 0.1405, 0.08], 'attack': [-0.2674, -0.6572, -1.135, -1.6978, -2.3421, -1.6165, -0.9967, -0.4876, -0.0933, 0.1831, 0.3394, 0.3743, 0.2876, 0.08], 'hurt': [0.08, 0.6231, 0.923, 0.8622, 0.7815, 0.6809, 0.5603, 0.4199, 0.2598, 0.08], 'death': [0.08, 0.5378, 0.9463, 1.3029, 1.6061, 1.8552, 2.051, 2.1949, 2.3422, 2.4532, 2.533, 2.5877, 2.6241, 2.6494, 2.6711, 2.697, 2.7348, 3.4475, 5.5906, 7.693]}
 for clip,values in offsets.items():
  g.clips[clip]["bones"].setdefault("root",{})["position"]={str(t/20):[0,y,0] for t,y in enumerate(values)}
 g.save(2.9,3.4)
 # Stable alternate ashback fur: preserve jaws, bright claws, and saturated
 # rag cloth; affect the existing specific dark fur UV faces only.
 variant=g.skin.copy()
 for bone in ("body","mane","head","arm_l","arm_r","leg_l","leg_r","hock_l","hock_r","tail","tail_tip"):
  for cube in g.bones[bone]["cubes"]:
   u,v=cube["uv"];w,h,d=cube["size"]
   for py in range(v,v+h+d):
    for px in range(u,u+2*(w+d)):
     a,b,c,alpha=variant.getpixel((px,py))
     if alpha and a<145 and a>=b>=c and a-c<65:
      variant.putpixel((px,py),(min(255,a+5),min(255,b+12),min(255,c+17),alpha))
 variant.save(ASSET/"textures/entity/werewolf_ash.png",optimize=False)

def audio():
 dest=ASSET/"sounds/wild/werewolf"; sr=24000
 for cue,duration,seed in (("howl",1.8,29601),("growl",.75,29602),("scrape",.52,29603)):
  rng=random.Random(seed); y=0; phase=0.; seq=[]
  for i in range(int(duration*sr)):
   t=i/sr; white=rng.uniform(-1,1);y=.85*y+.15*white
   if cue=="howl":
    frequency=130+120*math.sin(math.pi*t/duration)+10*math.sin(t*24);phase+=2*math.pi*frequency/sr
    x=(.59*math.sin(phase)+.23*math.sin(phase*2)+.11*y)*math.sin(math.pi*t/duration)**.65
   elif cue=="growl":
    phase+=2*math.pi*(48+3*math.sin(t*19))/sr
    x=(.45*math.sin(phase)+.17*math.sin(phase*3)+.5*y)*math.sin(math.pi*t/duration)**.75
   else:
    x=sum((white-y)*(.9-j*.2)*math.exp(-max(0,t-start)*25) for j,start in enumerate((.02,.145,.28)) if t>=start)
   seq.append(int(max(-1,min(1,x*.63))*32767))
  with tempfile.TemporaryDirectory() as d:
   src=Path(d)/"tone.wav"
   with wave.open(str(src),"wb") as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(seq),*seq))
   subprocess.run(["ffmpeg","-nostdin","-loglevel","error","-y","-threads","1","-i",str(src),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":
 model()
 if "--audio" in sys.argv:audio()
