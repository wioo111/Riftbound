"""Check template entity and authored rig without claiming live worldgen."""
import gzip
import json
import os
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess
import sys

from PIL import Image

from check_abyss import nbt_lite
import abyss

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/riftbound"
ASSET_PATHS = ("geo/wreck_hermit.geo.json", "animations/wreck_hermit.animation.json",
               "textures/entity/wreck_hermit.png")


def check():
    tagpath = abyss.ROOT / "structures/abyss"
    for name, thermal in (("trench", False), ("thermal", True)):
        original = nbt_lite(gzip.decompress((tagpath / (name+".nbt")).read_bytes()))
        result = nbt_lite(gzip.decompress((tagpath / (name+"_living.nbt")).read_bytes()))
        assert result["entities"] == [{"pos":[14.5,24.,7.5],"blockPos":[14,24,7],
                                       "nbt":{"id":"riftbound:wreck_hermit","PersistenceRequired":1}}]
        assert not original["entities"]
        assert {k:v for k,v in result.items() if k!="entities"} == {k:v for k,v in original.items() if k!="entities"}
        model = abyss.generate(thermal,living=True)
        assert model.blocks[14,23,7][0][0] == "minecraft:dark_oak_planks"
        # Dry shelter/route not touched. Opposing flank cells and immediate rear afford maneuver.
        for x,y,z in ((14,24,7),(15,24,7),(13,24,7),(14,25,8)):
            assert model.blocks[x,y,z][0][0] == "minecraft:water"
    pool=json.loads((abyss.ROOT/"worldgen/template_pool/abyss/trench.json").read_bytes())
    assert [(e["element"]["location"],e["weight"]) for e in pool["elements"]] == [
        ("riftbound:abyss/trench_living",2),("riftbound:abyss/thermal_living",1)]
    assert not (abyss.ROOT/"forge/biome_modifier/wreck_hermit.json").exists()
    doc = json.loads((ASSETS / ASSET_PATHS[0]).read_bytes())["minecraft:geometry"][0]
    assert len(doc["bones"]) == 13
    texture = Image.open(ASSETS / ASSET_PATHS[2])
    assert texture.size == (128,128)
    known, uv = set(), set()
    for bone in doc["bones"]:
        assert "parent" not in bone or bone["parent"] in known
        known.add(bone["name"])
        for c in bone["cubes"]:
            u,v=c["uv"]
            w,h,d=c["size"]
            patch={(x,y) for x in range(u,u+2*(w+d)) for y in range(v,v+h+d)}
            assert patch and not uv & patch
            assert all(0<=x<128 and 0<=y<128 for x,y in patch)
            uv|=patch
    clips=json.loads((ASSETS / ASSET_PATHS[1]).read_bytes())["animations"]
    assert set(clips)=={"idle","scuttle","withdraw","shell","emerge","tell","snap","hurt","death"}
    assert [round(20*clips[n]["animation_length"]) for n in ("withdraw","emerge","tell","snap")]==[6,18,12,9]
    java=(ROOT/"src/main/java/dev/riftbound/world/abyss/WreckHermit.java").read_text()
    assert java.count("doHurtTarget(opponent)") == 1
    assert "== SHELL && from != null && source.getEntity() != null && forward(from)" in java
    assert "damage * .3F" in java and ">= .55" in java
    assert "WreckHome" in java and "MobCategory" not in java and ".getStructure" not in java

    with TemporaryDirectory() as tmp:
        subprocess.run([sys.executable,str(ROOT/"tools/world/wreck_hermit.py"),"--output",tmp],check=True,
                       env=dict(os.environ,PYTHONDONTWRITEBYTECODE="1"))
        assert all((ASSETS/p).read_bytes()==(Path(tmp)/p).read_bytes() for p in ASSET_PATHS)

    print("PASS wreck_hermit: 2 historical templates unchanged, 2 living variants each with one crab, "
          "13 bones, 9 clips, spawn footing/flanks and action timings consistent. Forge and restart pending.")


if __name__=="__main__":
    check()
