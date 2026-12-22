"""Original Sky Whale plates, skeleton, chart markings and deterministic source cue."""
from pathlib import Path
import sys
import math
import struct
import subprocess
import wave
from tempfile import TemporaryDirectory
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from rig import *

colors.update(whale_ink="122138",whale_blue="345572",whale_teal="337985",whale_silver="90b5ba",
              whale_gold="cfb883",whale_star="fae5b0",whale_eye="291f3a",whale_flash="73dfed",
              whale_crease="24445b")
bone("root",[0,18,0])
bone("torso",[0,18,0],"root")
bone("jaw",[0,13,-23],"torso")
bone("tail_peduncle",[0,18,21],"torso")
bone("tail_hinge",[0,20,43],"tail_peduncle")
bone("dorsal",[0,36,12],"torso")
bone("left_fin",[21,12,-18],"torso")
bone("right_fin",[-21,12,-18],"torso")
bone("left_tip",[37,11,-8],"left_fin")
bone("right_tip",[-37,11,-8],"right_fin")
bone("dorsal_shutter",[0,31,15],"torso")
bone("exposed_star",[0,31,15],"torso")
# Broad at the pectoral shoulder; six positively attached bevel plates sweep back
# toward the tail join. Keep the body compact, distinct fluke and gold navigation
# trim, and leave all attack/weakpoint geometry outside these plates untouched.
for origin,size,mat in [
    ((0,20,-7),(33,23,41),"whale_blue"),((0,19,-17),(45,13,27),"whale_teal"),
    ((0,19,9),(29,18,31),"whale_blue"),((0,17,-35),(23,11,17),"whale_ink"),
    ((0,13,-26),(34,11,24),"whale_silver"),((0,11,-9),(31,11,36),"whale_silver"),
    ((0,31,-5),(28,10,46),"whale_ink"),((0,34,1),(16,6,32),"whale_blue"),
    ((0,10,14),(22,10,21),"whale_teal"),((0,20,23),(19,12,16),"whale_ink"),
    ((0,23,-38),(25,5,11),"whale_blue"),((0,9,9),(18,6,21),"whale_teal")
]:
    box("torso",origin,size,mat)
for sgn in (1,-1):
    box("torso",(sgn*15,18.5,-31),(11,12,21),"whale_ink",[0,-20*sgn,0])
    box("torso",(sgn*17,24,-7),(12,9,32),"whale_blue",[0,-10*sgn,27*sgn])
    box("torso",(sgn*14,15,11),(10,12,23),"whale_teal",[0,-15*sgn,-20*sgn])
box("jaw",(0,11,-30),(30,5,21),"whale_silver")
box("jaw",(0,13,-39),(25,2,7),"whale_crease")
for side,sym in [("left",1),("right",-1)]:
    for i in range(5):
        box("jaw",(sym*(4+i*2.55),8,-25+i*.45),(1,1,17-i),"whale_crease",[0,0,sym*10])
    box("torso",(sym*20,22,-26),(6,4,7),"whale_eye",[0,-18*sym,0])
    box("torso",(sym*23,22,-26),(1,2,3),"whale_flash",[0,-18*sym,0])
    for i in range(3):
        box("torso",(sym*(20-2*i),24+i*2,-13+i*8),(2,1,6),"whale_gold",[0,0,sym*26])
    box(side+"_fin",(sym*29,12,-14),(20,5,13),"whale_ink",[0,-28*sym,-12*sym])
    box(side+"_fin",(sym*30,10,-11),(19,3,9),"whale_silver",[0,-28*sym,-12*sym])
    box(side+"_tip",(sym*43,11,-1),(19,3,10),"whale_teal",[0,-36*sym,-9*sym])
    box(side+"_tip",(sym*49,11,5),(10,2,4),"whale_gold",[0,-36*sym,-10*sym])
    box("tail_hinge",(sym*11,20,50),(27,5,19),"whale_ink",[0,24*sym,0])
    box("tail_hinge",(sym*20,21,53),(22,3,11),"whale_teal",[0,34*sym,0])
    box("tail_hinge",(sym*26,21,55),(12,2,5),"whale_gold",[0,34*sym,0])
