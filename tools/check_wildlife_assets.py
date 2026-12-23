"""Static checks for the #255 source/art bundle; does not boot Minecraft."""
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

from PIL import Image

from check_asset_regeneration import generation_digest
from wildlife_assets import ASSET, DATA, MODELS, ROOT, SUBS, TOOLS


def load(path):
    return json.loads(path.read_text(encoding="utf8"))


def check():
    java = ROOT / "src/main/java/dev/riftstrata/world/wildlife"
    registry = (java / "WildCreatures.java").read_text()
    names = set(re.findall(r'type\("([a-z_]+)"', registry))
    assert names == set(MODELS)
    locale = [load(TOOLS / f"{name}.json") for name in ("en_us", "zh_cn")]
    sounds = load(TOOLS / "sounds.json")
    assert set(locale[0]) == set(locale[1]) and len(locale[0]) == 52
    assert len(sounds) == 42
    hashes = set()
    bones_count = 0
    boxes_count = 0
    for mob in MODELS:
        geometry = load(ASSET / f"geo/{mob}.geo.json")["minecraft:geometry"][0]
        assert geometry["description"]["identifier"] == f"geometry.{mob}"
        bones = geometry["bones"]
        names = [bone["name"] for bone in bones]
        assert len(names) == len(set(names)) >= 7
        boxes = []
        for i, bone in enumerate(bones):
            assert "parent" not in bone or bone["parent"] in names[:i]
            boxes += bone["cubes"]
        assert len(boxes) >= 16
        bones_count += len(bones)
        boxes_count += len(boxes)
        with Image.open(ASSET / f"textures/entity/{mob}.png") as skin:
            assert skin.mode == "RGBA"
            assert skin.getchannel("A").getextrema() == (0, 255)
            assert len(skin.getcolors(65536)) > 40
            for box in boxes:
                w, h, d = box["size"]
                u, v = box["uv"]
                assert min(w, h, d) > 0 and min(u, v) >= 0
                assert u + 2 * (w + d) <= skin.width and v + h + d <= skin.height
        clips = load(ASSET / f"animations/{mob}.animation.json")["animations"]
        assert {"idle", "walk", "attack", "hurt", "death", "listen", "action"} <= clips.keys()
        assert clips["walk"]["loop"] is True
        for clip in clips.values():
            assert set(clip["bones"]) <= set(names)
            for bone in clip["bones"].values():
                for curve in bone.values():
                    assert max(map(float, curve)) <= clip["animation_length"]
                    assert all(len(point) == 3 for point in curve.values())
        final_sounds=load(ASSET/"sounds.json")
        final_locale=[load(ASSET/"lang"/f"{name}.json") for name in ("en_us","zh_cn")]
        extra={"bell_keeper":{"ring","step"},"red_clad_ghost":{"cloth","appear"},"stele_bearer":{"drag","chain","fall"},"lampless_watchman":{"clink","failure"},"ash_feather_hunter":{"feather","draw","release"},"iron_mask_prisoner":{"drag"},"corpse_dog":{"pant","growl","gnaw"},"acid_beetle":{"slither","vent"}}
        known=set(SUBS)|extra.get(mob,set())
        assert {key.rsplit(".",1)[1] for key in final_sounds if key.startswith(f"wild.{mob}.")} == known
        for cue in known:
            entry = final_sounds[f"wild.{mob}.{cue}"]
            assert entry["subtitle"] in final_locale[0] and entry["subtitle"] in final_locale[1]
            path = ASSET / f"sounds/wild/{mob}/{cue}.ogg"
            audio = path.read_bytes()
            assert audio.startswith(b"OggS") and b"vorbis" in audio[:100]
            names=[v if isinstance(v,str) else v["name"] for v in entry["sounds"]]
            assert names == [f"riftstrata:wild/{mob}/{cue}"]
            hashes.add(hashlib.sha256(audio).digest())
        loot = load(DATA / f"loot_tables/entities/{mob}.json")
        assert loot["pools"][0]["entries"][0]["name"].startswith("minecraft:")
        assert loot["pools"][0]["conditions"][0]["condition"] == "minecraft:killed_by_player"
    assert len(hashes) == 58

    # Source is reproducible independently of the offline audio encoder version.
    files = sorted({p for mob in MODELS for p in (
        ASSET / f"geo/{mob}.geo.json", ASSET / f"animations/{mob}.animation.json",
        ASSET / f"textures/entity/{mob}.png", DATA / f"loot_tables/entities/{mob}.json")})
    files += [TOOLS / f"{name}.json" for name in ("en_us", "zh_cn", "sounds")]
    # Check PNG pixel and rendering metadata, not Pillow/zlib's compression
    # bytes. Use a fresh authoring directory so checks never alter shipped art.
    with TemporaryDirectory(prefix="riftstrata-wildlife-source-") as tmp:
        scratch = Path(tmp)
        script = scratch / "tools" / "wildlife_assets.py"
        script.parent.mkdir()
        shutil.copyfile(ROOT / "tools" / script.name, script)
        for dep in ("generate_far_rift_creatures.py","rig.py","immersion_silent_miner.py","immersion_iron_prisoner.py","immersion_bone_stitcher.py","immersion_bone_stitcher_grounding.json"):
            shutil.copyfile(ROOT/"tools"/dep,scratch/"tools"/dep)
        shutil.copytree(ROOT/"tools/immersion_red_ghost",scratch/"tools/immersion_red_ghost")
        shutil.copytree(ROOT/"tools/immersion_watchman",scratch/"tools/immersion_watchman")
        shutil.copyfile(ROOT/"tools/generate_ash_feather_hunter_immersion.py",scratch/"tools/generate_ash_feather_hunter_immersion.py")
        shutil.copyfile(ROOT/"tools/generate_corpse_dog_immersion.py",scratch/"tools/generate_corpse_dog_immersion.py")
        (scratch/"tools/immersion").mkdir()
        shutil.copyfile(ROOT/"tools/immersion/stele_bearer.py",scratch/"tools/immersion/stele_bearer.py")
        shutil.copyfile(ROOT/"tools/immersion/acid_beetle.py",scratch/"tools/immersion/acid_beetle.py")
        for file in files:
            (scratch / file.relative_to(ROOT)).parent.mkdir(parents=True, exist_ok=True)
        subprocess.run([sys.executable, "-B", str(script)], cwd=scratch, check=True)
        for file in files:
            regenerated = scratch / file.relative_to(ROOT)
            assert generation_digest(file) == generation_digest(regenerated), file.relative_to(ROOT)
    print(f"PASS: 10 entities, {bones_count} bones, {boxes_count} UV cubes, 58 unique Vorbis clips; "
          "43 base regenerated files match JSON bytes (newline-normalized) and decoded PNG pixels/metadata.")


if __name__ == "__main__":
    check()
