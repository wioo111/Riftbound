"""#293 Wendigo: independent editable art, seven legacy clips and dedicated cues.

When the common generator invokes enhance(rig, windup) before saving the Wendigo,
the identical output can also be regenerated independently by this module.
"""
from pathlib import Path
import sys, math, random, wave, struct, subprocess, tempfile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import long_night_creatures as old
from wildlife_assets import Rig
Z=[0,0,0]
def pose(clip,bone,channel,frames):
 clip["bones"].setdefault(bone,{})[channel]={str(t/20):v for t,v in frames.items()}
def enhance(g,windup):
 assert g.id=="wendigo" and windup==24
 # Keep original approved main torso, splayed legs, linked branches.
 # Permanent asymmetric chipped left branch; a second tip is independent
 # so the renderer can hide that distal branch by stable entity UUID.
 left=g.bones["antler_0"]["cubes"]
 right=g.bones["antler_1"]["cubes"]
 left.pop(5)
 # The omitted terminal also owns the far-right twig; remove its final
 # disconnected ends while preserving the trunk and main inner branch.
 del left[11:]
 g.joint("antler_variant",(7.7,42,-2.9),"antler_1")
 g.bones["antler_variant"]["cubes"]=[right.pop(-1),right.pop(-1)]
 # A second physical break is on the shorter left inner fork, never its
 # shared stem. Move only its connected distal two blocks, preserving UV,
 # coordinates, pivot motion and the full unbroken existing silhouette.
 g.joint("antler_left_tip",(-5.6,40.75,-5.7),"antler_0")
 g.bones["antler_left_tip"]["cubes"]=left[7:9]
 del left[7:9]
 # Dense vertical shoulder fringe and visible exposed vertebrae are real
 # separately articulated cuboids. Their material is the existing carbon/ash palette.
 g.joint("mane",(0,26,3),"body")
 for side in (-1,1):
  for i in range(3):
   g.box("mane",(side*(5+i)-.5,21-i,4),(1,5,2),2,(-7,0,side*(7+i*5)))
 for i in range(3):
  g.box("mark",(-.5,24+i*2,7-i*.25),(1,1,2),1)
 # The unlit orbital recesses overlap the face, with no glowing highlights.
 for c in g.bones["head"]["cubes"][-4:]:
  if c["size"] in ([2,2,1],[1,1,1]):
   u,v=c["uv"];w,h,d=c["size"]
   for y in range(v,v+h+d):
    for x in range(u,u+2*(w+d)):
     pix=g.skin.getpixel((x,y))
     if pix[3]:g.skin.putpixel((x,y),(4,5,6,255))
 # The proportions are scaled by the actual root in ALL clips rather than
 # changing box dimensions and invalidating the original packed UV atlas.
 # At 44.5px old maximum, height is now 54.7px (3.42m).
 for clip in g.clips.values():
  pose(clip,"root","scale",{0:[1.08,1.23,1.08]})
 # Root is spatially constrained; during ordinary stalk motion preserve
 # erect spine and splayed hocks while the shoulder breathes and head leads.
 idle=g.clips["idle"]
 pose(idle,"body","rotation",{0:[9,0,0],12:[10,0,1],24:[9,0,0],36:[8,0,-1],48:[9,0,0]})
 pose(idle,"head","rotation",{0:[-9,0,0],12:[-10,-13,-2],24:[-9,-13,-2],36:[-8,0,0],48:[-9,0,0]})
 pose(idle,"mane","rotation",{0:Z,12:[3,0,0],24:Z,36:[-3,0,0],48:Z})
 walk=g.clips["walk"]
 pose(walk,"body","rotation",{0:[11,0,-3],11:[11,0,3],22:[11,0,-3]})
 pose(walk,"head","rotation",{0:[-11,0,2],11:[-11,0,-2],22:[-11,0,2]})
 pose(walk,"mane","rotation",{0:[5,0,2],5:[-7,0,0],11:[5,0,-2],16:[-7,0,0],22:[5,0,2]})
 # Original server's 24-tick commitment. First look, then lift antlers,
 # plant forelimbs and drive into a low four-limb pounce at release.
 listen=g.clips["listen"]
 pose(listen,"body","rotation",{0:[10,0,0],5:[10,0,0],12:[-9,0,0],17:[20,0,0],23:[48,0,0],24:[48,0,0]})
 pose(listen,"head","rotation",{0:[-10,0,0],5:[-15,0,0],12:[9,0,0],17:[-20,0,0],24:[-41,0,0]})
 pose(listen,"arm_l","rotation",{0:Z,12:[-8,0,-10],17:[-50,0,-14],24:[-64,0,-14]})
 pose(listen,"arm_r","rotation",{0:Z,12:[-8,0,10],17:[-50,0,14],24:[-64,0,14]})
 pose(listen,"leg_l","rotation",{0:Z,12:Z,17:[-12,0,0],24:[-27,0,-4]})
 pose(listen,"leg_r","rotation",{0:Z,12:Z,17:[-12,0,0],24:[-27,0,4]})
 action=g.clips["action"]
 pose(action,"body","rotation",{0:[48,0,0],3:[55,0,0],5:[51,0,1],11:[47,0,0],14:[23,0,0],18:Z})
 pose(action,"head","rotation",{0:[-41,0,0],3:[-45,0,0],11:[-38,0,0],18:Z})
 for sign,side in ((1,"l"),(-1,"r")):
  pose(action,"arm_"+side,"rotation",{0:[-64,0,-sign*14],3:[-63-sign*15,0,-sign*9],7:[-63+sign*13,0,-sign*9],11:[-63,0,-sign*9],18:Z})
  pose(action,"leg_"+side,"rotation",{0:[-27,0,-sign*4],3:[-18+sign*18,0,-sign*4],7:[-18-sign*18,0,-sign*4],11:[-16,0,0],18:Z})
  pose(action,"mane","rotation",{0:[13,0,0],5:[-13,0,0],11:[4,0,0],18:Z})
 # Lower and rock the shoulders in the wall-impact/hurt clip; on the server
 # the already existing Charger.brake(true) triggers this same hurt clip.
 pose(g.clips["hurt"],"mane","rotation",{0:Z,2:[-17,0,13],5:[9,0,-6],9:Z})
 # Pose-only floor compensation sampled at each tick from these real
 # Gecko transforms. The same tick/attack state is not changed.
 offsets={
   "idle":[.2243,.2338,.2432,.2525,.2617,.2709,.2799,.2888,.2977,.3064,.315,.3236,.332,.3236,.315,.3064,.2977,.2888,.2799,.2709,.2617,.2525,.2432,.2338,.2243,.2359,.2473,.2587,.2699,.2811,.2922,.3032,.3141,.3248,.3355,.3461,.3566,.3461,.3355,.3248,.3141,.3032,.2922,.2811,.2699,.2587,.2473,.2359,.2243],
   "walk":[-.0012,.0727,.0181,-.0915,.06,.1759,.1759,.06,-.0915,.0181,.0727,-.0012,.0727,.0181,-.0915,.06,.1759,.1759,.06,-.0915,.0181,.0727,-.0012],
   "listen":[.2086,.2086,.2086,.2086,.2086,.2086,.2354,.2122,.1389,.1217,.2843,.3968,.4588,.381,.2077,.0878,.1454,.1088,.0573,-.0525,-.2206,-.4463,-.729,-1.0676,-.8624],
   "action":[-.8624,-.7504,.2877,1.3053,.3982,-.7163,-.5189,-.1522,-.4666,-.9094,-1.4788,-2.0948,-1.1808,-.4928,-.0394,.1303,.2038,.1804,.06],
   "attack":[.1116,.2718,.4926,.6776,.5165,.3288,.1523,.4643,.437,.3937,.3343,.2589,.1674,.06],
   "hurt":[.06,1.1711,1.6916,1.6031,1.4666,1.2817,1.0484,.7668,.4371,.06],
   "death":[.06,.2814,.4874,.6798,.8602,1.0392,1.0557,.9255,.6645,.8916,.9663,.949,1.4993,2.5384,3.6209,4.7448,4.3096,3.9098,3.5819,4.3265]
 }
 for name,values in offsets.items():
     assert len(values)==round(g.clips[name]["animation_length"]*20)+1
     pose(g.clips[name],"root","position",{t:[0,y,0] for t,y in enumerate(values)})
