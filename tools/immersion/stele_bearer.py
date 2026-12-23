"""#314 original burdened undead, massive carved stone and delayed fall."""
import sys,random,math,wave,struct,subprocess,tempfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wildlife_assets import Rig,r,p,ASSET
Z=[0,0,0]
def model():
 g=Rig("stele_bearer","5e6258 939488 292b29 5d605a b1b0a2");j,b=g.joint,g.box
 j("root",(0,0,0));j("body",(0,13,0),"root")
 # Hunched torso physically built long from hips to low shoulders; unlike
 # the coffin there is an exposed low head, and the back stone is a heavy separate upright mass.
 b("body",(-5,12,-7),(10,7,12),0)
 b("body",(-6,16,-9),(12,5,7),2)
 b("body",(-4,11,-1),(8,3,5),3)
 j("head",(0,17,-7),"body");b("head",(-4,13,-13),(8,7,7),0)
 b("head",(-3,15,-14),(6,2,1),2);b("head",(-2,15,-15),(1,1,1),4);b("head",(1,15,-15),(1,1,1),4)
 # Stone is exactly 30 model pixels high vs uncovered 21px body top (~1.43x).
 # Back attachment above ground, off-center mass on one shoulder. Stone slabs
 # are genuinely thick, with an independent crown and embedded inscription field.
 j("kit",(3,15,6),"body")
 b("kit",(-7,5,5),(16,26,5),1);b("kit",(-5,31,5),(12,4,5),1)
 b("kit",(-6,7,10),(14,22,1),3);b("kit",(-5,8,11),(12,20,1),2)
 for n,(x,y,w,h) in enumerate(((-3,24,7,1),(-3,20,1,4),(3,20,1,4),(-3,19,7,1),(-2,15,5,1),(-2,11,1,4),(2,11,1,4))):
  b("kit",(x,y,12),(w,h,1),4)
 # Visible border crack and a UV-distinct eroded crown fragment hidden by
 # stable UUID in the alternate silhouette; both variants keep one main slab.
 j("chipped_corner",(7,32,7),"kit");b("chipped_corner",(7,30,5),(2,3,4),1,(0,0,8))
 for x,y,ang in ((-4,27,-23),(0,17,41),(4,11,-26)):
  b("kit",(x,y,11.85),(1,4,1),3,(0,0,ang))
  g.bones["kit"]["cubes"][-1]["pivot"]=[x+.5,y+2,12.35]
 # Real chain strap over exposed shoulder and downward to mass, darker iron.
 for sign,side in ((-1,"l"),(1,"r")):
  x=sign*6;lx=sign*4
  j("arm_"+side,(x,18,-5),"body");b("arm_"+side,(x-2,13,-7),(4,5,10),0,(0,0,sign*9))
  j("hand_"+side,(x,16,3),"arm_"+side);b("hand_"+side,(x-2,13,2),(4,5,4),3)
  for i in range(2):b("hand_"+side,(x-1+i*2,14,6),(1,3,2),4)
  j("chain_"+side,(x,20,-2),"body")
  for z in (-5,-1,3):b("chain_"+side,(x-1,20,z),(2,2,3),2,(0,0,sign*10))
  b("chain_"+side,(x-1,15,4),(2,6,2),2)
  j("leg_"+side,(lx,12,0),"root")
  b("leg_"+side,(lx-3,6,-3),(6,7,6),0,(9,0,-sign*5))
  j("shin_"+side,(lx,6,-1),"leg_"+side)
  if side=="l":
   b("shin_l",(lx-2,1,-1),(5,6,5),2,(-10,0,sign*4))
   b("shin_l",(lx-3,0,-4),(6,3,7),3)
  else:
   from copy import deepcopy
   for old in g.bones["shin_l"]["cubes"]:
    c=deepcopy(old);c["origin"][0]=-c["origin"][0]-c["size"][0];c["mirror"]=True
    if "pivot" in c:c["pivot"][0]=-c["pivot"][0];c["rotation"][2]=-c["rotation"][2]
    g.bones["shin_r"]["cubes"].append(c)
 # Existing production clip timing 50/22/13/9/19/16/19.
 # No idle breath. Knee tremors & irregular stone settles communicate burden.
 g.clip("idle",50,(r("body",{0:[5,0,-8],15:[5,0,-7],25:[6,0,-9],40:[5,0,-8],50:[5,0,-8]}),
  r("kit",{0:[-5,7,12],15:[-4,7,13],25:[-6,7,11],40:[-5,7,12],50:[-5,7,12]}),
  r("head",{0:[-5,0,5],25:[-5,2,5],50:[-5,0,5]}),
  r("shin_l",{0:Z,12:[2,0,1],21:[-2,0,-1],31:[2,0,1],42:Z,50:Z}),
  r("shin_r",{0:Z,12:[-2,0,1],21:[1,0,0],31:[-1,0,-1],42:Z,50:Z})),True)
 g.clip("walk",22,(r("body",{0:[8,0,-8],5:[9,0,-11],11:[8,0,-5],16:[9,0,-7],22:[8,0,-8]}),
  r("kit",{0:[-8,7,12],4:[-8,7,16],10:[-8,7,13],15:[-8,7,8],19:[-8,7,12],22:[-8,7,12]}),
  r("head",{0:[-6,0,5],11:[-7,0,3],22:[-6,0,5]}),
  *[r("leg_"+side,{0:[v*12,0,0],4:[v*8,0,0],8:[v*3,0,0],11:[-v*12,0,0],16:[-v*5,0,0],22:[v*12,0,0]})for side,v in (("l",1),("r",-1))],
  *[r("shin_"+side,{0:[-v*5,0,0],5:[v*8,0,0],11:[v*5,0,0],16:[-v*8,0,0],22:[-v*5,0,0]})for side,v in (("l",1),("r",-1))],
  r("chain_l",{0:Z,5:[4,0,2],12:[-3,0,0],22:Z}),r("chain_r",{0:Z,5:[-3,0,0],12:[4,0,-2],22:Z})),True)
 g.clip("listen",13,(r("body",{0:[5,0,-8],4:[4,-8,-12],9:[3,-15,-10],13:[5,0,-8]}),
  r("kit",{0:[-5,7,12],5:[-4,13,18],9:[-3,18,16],13:[-5,7,12]}),r("head",{0:[-5,0,5],5:[-5,9,7],13:[-5,0,5]})))
 g.clip("hurt",9,(r("body",{0:[5,0,-8],2:[-5,6,-14],9:[5,0,-8]}),
  r("kit",{0:[-5,7,12],2:[5,4,18],6:[0,7,16],9:[-5,7,12]}),r("head",{0:[-5,0,5],2:[12,-5,9],9:[-5,0,5]})))
 g.clip("attack",16,(r("body",{0:[5,0,-8],5:[16,-10,-7],8:[9,15,-12],16:[5,0,-8]}),
  r("kit",{0:[-5,7,12],5:[-12,12,15],8:[-8,-5,18],16:[-5,7,12]}),r("arm_l",{0:Z,5:[-15,0,-11],8:[-38,0,-5],16:Z}),r("arm_r",{0:Z,5:[-10,0,10],16:Z})))
 g.clip("action",19,(r("body",{0:[5,0,-8],7:[12,18,-14],12:[6,-7,-8],19:[5,0,-8]}),
  r("kit",{0:[-5,7,12],7:[-10,23,18],12:[-7,3,15],19:[-5,7,12]}),r("arm_r",{0:Z,7:[-27,0,14],12:[-13,0,6],19:Z})))
 # Death: body collapses first 0..10, then kit tips as own bone 10..16.
 # Actual fall contact at tick16 matched by server cue (no detached entity,
 # no additional damage or world destruction).
 g.clip("death",19,(r("root",{0:Z,5:[0,0,-23],10:[0,0,-70],12:[0,0,-75],19:[0,0,-77]}),
  r("body",{0:[5,0,-8],6:[-9,0,-8],10:[-15,0,-14],19:[-15,0,-14]}),
  r("kit",{0:[-5,7,12],5:[-2,7,27],10:[-2,7,67],12:[-7,7,58],16:[-9,7,5],19:[-9,7,3]}),
  r("head",{0:[-5,0,5],6:[8,0,9],10:[22,0,15],19:[22,0,15]}),
  r("leg_l",{0:Z,5:[9,0,0],10:[35,0,0],19:[45,0,0]}),r("leg_r",{0:Z,5:[-8,0,0],10:[-23,0,0],19:[-36,0,0]})))
 # Per-tick floor and delayed separate stone visual contact (t16).
 offs={'idle': [0.08, 0.096, 0.1119, 0.1277, 0.1435, 0.1592, 0.1748, 0.1904, 0.2059, 0.2214, 0.2368, 0.2521, 0.2674, 0.2396, 0.2116, 0.1834, 0.1549, 0.1263, 0.1435, 0.1852, 0.2265, 0.2674, 0.2306, 0.1935, 0.1561, 0.1182, 0.106, 0.125, 0.144, 0.1726, 0.2027, 0.2325, 0.219, 0.2054, 0.1918, 0.1781, 0.1643, 0.1505, 0.1365, 0.1225, 0.1084, 0.0942, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08], 'walk': [0.4777, 0.5417, 0.5989, 0.6493, 0.6927, 0.7416, 0.7026, 0.6545, 0.5973, 0.3757, 0.2336, 0.4777, 0.5281, 0.5721, 0.6097, 0.6408, 0.716, 0.6244, 0.4959, 0.331, 0.171, 0.3423, 0.4777], 'listen': [0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08], 'hurt': [0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08], 'attack': [0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08], 'action': [0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08, 0.08], 'death': [0.08, 0.7607, 1.4237, 2.0636, 2.6755, 3.2551, 4.3497, 5.2283, 5.8963, 6.3754, 6.7003, 6.7716, 6.8351, 6.8235, 6.8114, 6.7989, 6.7861, 6.773, 6.7597, 6.7462]}
 for k,values in offs.items():
  g.clips[k]["bones"].setdefault("root",{})["position"]={str(t/20):[0,y,0] for t,y in enumerate(values)}
 kit_positions=[[-0.0, 0.0, 0.0], [-0.0, 0.0, 0.0], [-0.0, 0.0, 0.0], [-0.0, 0.0, 0.0], [-0.0, 0.0, 0.0], [-0.0, 0.0, 0.0], [-1.1856, -1.376, 0.2179], [-1.127, -0.8878, 0.1645], [-0.5441, -0.2806, 0.0596], [0.5539, 0.1636, -0.0393], [2.0296, 0.2061, -0.0552], [2.8458, 0.1681, -0.045], [3.4779, 0.0586, -0.0157], [3.3051, 0.0398, -0.0107], [2.4773, 0.0179, -0.0048], [0.4002, 0.001, -0.0003], [-1.7943, 0.0043, -0.0012], [-1.8611, 0.0134, -0.0036], [-1.6245, 0.0196, -0.0052], [-1.3701, 0.0231, -0.0062]]
 g.clips["death"]["bones"]["kit"]["position"]={str(t/20):x for t,x in enumerate(kit_positions)}
 g.save(3.4,4.0)
 # Distinct stone inscriptions variant, same silhouette/alpha.
 variant=g.skin.copy()
 for c in g.bones["kit"]["cubes"]:
  u,v=c["uv"];w,h,d=c["size"]
  for yy in range(v,v+h+d):
   for xx in range(u,u+2*(w+d)):
    a,b,c0,alpha=variant.getpixel((xx,yy))
    if alpha:
     fade=((xx*7+yy*11)%17==0 or (xx+yy*3)%29==0)
     variant.putpixel((xx,yy),(max(0,a-17+(8 if fade else 0)),max(0,b-12),min(255,c0+8),alpha))
 variant.save(ASSET/"textures/entity/stele_bearer_worn.png",optimize=False)
