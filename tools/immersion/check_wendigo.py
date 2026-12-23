"""Isolated resource regression; does not invoke the shared generation entry."""
import json,hashlib,subprocess
from pathlib import Path
from PIL import Image
import wendigo
R=wendigo.old.ASSET
files=[R/'geo/wendigo.geo.json',R/'animations/wendigo.animation.json',R/'textures/entity/wendigo.png']
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
before={str(p.relative_to(R)):h(p) for p in files}
wendigo.generate_visual()
assert before=={str(p.relative_to(R)):h(p) for p in files}
geo=json.loads(files[0].read_text())["minecraft:geometry"][0]
anim=json.loads(files[1].read_text())["animations"]
skin=Image.open(files[2]); assert skin.size==(128,128) and skin.mode=="RGBA"
bones={b["name"]:b for b in geo["bones"]}
assert {"root","body","head","mane","antler_0","antler_1","antler_variant","leg_l","leg_r"} <= bones.keys()
for b in bones.values():
 assert b.get("parent") in bones.keys()|{None}
 for c in b["cubes"]:
  u,v=c["uv"];w,y,d=c["size"];assert min(w,y,d)>0 and u+2*(w+d)<=128 and v+y+d<=128 and skin.getpixel((u+d,v+d))[3]
assert len(anim)==7
for clip,ticks in {"idle":48,"walk":22,"listen":24,"action":18,"attack":13,"hurt":9,"death":19}.items():
 a=anim[clip]
 assert a["animation_length"]==ticks/20 and a["bones"]["root"]["scale"]=={"0.0":[1.08,1.23,1.08]}
 assert set(a["bones"])<=set(bones)
 assert all(0<=float(t)<=ticks/20 for b in a["bones"].values() for channel in b.values() for t in channel)
assert bones["antler_variant"]["parent"]=="antler_1"
for cue in ("branch","breath","impact"):
 f=R/f"sounds/wild/wendigo/{cue}.ogg"; assert b"vorbis" in f.read_bytes()[:100]
 subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True)
 before[str(f.relative_to(R))]=h(f)
print(json.dumps({"status":"offline resource only","files":before,"bone_count":len(bones),"cuboids":sum(len(b["cubes"]) for b in bones.values()),"lengths_preserved":True,"cues_decoded":3,"variant_bone":"antler_variant"},indent=2))
