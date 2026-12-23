"""Independently verify generated stele assets, not Forge behavior."""
import json,hashlib,subprocess
from PIL import Image
from stele_bearer import model,ASSET
files=[ASSET/'geo/stele_bearer.geo.json',ASSET/'animations/stele_bearer.animation.json',ASSET/'textures/entity/stele_bearer.png',ASSET/'textures/entity/stele_bearer_worn.png']
h=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
orig={str(f.relative_to(ASSET)):h(f) for f in files};model();assert orig=={str(f.relative_to(ASSET)):h(f) for f in files}
g=json.loads(files[0].read_text())["minecraft:geometry"][0];a=json.loads(files[1].read_text())["animations"];im=Image.open(files[2]);other=Image.open(files[3]);assert im.mode==other.mode=="RGBA" and im.size==other.size==(128,128)
assert im.getchannel("A").tobytes()==other.getchannel("A").tobytes() and im.tobytes()!=other.tobytes()
bones={b["name"]:b for b in g["bones"]};assert {"kit","chipped_corner","chain_l","chain_r","shin_l","shin_r","hand_l","hand_r"}<=bones.keys()
assert bones["chipped_corner"]["parent"]=="kit" and bones["kit"]["parent"]=="body"
for b in bones.values():
 assert b.get("parent") in bones.keys()|{None}
 for c in b["cubes"]:
  u,v=c["uv"];w,y,d=c["size"];assert min(w,y,d)>0 and u+2*(w+d)<=128 and v+y+d<=128 and im.getpixel((u+d,v+d))[3]
expect={"idle":50,"walk":22,"listen":13,"hurt":9,"attack":16,"action":19,"death":19}
assert set(a)==set(expect)
for k,t in expect.items():
 clip=a[k];assert clip["animation_length"]==t/20 and set(clip["bones"])<=bones.keys()
 assert all(0<=float(time)<=t/20 for b in clip["bones"].values() for channel in b.values() for time in channel)
# Main stone itself, independently measurable solid height and width.
stone=bones["kit"]["cubes"][0];assert stone["size"]==[16,26,5]
for k in ("drag","chain","fall"):
 f=ASSET/f"sounds/wild/stele_bearer/{k}.ogg";subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True);orig[str(f.relative_to(ASSET))]=h(f)
print(json.dumps({"hashes":orig,"bones":len(bones),"cuboids":sum(len(x["cubes"])for x in bones.values()),"clips":expect,"audio_decoded":3,"variant_alpha_same":True},indent=2))
