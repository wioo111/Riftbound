"""Isolated actual resource/alpha/animation check (no game)."""
import hashlib,json,subprocess
from PIL import Image
from wraith import generate,old
R=old.ASSET
files=[R/'geo/wraith.geo.json',R/'animations/wraith.animation.json',R/'textures/entity/wraith.png',R/'textures/entity/wraith_mist.png']
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
before={str(p.relative_to(R)):sha(p) for p in files}
generate();assert before=={str(p.relative_to(R)):sha(p) for p in files}
g=json.loads(files[0].read_text())["minecraft:geometry"][0];a=json.loads(files[1].read_text())["animations"]
im=Image.open(files[2]);alt=Image.open(files[3]);assert im.size==alt.size==(128,128) and im.mode==alt.mode=="RGBA"
assert im.getchannel("A").tobytes()==alt.getchannel("A").tobytes() and im.tobytes()!=alt.tobytes()
bones={b["name"]:b for b in g["bones"]}
assert all(not bones[b]["cubes"] for b in ["head","arm_l","arm_r","hand_l","hand_r","leg_l","leg_r"])
assert len(bones["mark"]["cubes"])==2
assert len(bones["body"]["cubes"])==6
alpha=[]
for i in range(5):
 b=bones[f"vapour_{i}"];assert len(b["cubes"])==1
 assert b.get("parent")==("body" if i==0 else f"vapour_{i-1}")
 c=b["cubes"][0];u,v=c["uv"];w,h,d=c["size"];alpha.append(im.getpixel((u+d,v+d))[3])
assert alpha==[163,116,81,52,29]
for bone in bones.values():
 assert bone.get("parent") in bones.keys()|{None}
 for c in bone["cubes"]:
  u,v=c["uv"];w,h,d=c["size"];assert min(w,h,d)>0 and u+2*(w+d)<=128 and v+h+d<=128
for k,t in {"idle":48,"walk":22,"listen":22,"action":18,"attack":13,"hurt":9,"death":19}.items():
 c=a[k];assert c["animation_length"]==t/20 and set(c["bones"])<=bones.keys()
 assert all(f"vapour_{i}" in c["bones"] for i in range(5))
 assert all(0<=float(time)<=t/20 for b in c["bones"].values() for channel in b.values() for time in channel)
for k in ["drift","manifest"]:
 f=R/f"sounds/wild/wraith/{k}.ogg";subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True)
 before[str(f.relative_to(R))]=sha(f)
print(json.dumps({"hashes":before,"tail_alpha":alpha,"body_without_limbs":True,"variant_alpha_same":True,"bones":len(bones),"clips":len(a),"audio":2},indent=2))
