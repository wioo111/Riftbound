"""#294 Wraith: preserves the approved single body, front eyes and continuous taper."""
import sys,math,random,tempfile,wave,struct,subprocess
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import long_night_creatures as old
from wildlife_assets import Rig
Z=[0,0,0]
def pose(c,b,channel,frames):c["bones"].setdefault(b,{})[channel]={str(t/20):v for t,v in frames.items()}
def enhance(g,windup):
 assert g.id=="wraith" and windup==22
 # The approved shape and connected existing five sub-bones remain; visual
 # tail grouped as three taper bands (163/116, 81/52, 29) without any extra forms.
 # Emphasize negative space in two face recesses, do not add head/legs/arms.
 for cube in g.bones["mark"]["cubes"]:
  u,v=cube["uv"];w,h,d=cube["size"]
  for y in range(v,v+h+d):
   for x in range(u,u+2*(w+d)):
    p=g.skin.getpixel((x,y))
    if p[3]:g.skin.putpixel((x,y),(29,37,50,205))
 # Partially faded edge-notches only on the two outer torso voxel faces.
 # No hole through the central silhouette, nor a separate mask or decoration.
 for cube in g.bones["body"]["cubes"][:2]:
  u,v=cube["uv"];w,h,d=cube["size"]
  for x,y in ((u+d,v+d+1),(u+d+w-1,v+d+h-2),
              (u+2*d+w,v+d+h-2),(u+2*d+2*w-1,v+d+2)):
   p=g.skin.getpixel((x,y))
   if p[3]:g.skin.putpixel((x,y),(*p[:3],min(p[3],52)))
 # Always reset all tail rotations (including nonlooping reactions), so
 # client steering overlays have a deterministic source pose each frame.
 for name,clip in g.clips.items():
  end=round(clip["animation_length"]*20)
  for i in range(5):
   bone=f"vapour_{i}"
   if name in ("idle","walk"):
    phase=i*3;mid=end//2; amp=2+i*1.6
    # A single drape responds progressively later along the taper.
    frames={0:[0,-amp,0],min(end-2,max(1,mid+phase//2)):[2,amp,0],end:[0,-amp,0]}
   elif name in ("listen","action"):
    crest=(end-1 if name=="listen" else 5)
    frames={0:Z,crest:[3,(-1 if i%2==0 else 1)*(2+i),-1],end:Z}
   else:
    frames={0:Z,max(1,end//2):[1,2+i,0],end:Z}
   pose(clip,bone,"rotation",frames)
 # Keep the original root-death ground compensation. A tiny body float
 # animates as one continuous ghost, not individual flapping parts.
 idle=g.clips["idle"]
 pose(idle,"root","position",{0:[0,.15,0],12:[0,.75,0],24:[0,1.05,0],36:[0,.45,0],48:[0,.15,0]})
 pose(idle,"body","rotation",{0:[2,0,0],24:[4,0,0],48:[2,0,0]})
 walk=g.clips["walk"]
 pose(walk,"root","position",{0:[0,.55,0],11:[0,.85,0],22:[0,.55,0]})
 pose(walk,"body","rotation",{0:[8,0,0],11:[9,0,0],22:[8,0,0]})
 # Warning before the actual release uses a modest silhouette contraction.
 # No lightning, glow gimmicks or extra appendages.
 pose(g.clips["listen"],"body","scale",{0:[.90,1.01,.92],8:[.96,1,1],18:[1.06,.98,1],22:[1.06,.98,1]})
 pose(g.clips["action"],"body","scale",{0:[1.06,.98,1],5:[1.08,.95,1.03],18:[1,1,1]})
 # Ground correction only during the previous hurt pivot, otherwise keep float.
 offsets=[0, 0, 1.8263, 0.9098, 0, 0, 0, 0, 0, 0]
 pose(g.clips["hurt"],"root","position",{t:[0,y,0] for t,y in enumerate(offsets)})
def save_variant(g):
 # Stable spectral cool-vs-neutral variant, exact same per-pixel alpha.
 variant=g.skin.copy()
 for y in range(variant.height):
  for x in range(variant.width):
   r,gc,b,a=variant.getpixel((x,y))
   if a:variant.putpixel((x,y),(min(255,r+9),min(255,gc+4),max(0,b-5),a))
 variant.save(old.ASSET/"textures/entity/wraith_mist.png",optimize=False)
def generate():
 saved=Rig.save
 def save(g,h,w):
  enhance(g,22)
  saved(g,h,max(w,3.6))
  save_variant(g)
 Rig.save=save
 try:old.rig_for("wraith",old.MODELS["wraith"][2],30,22)
 finally:Rig.save=saved
def audio():
 dest=old.ASSET/"sounds/wild/wraith";sr=24000
 for cue,duration,seed in (("drift",1.2,29401),("manifest",.43,29402)):
  rng=random.Random(seed);y=0.;phase=0.;vals=[]
  for i in range(int(sr*duration)):
   t=i/sr;white=rng.uniform(-1,1);y=.91*y+.09*white
   if cue=="drift":
    phase+=2*math.pi*(64+9*math.sin(t*5))/sr
    signal=(.23*math.sin(phase)+.13*math.sin(phase*2)+.72*y)*math.sin(math.pi*t/duration)**1.8
   else:
    phase+=2*math.pi*(167+230*t/duration)/sr
    env=math.sin(math.pi*t/duration)**.8*math.exp(-t*4)
    signal=(.33*math.sin(phase)+.22*math.sin(phase*1.5)+.35*y)*env
   vals.append(int(32767*max(-1,min(1,signal*.72))))
  with tempfile.TemporaryDirectory() as d:
   src=Path(d)/"tone.wav"
   with wave.open(str(src),"wb") as f:f.setparams((1,2,sr,0,"NONE","not compressed"));f.writeframes(struct.pack("<"+"h"*len(vals),*vals))
   subprocess.run(["ffmpeg","-nostdin","-v","error","-y","-threads","1","-i",str(src),"-c:a","libvorbis","-q:a","4",str(dest/(cue+".ogg"))],check=True)
if __name__=="__main__":
 generate()
 if "--audio" in sys.argv:audio()
