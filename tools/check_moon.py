"""Moon Lord anatomy and packaged asset checks; runtime Forge/client evidence is separate."""
from pathlib import Path
from PIL import Image
from tempfile import TemporaryDirectory
import hashlib
import json
import os
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/riftbound"
DATA = RES / "data/riftbound"
DEV = ROOT / ".local"
DEV.mkdir(exist_ok=True)

def load(path): return json.loads(path.read_text(encoding="utf-8"))
def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()

def resources():
    files = []
    for eid, lengths in (("moon_lord", dict(idle=42, beam=72, left_volley=53, right_volley=53,
                                           tongue=55, recovery=55, core=82, death=20)),
                         ("moon_true_eye", dict(idle=32))):
        geometry = ASSETS / f"geo/{eid}.geo.json"
        texture = ASSETS / f"textures/entity/{eid}.png"
        animations = ASSETS / f"animations/{eid}.animation.json"
        files.extend((geometry, texture, animations))
        g = load(geometry)["minecraft:geometry"][0]
        desc = g["description"]
        assert desc["identifier"] == f"geometry.{eid}"
        seen = set()
        for b in g["bones"]:
            name = b["name"]
            assert name not in seen and b.get("parent","") in seen|{""}
            seen.add(name)
            for cube in b["cubes"]:
                w,h,d = cube["size"]
                u,v = cube["uv"]
                assert min(w,h,d)>0 and u>=0 and v>=0 and u+2*(w+d)<=desc["texture_width"] and v+h+d<=desc["texture_height"]
        if eid == "moon_lord":
            assert ({f"{i}_{j}" for i in ("forehead","left_palm","right_palm") for j in ("iris","lid","rupture")} | {"core_plate","core_light","tongue"}) <= seen
        with Image.open(texture) as image:
            assert image.size==(desc["texture_width"], desc["texture_height"])
            image.verify()
        clips = load(animations)["animations"]
        assert set(clips)=={f"animation.{eid}.{name}" for name in lengths}
        for name,duration in lengths.items():
            clip = clips[f"animation.{eid}.{name}"]
            assert round(clip["animation_length"]*20)==duration and clip["loop"]==(name!="death")
            for joint,channels in clip["bones"].items():
                assert joint in seen
                assert all(0<=float(t)<=duration/20 for ch in channels.values() for t in ch)
    for item in ("celestial_sigil","lunar_ward","luminite_shard"):
        model = ASSETS / f"models/item/{item}.json"
        sprite = ASSETS / f"textures/item/{item}.png"
        files.extend((model,sprite))
        assert load(model)["textures"]["layer0"]==f"riftbound:item/{item}"
        with Image.open(sprite) as image:
            assert image.mode=="RGBA" and image.size==(32,32)
            image.verify()
    for item in ("celestial_sigil","lunar_ward"):
        recipe = DATA / f"recipes/{item}.json"
        unlock = DATA / f"advancements/{item}_recipe.json"
        files.extend((recipe,unlock))
        assert load(recipe)["result"]["item"]==f"riftbound:{item}"
        assert load(unlock)["rewards"]["recipes"]==[f"riftbound:{item}"]
        assert "eidolon" not in recipe.read_text(encoding="utf-8")
    egg = ASSETS / "models/item/moon_lord_spawn_egg.json"
    reward = DATA / "loot_tables/entities/moon_lord.json"
    eye = DATA / "loot_tables/entities/moon_true_eye.json"
    unlock = DATA / "advancements/break_the_moon.json"
    files.extend((egg,reward,eye,unlock))
    assert load(egg)["parent"]=="minecraft:item/template_spawn_egg"
    assert load(eye)["pools"]==[]
    data = load(reward)["pools"][0]
    assert data["conditions"]==[{"condition":"minecraft:killed_by_player"}]
    assert data["entries"][0]["name"]=="riftbound:luminite_shard"
    assert load(unlock)["criteria"]["kill"]["conditions"]["entity"]["type"]=="riftbound:moon_lord"
    for lang in ("en_us","zh_cn"):
        p = ASSETS / f"lang/{lang}.json"
        assert all(key in load(p) for key in ("entity.riftbound.moon_true_eye","entity.riftbound.moon_lord",
            "item.riftbound.celestial_sigil","item.riftbound.lunar_ward","item.riftbound.luminite_shard",
            "riftbound.moon.end_only","riftbound.moon.space","riftbound.moon.ward_hint","riftbound.moon.kill"))
    recorded={f:digest(f) for f in files}
    env=dict(os.environ,PYTHONPATH=str(ROOT/"tools"),PYTHONDONTWRITEBYTECODE="1")
    subprocess.run([sys.executable,str(ROOT/"tools/bosses/moon_lord.py")],env=env,check=True)
    assert recorded=={f:digest(f) for f in files}, "Moon asset generation must be deterministic"
    return files

def geometry_logic():
    moon=ROOT/"src/main/java/dev/riftbound/moon"
    fixture=ROOT/"tools/fixtures/moon/MoonAnatomyTest.java"
    jdk=os.environ.get("JAVA_HOME")
    javac=str(Path(jdk)/"bin"/("javac.exe" if os.name=="nt" else "javac")) if jdk else "javac"
    java=str(Path(jdk)/"bin"/("java.exe" if os.name=="nt" else "java")) if jdk else "java"
    with TemporaryDirectory(prefix="moon-check-",dir=DEV) as tmp:
        subprocess.run([javac,"--release","17","-d",tmp,str(moon/"MoonAnatomy.java"),str(fixture)],check=True)
        subprocess.run([java,"-cp",tmp,"MoonAnatomyTest"],check=True)

def jar_check(jar, files):
    with zipfile.ZipFile(jar) as z:
        expected={"dev/riftbound/moon/"+name+".class" for name in ("MoonPart","MoonAnatomy","MoonLord","MoonTrueEye","MoonContent")}
        expected.update("dev/riftbound/moon/MoonContent$"+name+".class" for name in ("Sigil","Ward"))
        expected.add("dev/riftbound/client/MoonRenderer$Model.class")
        assert expected<=set(z.namelist())
        assert not any("Moon" in n and "Probe" in n for n in z.namelist())
        assert all(z.read(f.relative_to(RES).as_posix())==f.read_bytes() for f in files)

if __name__=="__main__":
    files=resources()
    geometry_logic()
    if len(sys.argv)>1:
        jar_check(sys.argv[1],files)
        print("PASS production Moon classes and exact resource bytes")
    print("PASS 20 Moon resources: anatomy art/UVs, animation timing, loot, crafting, localization and regeneration")
