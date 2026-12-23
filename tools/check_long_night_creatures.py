"""Static production asset verification; no Forge gameplay assertion."""
import hashlib
import json
import subprocess
import sys
from PIL import Image
import long_night_creatures as gen

def load(path):
    return json.loads(path.read_text(encoding="utf8"))

files=list(gen.TOOLS.glob("*.json"))
stats={"species":len(gen.MODELS),"bones":0,"cuboids":0,"clips":0,"audio":0}
sounds=load(gen.TOOLS/"sounds.json")
en,zh=(load(gen.TOOLS/(code+".json")) for code in ("en_us","zh_cn"))
assert len(gen.MODELS)==8 and len(sounds)==32 and len(en)==40 and set(en)==set(zh)
for id,props in gen.MODELS.items():
    geo=gen.ASSET/f"geo/{id}.geo.json"; skin=gen.ASSET/f"textures/entity/{id}.png"
    anim=gen.ASSET/f"animations/{id}.animation.json"
    spawn=gen.DATA/f"forge/biome_modifier/long_night_{id}.json"
    loot=gen.DATA/f"loot_tables/entities/{id}.json"
    assert load(spawn)["spawners"]["type"]==f"riftstrata:{id}" and load(spawn)["spawners"]["maxCount"]==1
    assert load(loot)["pools"][0]["entries"][0]["name"].startswith("minecraft:")
    model=load(geo)["minecraft:geometry"][0]
    im=Image.open(skin)
    assert im.mode=="RGBA" and im.size==(128,128)
    names={b["name"] for b in model["bones"]}
    assert "root" in names
    for bone in model["bones"]:
        assert bone.get("parent") in names | {None}
        for cube in bone["cubes"]:
            x,y=cube["uv"]; w,h,d=cube["size"]
            assert min(w,h,d)>0 and x+2*(w+d)<=128 and y+h+d<=128 and im.getpixel((x+d,y+d))[3]
            stats["cuboids"]+=1
    clips=load(anim)["animations"]
    assert set(clips)=={"idle","walk","listen","action","attack","hurt","death"}
    assert clips["listen"]["animation_length"]==props[6]/20
    assert all(set(c["bones"])<=names for c in clips.values())
    for clip, ticks in [("attack",13),("hurt",9),("death",19)]:
        assert clips[clip]["animation_length"] == ticks/20
        assert len(clips[clip]["bones"]) >= 4 and not clips[clip].get("loop")

    stats["bones"]+=len(names); stats["clips"]+=len(clips)
    files.extend([geo,skin,anim,spawn,loot])
    for cue in ("hurt","death","alert","action"):
        event=sounds[f"night.{id}.{cue}"]
        assert event["subtitle"] in en
        f=gen.ASSET/"sounds"/(event["sounds"][0].split(":")[1]+".ogg")
        assert b"vorbis" in f.read_bytes()[:96]
        if "--decode" in sys.argv:
            subprocess.run(["ffmpeg","-v","error","-i",str(f),"-f","null","-"],check=True)
        files.append(f); stats["audio"]+=1
assert len({hashlib.sha256(f.read_bytes()).digest() for f in files if f.suffix==".ogg"})==32
before={p:p.read_bytes() for p in files}
gen.generate()
assert all(p.read_bytes()==data for p,data in before.items())
print("long_night_creatures PASS",stats,"files",len(before))
