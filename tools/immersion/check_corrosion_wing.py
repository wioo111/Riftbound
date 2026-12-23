"""Actual independent procedural asset validation; no Forge assertions."""
import hashlib,json,subprocess
from PIL import Image
from corrosion_wing import model,ASSET,prefix
paths=[ASSET/'geo/corrosion_wing.geo.json',ASSET/'animations/corrosion_wing.animation.json',ASSET/'textures/entity/corrosion_wing.png']
h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
before={str(p.relative_to(ASSET)):h(p)for p in paths};model();assert before=={str(p.relative_to(ASSET)):h(p)for p in paths}
geo=json.loads(paths[0].read_text())["minecraft:geometry"][0];a=json.loads(paths[1].read_text())["animations"];im=Image.open(paths[2]);assert im.mode=="RGBA" and im.size==(128,128)
bones={b["name"]:b for b in geo["bones"]};assert {"wing_l","wing_r","wing_tip_l","wing_tip_r","tail","hook","sac","head","claw_l","claw_r","torn_web"}<=bones.keys()
for b in bones.values():
 assert b.get("parent") in bones.keys()|{None}
 for c in b["cubes"]:
  u,v=c["uv"];w,y,d=c["size"];assert min(w,y,d)>0 and u+2*(w+d)<=128 and v+y+d<=128 and im.getpixel((u+d,v+d))[3]
expect={"fly":12,"warn_left":12,"dive_left":8,"warn_right":12,"dive_right":8,"recover":18,"hurt":8,"death":20,"perched":48,"unfold":8}
assert set(a)=={prefix+k for k in expect}
for k,t in expect.items():
 clip=a[prefix+k];assert clip["animation_length"]==t/20 and set(clip["bones"])<=bones.keys()
 assert all(0<=float(time)<=t/20 for b in clip["bones"].values() for channel in b.values() for time in channel)
assert a[prefix+"perched"]["bones"]["root"]["rotation"]["0.0"]==[0,0,180]
assert a[prefix+"unfold"]["bones"]["root"]["rotation"]["0.4"]==[0,0,0]
for cue in ("membrane","drip"):
 f=ASSET/f"sounds/wild/corrosion_wing/{cue}.ogg";subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True);before[str(f.relative_to(ASSET))]=h(f)
print(json.dumps({"hashes":before,"bones":len(bones),"cuboids":sum(len(b["cubes"]) for b in bones.values()),"clips":expect,"audio_decoded":2},indent=2))
