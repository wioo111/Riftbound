"""Strict isolated generated asset checks, no gameplay claims."""
import hashlib,json,subprocess
from PIL import Image
from werewolf import model,ASSET
files=[ASSET/'geo/werewolf.geo.json',ASSET/'animations/werewolf.animation.json',ASSET/'textures/entity/werewolf.png',ASSET/'textures/entity/werewolf_ash.png']
def h(p):return hashlib.sha256(p.read_bytes()).hexdigest()
original={str(p.relative_to(ASSET)):h(p) for p in files}
model(); assert original=={str(p.relative_to(ASSET)):h(p) for p in files}
geo=json.loads(files[0].read_text())["minecraft:geometry"][0]
a=json.loads(files[1].read_text())["animations"];im=Image.open(files[2]);variant=Image.open(files[3])
assert im.size==variant.size==(128,128) and im.mode==variant.mode=="RGBA"
assert im.getchannel("A").tobytes()==variant.getchannel("A").tobytes() and im.tobytes()!=variant.tobytes()
bones={b["name"]:b for b in geo["bones"]}
assert {"head","jaw","ear_l","ear_r","ear_tip","tail","tail_tip","hock_l","hock_r","rag_l","rag_r","mane"}<=bones.keys()
for b in bones.values():
 assert b.get("parent") in bones.keys()|{None}
 for c in b["cubes"]:
  u,v=c["uv"];w,y,d=c["size"];assert min(w,y,d)>0 and u+2*(w+d)<=128 and v+y+d<=128 and im.getpixel((u+d,v+d))[3]
for k,t in {"idle":48,"walk":22,"listen":17,"action":18,"attack":13,"hurt":9,"death":19}.items():
 clip=a[k];assert clip["animation_length"]==t/20 and set(clip["bones"])<=bones.keys()
 assert all(0<=float(time)<=t/20 for b in clip["bones"].values() for keyframes in b.values() for time in keyframes)
for cue in ("howl","growl","scrape"):
 f=ASSET/f"sounds/wild/werewolf/{cue}.ogg"
 subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True)
 original[str(f.relative_to(ASSET))]=h(f)
print(json.dumps({"files":original,"bones":len(bones),"cuboids":sum(len(x["cubes"])for x in bones.values()),"clips":list(a),"sounds_decoded":3,"same_variant_alpha":True},indent=2))
