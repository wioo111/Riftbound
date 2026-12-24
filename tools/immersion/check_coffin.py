"""Generate only the isolated creature; inspect actual UV, clip lengths, audio and variant."""
import hashlib,json,subprocess
from PIL import Image
from coffin import model,ASSET
files=[ASSET/'geo/coffin_revenant.geo.json',ASSET/'animations/coffin_revenant.animation.json',ASSET/'textures/entity/coffin_revenant.png',ASSET/'textures/entity/coffin_revenant_ash.png']
files.extend(ASSET/f"textures/entity/coffin_revenant_variant_{i}.png" for i in range(2,8))
h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest();before={str(p.relative_to(ASSET)):h(p) for p in files}
model();assert before=={str(p.relative_to(ASSET)):h(p) for p in files}
g=json.loads(files[0].read_text())["minecraft:geometry"][0];a=json.loads(files[1].read_text())["animations"];im=Image.open(files[2]);alt=Image.open(files[3])
assert im.size==alt.size==(128,128) and im.mode==alt.mode=="RGBA"
assert im.getchannel("A").tobytes()==alt.getchannel("A").tobytes() and im.tobytes()!=alt.tobytes()
bones={b["name"]:b for b in g["bones"]}
# Independently reconstruct exact allocated UV island footprints from authored geo.
def uv_mask(cubes):
 out=set()
 for c in cubes:
  u,v=c["uv"];w,hh,d=c["size"]
  out.update((x,y) for x in range(u,u+2*(w+d)) for y in range(v,v+hh+d) if im.getpixel((x,y))[3])
 return out
seal=uv_mask([c for n in ("seal","seal_tip") for c in bones[n]["cubes"]])
damage=uv_mask(list(bones["lid_chip"]["cubes"])+[c for c in bones["lid"]["cubes"] if c["size"][0]>=3 and c["size"][1]>=4 and c["size"][2]==1])
wood=uv_mask([c for n in ("lid","lid_chip","head") for c in bones[n]["cubes"]])
assert seal and damage and not seal&damage
variants=[Image.open(p).convert("RGBA") for p in files[2:]]
assert len(variants)==8 and len({v.tobytes() for v in variants})==8
for v in variants:assert v.size==(128,128) and v.getchannel("A").tobytes()==im.getchannel("A").tobytes()
def changed(p,q):return {(x,y) for x in range(128) for y in range(128) if p.getpixel((x,y))!=q.getpixel((x,y))}
for bit,mask in [(1,wood),(2,seal),(4,damage)]:
 for i in range(8):
  if i&bit:continue
  delta=changed(variants[i],variants[i|bit])
  assert delta and delta<=mask,(bit,i,len(delta),delta-mask)
  # Seal and lid damage changes never bleed into each other's exact UV masks.
  if bit==2:assert not delta&damage
  if bit==4:assert not delta&seal
print("COFFIN_VARIANTS PASS eight stable combinations, all 12 one-bit pairs nonempty and UV-contained, unchanged alpha",len(wood),len(seal),len(damage))
assert bones["lid"]["parent"]=="head" and bones["mark"]["parent"]=="head" and bones["lid_chip"]["parent"]=="lid"
assert bones["seal"]["parent"]=="lid" and bones["seal_tip"]["parent"]=="seal"
assert len(bones["head"]["cubes"])>=20 and len(bones["lid"]["cubes"])>=12
for bone in bones.values():
 assert bone.get("parent") in bones.keys()|{None}
 for c in bone["cubes"]:
  u,v=c["uv"];w,y,d=c["size"];assert min(w,y,d)>0 and u+2*(w+d)<=128 and v+y+d<=128 and im.getpixel((u+d,v+d))[3]
expect={"idle":48,"walk":22,"listen":16,"action":18,"attack":13,"hurt":9,"death":19,"break_axe":44,"break_fire":44}
assert set(a)==expect.keys()
for k,t in expect.items():
 c=a[k];assert c["animation_length"]==t/20 and set(c["bones"])<=bones.keys()
 assert all(0<=float(time)<=t/20 for b in c["bones"].values() for channel in b.values() for time in channel)
maxangle=lambda name:max(x[1] for x in a[name]["bones"]["lid"]["rotation"].values())
assert [maxangle(n) for n in ["hurt","break_axe","break_fire"]]==[19,34,56]
for cue in ["knock","creak","splinter"]:
 f=ASSET/f"sounds/wild/coffin_revenant/{cue}.ogg"; subprocess.run(["ffmpeg","-nostdin","-v","error","-threads","1","-i",str(f),"-f","null","-"],check=True);before[str(f.relative_to(ASSET))]=h(f)
print(json.dumps({"files":before,"bones":len(bones),"cuboids":sum(len(x["cubes"]) for x in bones.values()),"clips":expect,"ordinary_axe_fire_lid_angles":[19,34,56],"same_variant_alpha":True,"independent_variants":8,"uv_pairs":12,"audio_decoded":3},indent=2))
