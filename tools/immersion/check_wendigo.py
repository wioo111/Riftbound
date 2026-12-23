"""Isolated resource regression; does not invoke the shared generation entry."""
import json,hashlib,subprocess
from pathlib import Path
from PIL import Image
import wendigo
R=wendigo.old.ASSET
files=[R/'geo/wendigo.geo.json',R/'animations/wendigo.animation.json',R/'textures/entity/wendigo.png',R/'textures/entity/wendigo_ashen.png',R/'textures/entity/wendigo_ochre.png']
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
assert bones["antler_left_tip"]["parent"]=="antler_0"
assert len(bones["antler_variant"]["cubes"])==len(bones["antler_left_tip"]["cubes"])==2
# No allocation change of existing UVs, and both branches terminate at an
# independent physically connected distal segment, not a detached fragment.
allocated=set()
for b in bones.values():
 for c in b["cubes"]:
  u,v=c["uv"];w,height,d=c["size"]
  for x in range(u,u+2*(w+d)):
   for y in range(v,v+height+d):
    assert (x,y) not in allocated
    allocated.add((x,y))
def touching(a,b):
 return all(a["origin"][i] <= b["origin"][i]+b["size"][i]+1e-8 and
            b["origin"][i] <= a["origin"][i]+a["size"][i]+1e-8 for i in range(3))
for tip in ("antler_variant","antler_left_tip"):
 root=bones[bones[tip]["parent"]]["cubes"]; pieces=bones[tip]["cubes"]
 assert any(touching(c,k) for c in root for k in pieces)
 assert touching(*pieces)
paint=set(); sockets=set()
for b in bones.values():
 for i,c in enumerate(b["cubes"]):
  u,v=c["uv"];w,height,d=c["size"]
  used={(x,y)for x in range(u,u+2*(w+d))for y in range(v,v+height+d)if skin.getpixel((x,y))[3]}
  if b["name"].startswith("antler") or b["name"]=="head" and i<2:paint|=used
  if b["name"]=="head" and i>=3:sockets|=used
assert paint and sockets and not paint&sockets
assert all(skin.getpixel(xy)==(4,5,6,255)for xy in sockets)
pigments=[]
for f in files[3:]:
 image=Image.open(f)
 changed={(x,y)for x in range(128)for y in range(128)if image.getpixel((x,y))!=skin.getpixel((x,y))}
 assert changed==paint and all(image.getpixel(xy)==skin.getpixel(xy)for xy in sockets)
 assert image.getchannel("A").tobytes()==skin.getchannel("A").tobytes()
 pigments.append({"file":f.name,"pixels_changed":len(changed),"sha":h(f)})
assert pigments[0]["sha"]!=pigments[1]["sha"]
# Java Math.floorMod(msb,3), low two lsb bits. Test positive/negative signed
# halves, all twelve combinations, and UUID textual round-trip stability.
import uuid
def java_signed(n):return n if n<2**63 else n-2**64
def selection(u):
 return (java_signed(u.int>>64)%3,(u.int&1)!=0,(u.int&2)!=0)
seeds=[uuid.UUID(int=((m%(2**64))<<64)|(l%(2**64)))for m in range(-9,10)for l in range(-8,9)]
assert len({selection(u)for u in seeds})==12
assert all(selection(u)==selection(uuid.UUID(str(u)))for u in seeds)

for cue in ("branch","breath","impact"):
 f=R/f"sounds/wild/wendigo/{cue}.ogg"; assert b"vorbis" in f.read_bytes()[:100]
 subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True)
 before[str(f.relative_to(R))]=h(f)
print(json.dumps({"status":"offline resource only","files":before,"bone_count":len(bones),"cuboids":sum(len(b["cubes"]) for b in bones.values()),"lengths_preserved":True,"cues_decoded":3,"variant_bones":["antler_variant","antler_left_tip"],"pigments":pigments,"uuid_roundtrip":len(seeds),"variant_combinations":12},indent=2))