box("tail_peduncle",(0,20,33),(17,13,24),"whale_teal")
box("tail_hinge",(0,20,45),(12,8,17),"whale_ink")
box("dorsal",(0,37,15),(5,11,14),"whale_ink",[-28,0,0])
box("dorsal_shutter",(0,34,16),(10,3,13),"whale_gold",[-9,0,0])
box("exposed_star",(0,34,16),(6,6,6),"whale_star",[0,45,0])
box("exposed_star",(0,37,16),(3,3,3),"whale_flash",[0,-45,0])
save("geo/sky_whale.geo.json",{"format_version":"1.12.0","minecraft:geometry":[{
    "description":{"identifier":"geometry.riftstrata.sky_whale","texture_width":N,"texture_height":N,
                   "visible_bounds_width":14,"visible_bounds_height":9,"visible_bounds_offset":[0,2,0]},
    "bones":list(bones.values())}]})
(atlas_path:=ASSETS/"textures/entity/sky_whale.png").parent.mkdir(parents=True,exist_ok=True)
atlas.save(atlas_path)
glow=Image.new("RGBA",atlas.size,(0,0,0,0))
for mat,rect in regions:
    if mat in ("whale_flash","whale_star"):
        glow.paste(atlas.crop(rect).convert("RGBA"),rect)
glow.save(ASSETS/"textures/entity/sky_whale_glowmask.png")

def action(name,ticks,profiles,loop=False):
    tracks={}
    for t,pitch,roll,flap,tail,shutter,jaw in profiles:
        for joint,values in {
            "torso":[pitch,0,roll],"left_fin":[0,0,flap],"right_fin":[0,0,-flap],
            "left_tip":[0,0,flap*.45],"right_tip":[0,0,-flap*.45],
            "tail_peduncle":[tail,0,0],"tail_hinge":[tail*.7,0,0],
            "dorsal_shutter":[shutter,0,0],"jaw":[jaw,0,0],
        }.items():
            tracks.setdefault(joint,{})[t]=values
    clip(name,ticks,tracks,loop)
action("cruise",60,[(0,0,0,1,-5,0,0),(15,4,4,12,8,0,0),(30,1,0,1,2,0,0),
        (45,-4,-4,-10,-10,0,0),(60,0,0,1,-5,0,0)],True)
action("wind",26,[(0,0,0,0,0,0,0),(8,-7,-9,22,-10,0,4),(18,-8,11,46,7,0,8),(26,-12,10,58,5,0,10)])
action("fin",12,[(0,-12,10,58,5,0,10),(6,8,-12,-35,-14,0,0),(12,0,0,4,0,4,0)])
action("recover",94,[(0,0,0,0,0,55,0),(24,0,0,-3,2,78,2),(60,0,0,3,-2,78,1),(94,0,0,0,0,55,0)],True)
action("cloud",32,[(0,0,0,2,0,0,0),(12,-15,6,-25,18,0,0),(32,20,-8,5,-12,0,0)])
action("dive",16,[(0,20,-8,5,-12,0,0),(7,26,0,22,13,0,0),(16,-3,0,0,1,0,0)])
action("retreat",32,[(0,-8,0,10,1,0,0),(16,-11,3,-9,-5,0,0),(32,-8,0,10,1,0,0)],True)
action("death",52,[(0,0,0,0,0,0,0),(22,12,-17,-24,-18,40,17),(52,33,-52,-42,-24,75,21)])
save("animations/sky_whale.animation.json",{"format_version":"1.8.0","animations":clips})

if "--audio" in sys.argv:
    target=ASSETS/"sounds/entity/sky_whale_call.ogg"
    target.parent.mkdir(parents=True,exist_ok=True)
    with TemporaryDirectory() as tmp:
        wav=Path(tmp)/"call.wav"
        rate=22050
        pcm=[]
        dt=1/rate
        for i in range(int(rate*2.12)):
            t=i*dt
            level=min(1,t*6,max(0,(2.12-t)*3))*(.73+.12*math.cos(16*t))
            phase=math.tau*(91*t-9*t*t+2*t*t*t)
            tone=.56*math.sin(phase)+.22*math.sin(phase*2.03+.65*math.sin(8*t))+.12*math.sin(phase*.51)
            pcm.append(struct.pack("<h",round(27000*level*tone)))
        with wave.open(str(wav),"wb") as f:
            f.setnchannels(1);f.setsampwidth(2);f.setframerate(rate);f.writeframes(b"".join(pcm))
        subprocess.run(["ffmpeg","-loglevel","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","4",str(target)],check=True)
print("Sky Whale:",len(bones),"bones,",len(clips),"clips,",sum(len(v["cubes"]) for v in bones.values()),"individual cuboids")
