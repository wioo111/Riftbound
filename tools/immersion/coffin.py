"""#295: retain the approved whole casket worn over the head; articulate its actual lid."""
from pathlib import Path
import sys,random,math,wave,struct,subprocess,tempfile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wildlife_assets import Rig,r,p,ASSET
Z=[0,0,0]
def model():
 g=Rig("coffin_revenant","322a25 835d3d 17141a 706352 b2a16d");j,b=g.joint,g.box
 j("root",(0,0,0));j("body",(0,12,0),"root")
 b("body",(-4,10,-2),(8,9,5),0);b("body",(-3,10,-3),(6,4,2),2)
 # The head is an open-front six-sided CASKET (not a chest plate).
 # The shell consists of two side staves and a contiguous back plate.
 # Front is a separate actual lid, exposing a dark interior and captive hand.
 j("head",(0,23,0),"body");j("lid",(-5,24,-5),"head")
 for y,width,height,depth in ((12,6,5,7),(17,8,5,8),(22,10,5,9),(27,14,4,9),(31,9,4,8)):
  x=-(width//2);z=-(depth//2)
  b("head",(x,y,z),(1,height,depth),1)
  b("head",(x+width-1,y,z),(1,height,depth),1)
  b("head",(x+1,y,z+depth-1),(width-2,height,1),1)
  b("head",(x+1,y,z+1),(width-2,height,1),2)
  # A fixed seam remains dark at all times; a yawing/slanted lid now rotates
  # coherently as one actual part instead of peeling off texture polygons.
  if y==31:
   b("lid",(x+.5,y,z-1),(width-3,height,1),1)
   j("lid_chip",(x+width-2,y,z-1),"lid");b("lid_chip",(x+width-2.5,y,z-1),(2,height,1),1)
  else:b("lid",(x+.5,y,z-1),(width-1,height,1),1)
 b("head",(-4,34,-4),(9,1,8),1);b("head",(-2,12,-3),(4,1,5),1)
 # Metal bands follow the same lid and taper; preserve coffin identification.
 for x,y,l in ((-4,30,9),(-2,19,5),(-4,25,9)):
  b("lid",(x,y,-6),(l,1,1),4)
 for x,y in ((-4,25),(4,25),(-3,30),(3,30),(-2,19),(2,19)):
  b("lid",(x,y,-7),(1,1,1),3)
 j("seal",(1,24,-6),"lid");b("seal",(0,21,-7),(2,7,1),4);b("seal",(2,24,-7),(1,3,1),3)
 j("seal_tip",(1,22,-7),"seal");b("seal_tip",(0,20,-7),(2,2,1),4,(0,0,12))
 # Lurking bone hand grasps the right opening, behind the lid. Never a
 # second body/human head or a hanging coffin on chest/back.
 j("mark",(4,22,-3),"head");b("mark",(3,20,-4),(2,5,2),2);b("mark",(4,22,-6),(1,4,3),4)
 for y in (22,23,24):b("mark",(5,y,-6),(2,1,1),4)
 for sign,side in ((-1,"l"),(1,"r")):
  x=sign*7-(1 if side=="r" else 0);lx=sign*2
  j("arm_"+side,(x,18,0),"body");b("arm_"+side,(x-1,11,0),(3,8,4),0,(0,0,sign*14))
  j("hand_"+side,(x,11,-1),"arm_"+side);b("hand_"+side,(x-1,7,-3),(3,5,4),4,(-18,0,0))
  j("leg_"+side,(lx,11,0),"body")
  b("leg_"+side,(lx-1,4,-1),(3,7,3),0,(-8,0,0))
  b("leg_"+side,(lx-1,0,-3),(3,5,5),3,(6,0,0))
 # The body never advertises breathing: heavy coffin settles with gravity.
 # Preserve original timings for all existing attack/lifecycle clips.
 g.clip("idle",48,(r("body",{0:Z,48:Z}),r("head",{0:[0,0,5],48:[0,0,5]}),r("lid",{0:[0,7,0],48:[0,7,0]}),r("mark",{0:Z,48:Z})),True)
 g.clip("walk",22,(r("body",{0:[2,0,-3],5:[1,0,4],11:[2,0,3],16:[1,0,-4],22:[2,0,-3]}),
  r("head",{0:[0,0,7],3:[-2,0,9],9:[2,0,2],14:[-2,0,-1],20:[0,0,8],22:[0,0,7]}),
  r("lid",{0:[0,7,0],5:[0,10,1],9:[0,8,0],16:[0,5,-1],22:[0,7,0]}),
  *[r("leg_"+side,{0:[16*sign,0,0],5:[0,0,0],11:[-16*sign,0,0],16:[0,0,0],22:[16*sign,0,0]}) for side,sign in (("l",1),("r",-1))],
  *[r("arm_"+side,{0:[-7*sign,0,0],11:[7*sign,0,0],22:[-7*sign,0,0]})for side,sign in (("l",1),("r",-1))]),True)
 g.clip("listen",16,(r("body",{0:Z,8:[2,0,2],16:[10,0,4]}),r("head",{0:[0,0,5],8:[0,0,7],16:[-5,0,3]}),
  r("lid",{0:[0,7,0],8:[0,3,0],16:[0,2,0]}),r("arm_l",{0:Z,8:[-25,0,-12],16:[-52,0,-15]}),r("arm_r",{0:Z,8:[-25,0,12],16:[-52,0,15]})))
 g.clip("action",18,(r("body",{0:[10,0,4],5:[22,0,6],18:Z}),r("head",{0:[-5,0,3],5:[3,0,2],18:[0,0,5]}),
  r("lid",{0:[0,2,0],5:[0,14,0],18:[0,7,0]}),r("arm_l",{0:[-52,0,-15],5:[-88,0,-15],18:Z}),r("arm_r",{0:[-52,0,15],5:[-70,0,15],18:Z})))
 g.clip("attack",13,(r("body",{0:[10,0,4],5:[16,0,5],13:Z}),r("head",{0:[-3,0,4],5:[3,0,4],13:[0,0,5]}),
  r("lid",{0:[0,4,0],5:[0,12,0],13:[0,7,0]}),r("arm_l",{0:[-50,0,-12],4:[-76,0,-18],13:Z}),r("arm_r",{0:[-39,0,12],4:[-62,0,18],13:Z})))
 g.clip("hurt",9,(r("body",{0:Z,2:[-8,0,7],9:Z}),r("head",{0:[0,0,5],2:[7,0,12],5:[-4,0,6],9:[0,0,5]}),
  r("lid",{0:[0,7,0],2:[0,19,0],5:[0,10,0],9:[0,7,0]}),r("mark",{0:Z,2:[-6,0,7],9:Z}),
  r("arm_l",{0:Z,2:[-11,0,-15],9:Z}),r("arm_r",{0:Z,2:[-11,0,15],9:Z})))
 g.clip("death",19,(r("root",{0:Z,8:[0,0,-24],19:[0,0,-81]}),r("body",{0:Z,8:[-5,0,-7],19:[-10,0,-8]}),
  r("head",{0:[0,0,5],8:[-4,0,9],19:[-9,0,15]}),r("lid",{0:[0,7,0],8:[0,30,0],19:[0,43,0]}),
  r("arm_l",{0:Z,8:[8,0,-12],19:[38,0,-28]}),r("arm_r",{0:Z,8:[8,0,12],19:[38,0,28]}),r("leg_l",{0:Z,8:[-12,0,0],19:[-53,0,0]}),r("leg_r",{0:Z,8:[12,0,0],19:[53,0,0]})))
 # Actual 44-tick existing break interrupt, distinct animation not a new cooldown.
 for name,a,settle in (("break_axe",34,30),("break_fire",56,37)):
  g.clip(name,44,(r("body",{0:Z,2:[-9,0,6],10:[5,0,-4],20:[-4,0,3],44:Z}),
   r("head",{0:[0,0,5],2:[9,0,9],11:[-4,0,10],settle:[0,0,7],44:[0,0,5]}),
   r("lid",{0:[0,7,0],2:[0,a,0],11:[0,a-5,0],settle:[0,a-13,0],44:[0,7,0]}),
   r("mark",{0:Z,4:[-14,0,12],11:[-9,0,-8],settle:[-5,0,4],44:Z}),
   r("arm_l",{0:Z,5:[-21,0,-23],15:[-9,0,-12],44:Z}),r("arm_r",{0:Z,5:[-21,0,23],15:[-9,0,12],44:Z})))
 # Sampled cuboid foot/ground alignment, visual only.
 offsets={'idle': [0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333, 0.3333], 'walk': [0.4888, 0.5106, 0.4852, 0.4751, 0.4312, 0.6126, 0.6703, 0.7003, 0.7024, 0.6765, 0.6227, 0.5411, 0.5386, 0.4887, 0.4541, 0.3858, 0.5428, 0.6035, 0.6363, 0.6413, 0.6184, 0.5675, 0.4888], 'listen': [0.3333, 0.3585, 0.3833, 0.4076, 0.4314, 0.4547, 0.4776, 0.5, 0.522, 0.56, 0.5941, 0.6242, 0.6503, 0.6723, 0.6904, 0.7044, 0.7145], 'action': [0.7145, 0.7117, 0.6867, 0.6397, 0.5708, 0.4801, 0.5376, 0.5837, 0.6186, 0.6421, 0.6541, 0.6546, 0.6435, 0.6208, 0.5865, 0.5406, 0.4831, 0.414, 0.3333], 'attack': [0.7145, 0.7159, 0.7117, 0.702, 0.6867, 0.666, 0.6822, 0.682, 0.6652, 0.632, 0.5821, 0.5157, 0.4328, 0.3333], 'hurt': [0.3333, 0.3972, 0.531, 0.4538, 0.3928, 0.3978, 0.3945, 0.3826, 0.3623, 0.3333], 'death': [0.3333, 0.4489, 0.5261, 0.5982, 0.7806, 0.9215, 1.021, 1.0798, 1.0992, 1.1616, 1.1718, 1.1417, 1.0856, 1.0193, 0.9597, 0.9241, 1.7354, 3.6994, 5.6498, 7.566], 'break_axe': [0.3333, 0.3445, 0.5092, 0.4029, 0.3229, 0.3349, 0.3298, 0.3382, 0.4514, 0.5473, 0.6257, 0.5853, 0.54, 0.4897, 0.4346, 0.3746, 0.3341, 0.3499, 0.3608, 0.367, 0.3683, 0.3687, 0.3689, 0.369, 0.3689, 0.3687, 0.3682, 0.3677, 0.3669, 0.366, 0.365, 0.3638, 0.3624, 0.3609, 0.3592, 0.3573, 0.3553, 0.3531, 0.3508, 0.3483, 0.3456, 0.3428, 0.3398, 0.3366, 0.3333], 'break_fire': [0.3333, 0.3445, 0.5092, 0.4029, 0.3229, 0.3349, 0.3298, 0.3382, 0.4514, 0.5473, 0.6257, 0.5853, 0.54, 0.4897, 0.4346, 0.3746, 0.3341, 0.3499, 0.3608, 0.367, 0.3683, 0.3687, 0.3689, 0.369, 0.3689, 0.3687, 0.3682, 0.3677, 0.3669, 0.366, 0.365, 0.3638, 0.3624, 0.3609, 0.3592, 0.3573, 0.3553, 0.3531, 0.3508, 0.3483, 0.3456, 0.3428, 0.3398, 0.3366, 0.3333]}
 for name,values in offsets.items():
  g.clips[name]["bones"].setdefault("root",{})["position"]={str(t/20):[0,y,0] for t,y in enumerate(values)}
 g.save(3.1,3.5)
 # Stable alternative oak/ash plank and parchment wear, same UV and alpha.
 alt=g.skin.copy()
 for bone in ("lid","lid_chip","head"):
  for c in g.bones[bone]["cubes"]:
   u,v=c["uv"];w,h,d=c["size"]
   for yy in range(v,v+h+d):
    for xx in range(u,u+2*(w+d)):
     r0,g0,b0,alpha=alt.getpixel((xx,yy))
     if alpha and r0>g0+7 and g0>b0+5:alt.putpixel((xx,yy),(max(0,r0-11),max(0,g0-4),min(255,b0+4),alpha))
 alt.save(ASSET/"textures/entity/coffin_revenant_ash.png",optimize=False)
 # Three independent persistent UUID bits: wood, seal script, cracked
 # lid wear. The original oak and ash files remain byte-identical (0/1).
 # Only intended material UV islands are repainted; alpha and geometry stay.
 seal_cubes=[c for bone in ("seal","seal_tip") for c in g.bones[bone]["cubes"]]
 lid_cubes=list(g.bones["lid_chip"]["cubes"])+[
    c for c in g.bones["lid"]["cubes"] if c["size"][0]>=3 and c["size"][1]>=4 and c["size"][2]==1]
 def pixels(c):
  u,v=c["uv"];w,h,d=c["size"]
  for yy in range(v,v+h+d):
   for xx in range(u,u+2*(w+d)):
    if g.skin.getpixel((xx,yy))[3]:yield xx,yy,xx-u,yy-v
 seal_mask={(x,y) for c in seal_cubes for x,y,_,_ in pixels(c)}
 lid_mask={(x,y) for c in lid_cubes for x,y,_,_ in pixels(c)}
 assert seal_mask and lid_mask and seal_mask.isdisjoint(lid_mask)
 def variant(mask):
  skin=(alt if mask&1 else g.skin).copy()
  if mask&2:
   for c in seal_cubes:
    for xx,yy,u,v in pixels(c):
     rr,gg,bb,alpha=skin.getpixel((xx,yy))
     # Different ink strokes and warm parchment edge wear, not a wood recolor.
     if (u+2*v)%5 in (0,1):rgb=(max(0,rr-57),max(0,gg-67),max(0,bb-42))
     else:rgb=(min(255,rr+10),min(255,gg+4),max(0,bb-6))
     skin.putpixel((xx,yy),(*rgb,alpha))
  if mask&4:
   for c in lid_cubes:
    for xx,yy,u,v in pixels(c):
     # Alternating narrow jagged fractures from rim to plank face; same UV
     # geometry and opaque footprint, no collision or visual ghost holes.
     if (u+2*v+(v//3))%7==0 or (v==0 and (u%4)==0):
      rr,gg,bb,alpha=skin.getpixel((xx,yy))
      skin.putpixel((xx,yy),(max(0,rr-49),max(0,gg-35),max(0,bb-20),alpha))
  return skin
 for mask in range(2,8):
  variant(mask).save(ASSET/f"textures/entity/coffin_revenant_variant_{mask}.png",optimize=False)
def audio():
 dest=ASSET/"sounds/wild/coffin_revenant";sr=24000
 for cue,duration,seed in (("knock",.48,29501),("creak",.8,29502),("splinter",.52,29503)):
  rng=random.Random(seed);y=0.;vals=[]
  for i in range(int(sr*duration)):
   t=i/sr;noise=rng.uniform(-1,1);y=.85*y+.15*noise
   if cue=="knock":
    sig=sum((.63*math.sin(2*math.pi*109*(t-a))+.35*y)*math.exp(-(t-a)*43) for a in (.035,.19) if t>=a)
   elif cue=="creak":
    sig=(.25*math.sin(2*math.pi*(180*t+40*t*t))+.15*math.sin(2*math.pi*(251*t+55*t*t))+.55*y)*math.sin(math.pi*t/duration)**1.2
   else:
    sig=sum((noise-y)*(.8-j*.19)*math.exp(-(t-a)*38) for j,a in enumerate((.01,.095,.245)) if t>=a)
   vals.append(int(32767*max(-1,min(1,sig*.64))))
  with tempfile.TemporaryDirectory() as tmp:
   f=Path(tmp)/"src.wav"
   with wave.open(str(f),"wb") as w:w.setparams((1,2,sr,0,"NONE","not compressed"));w.writeframes(struct.pack("<"+"h"*len(vals),*vals))
   subprocess.run(["ffmpeg","-nostdin","-v","error","-y","-threads","1","-i",str(f),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":
 model()
 if "--audio" in sys.argv:audio()