def bone_pixels(g):
 # Recolour only existing authored skull/muzzle bone and antler UV faces.
 # Eye sockets and the jaw remain untouched; no atlas-wide color shift.
 cubes=[*g.bones["head"]["cubes"][:2]]
 for name,bone in g.bones.items():
  if name.startswith("antler"):cubes.extend(bone["cubes"])
 pixels=set()
 for c in cubes:
  u,v=c["uv"];w,h,d=c["size"]
  for x in range(u,u+2*(w+d)):
   for y in range(v,v+h+d):
    if g.skin.getpixel((x,y))[3]:pixels.add((x,y))
 return pixels

def save_variants(g):
 # Stable three-bone-pigment family; the original ivory base stays exact.
 # Luminance variations survive instead of applying a flat recolour.
 for suffix,channels in (("ashen",(.77,.90,1.05)),("ochre",(1.07,.86,.61))):
  image=g.skin.copy()
  for xy in bone_pixels(g):
   p=image.getpixel(xy)
   image.putpixel(xy,tuple(max(0,min(255,round(p[i]*channels[i])))for i in range(3))+(p[3],))
  image.save(old.ASSET/f"textures/entity/wendigo_{suffix}.png",optimize=False)

def generate_visual():
 old.rig_for("wendigo",old.MODELS["wendigo"][2],39,24)
def generate_audio():
 dest=old.ASSET/"sounds/wild/wendigo"
 # Deterministic synthesized dry branch crack, growl, and a damped wall thud.
 # No external samples.
 sr=24000
 for cue,duration,seed in (("branch",.62,29301),("breath",1.18,29302),("impact",.48,29303)):
  rng=random.Random(seed); y=0; values=[]
  for i in range(int(sr*duration)):
   t=i/sr; white=rng.uniform(-1,1); y=.88*y+.12*white
   if cue=="branch":
    signal=sum(math.exp(-max(0,t-a)*58)*(white-y)*(.9-j*.14) for j,a in enumerate((.028,.13,.278)) if t>=a)
   elif cue=="breath":
    signal=(.32+.35*math.sin(math.pi*t/duration)**2)*math.sin(2*math.pi*(59*t-8*t*t))+.62*y
    signal*=math.sin(math.pi*t/duration)**1.2
   else:
    signal=(math.sin(2*math.pi*(77*t-14*t*t))*.8+.6*y)*math.exp(-t*13)+.4*(white-y)*math.exp(-t*58)
   v=int(max(-1,min(1,signal*.64))*32767);values.append(v)
  with tempfile.TemporaryDirectory() as tmp:
   wav=Path(tmp)/"source.wav"
   with wave.open(str(wav),"wb") as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(values),*values))
   out=dest/(cue+".ogg")
   subprocess.run(["ffmpeg","-nostdin","-loglevel","error","-y","-threads","1","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(out)],check=True)
if __name__=="__main__":
 generate_visual()
 if "--audio" in sys.argv:generate_audio()
