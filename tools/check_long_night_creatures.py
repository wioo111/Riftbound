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
    weight, minimum, maximum = gen.SPAWNS[id]
    assert load(spawn)["spawners"]=={"type":f"riftstrata:{id}","weight":weight,"minCount":minimum,"maxCount":maximum}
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
    base={"idle","walk","listen","action","attack","hurt","death"}
    authored={
        "coffin_revenant":{"break_axe","break_fire"},
        "mimic":{"idle_left","walk_left","lure","turn_left","turn_right","exposed_idle","crawl","death_exposed"},
        "night_hag":{"sit","rise"},
        "drowner":{"surface_peek","swim","submerged_idle"},
    }
    assert set(clips)==base | authored.get(id,set())
    assert all(not clips[k].get("loop") and clips[k]["animation_length"]==2.2
               for k in authored.get(id,set()) if k.startswith("break_"))
    assert clips["listen"]["animation_length"]==props[6]/20
    assert all(set(c["bones"])<=names for c in clips.values())
    for clip, ticks in [("attack",18 if id=="mimic" else 13),("hurt",9),("death",19)]:
        assert clips[clip]["animation_length"] == ticks/20
        assert len(clips[clip]["bones"]) >= 4 and not clips[clip].get("loop")

    stats["bones"]+=len(names); stats["clips"]+=len(clips)
    files.extend([geo,skin,anim,spawn,loot])
    final_sounds=load(gen.ASSET/"sounds.json")
    final_en=load(gen.ASSET/"lang/en_us.json");final_zh=load(gen.ASSET/"lang/zh_cn.json")
    extra={"wendigo":{"branch","breath","impact"},"wraith":{"drift","manifest"},
        "coffin_revenant":{"knock","creak","splinter"},"werewolf":{"howl","growl","scrape"},
        "mimic":{"echo_sheep","echo_villager","echo_animal_hurt","echo_door","echo_step","voice_crack"},
        "night_hag":{"hum","basket","curse"},"drowner":{"reverse","swim","shore","enter","leave"},"shriek_wraith":{"inhale"}}
    expected={"hurt","death","alert","action"}|extra[id]
    assert {k.rsplit(".",1)[1] for k in final_sounds if k.startswith(f"night.{id}.")}==expected
    for cue in sorted(expected):
        event=final_sounds[f"night.{id}.{cue}"]
        assert event["subtitle"] in final_en and event["subtitle"] in final_zh
        name=event["sounds"][0];name=name if isinstance(name,str) else name["name"]
        f=gen.ASSET/"sounds"/(name.split(":")[1]+".ogg")
        assert b"vorbis" in f.read_bytes()[:96]
        if "--decode" in sys.argv:
            subprocess.run(["ffmpeg","-v","error","-i",str(f),"-f","null","-"],check=True)
        files.append(f); stats["audio"]+=1
surface=gen.DATA/"forge/biome_modifier/long_night_wraith_surface.json"
surface_tag=gen.DATA/"tags/worldgen/biome/long_night_wraith_surface.json"
assert load(surface)["biomes"]=="#riftstrata:long_night_wraith_surface"
assert list(load(surface)["spawners"][k] for k in ("weight","minCount","maxCount"))==list(gen.WRAITH_SURFACE_SPAWN)
assert load(surface_tag)=={"replace":False,"values":["minecraft:"+b for b in gen.WRAITH_SURFACE_BIOMES]}
assert not set(load(surface_tag)["values"]) & set(load(gen.DATA/"forge/biome_modifier/long_night_wraith.json")["biomes"])
files.extend((surface,surface_tag))
assert len({hashlib.sha256(f.read_bytes()).digest() for f in files if f.suffix==".ogg"})==stats["audio"]
before={p:p.read_bytes() for p in files}
gen.generate()
assert all(p.read_bytes()==data for p,data in before.items())
print("long_night_creatures PASS",stats,"files",len(before))