def audio():
 dest=ASSET/"sounds/wild/stele_bearer";sr=24000
 for cue,duration,seed in (("drag",.70,31401),("chain",.55,31402),("fall",.95,31403)):
  rng=random.Random(seed);y=0.;pcm=[]
  for i in range(int(sr*duration)):
   t=i/sr;w=rng.uniform(-1,1);y=.87*y+.13*w
   if cue=="drag":sig=(.7*y+.2*math.sin(2*math.pi*65*t))*math.sin(math.pi*t/duration)**1.8*(.65+.35*math.cos(2*math.pi*9*t))
   elif cue=="chain":sig=sum((.36*math.sin(2*math.pi*480*(t-a))+.28*math.sin(2*math.pi*791*(t-a))+.2*(w-y))*math.exp(-35*(t-a)) for a in (.015,.16,.29) if t>=a)
   else:sig=(.65*math.sin(2*math.pi*(52*t-9*t*t))+.27*math.sin(2*math.pi*87*t)+.5*y)*math.exp(-t*6)+.7*(w-y)*math.exp(-t*45)
   pcm.append(int(max(-1,min(1,sig*.63))*32767))
  with tempfile.TemporaryDirectory() as d:
   src=Path(d)/"s.wav"
   with wave.open(str(src),"wb") as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(pcm),*pcm))
   subprocess.run(["ffmpeg","-nostdin","-loglevel","error","-y","-threads","1","-i",str(src),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":
 model()
 if "--audio" in sys.argv:audio()
