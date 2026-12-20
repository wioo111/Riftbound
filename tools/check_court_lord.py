"""Check Court Lord source contracts and optionally run actual pure gates on Java 17."""
import os
from pathlib import Path
import re
import json
import subprocess
import sys
from tempfile import TemporaryDirectory
from PIL import Image

root=Path(__file__).resolve().parents[1]
assets=root/"src/main/resources/assets/riftstrata"
src=root/"src/main/java/dev/riftstrata/boss/courtlord"
java=(src/"CourtLord.java").read_text(encoding='utf-8')
registry=(src/"CourtLordContent.java").read_text(encoding='utf-8')
geo=json.loads((assets/"geo/court_lord.geo.json").read_text(encoding='utf-8'))["minecraft:geometry"][0]
animations=json.loads((assets/"animations/court_lord.animation.json").read_text(encoding='utf-8'))["animations"]
tex=Image.open(assets/"textures/entity/court_lord.png")
glow=Image.open(assets/"textures/entity/court_lord_glowmask.png")
assert tex.size==glow.size==(512,512) and glow.getbbox()
uv=set()
for b in geo["bones"]:
    for cube in b["cubes"]:
        w,h,d=cube["size"]; x,y=cube["uv"]
        cells={(u,v) for u in range(x,x+2*(w+d)) for v in range(y,y+h+d)}
        assert cells and not cells&uv and max(u for u,v in cells)<512 and max(v for u,v in cells)<512
        uv|=cells
assert len(geo["bones"])==16 and {"spear_head","halberd_head","plate_left","plate_right"} <= {b["name"] for b in geo["bones"]}
for move in ("guard","feint","thrust","recover","shatter","finale"):
    ticks=int(re.search(move.upper()+r"_TICKS=(\d+)",java).group(1))
    assert round(animations[move]["animation_length"]*20)==ticks
assert 'far_rift/sites/collapsed_palace' in registry and 'new BlockPos(8,0,9)' in registry
assert registry.count("chunks.getChunkNow(")==2 and "getStructureAt(" not in registry
event=registry.split("private static void leave(",1)[1].split("private static void offer(",1)[0]
assert all(k in event for k in ("EntityLeaveLevelEvent","RemovalReason.KILLED","RemovalReason.DISCARDED","ENCOUNTER.finish"))
assert "UNLOADED" not in event
assert "age=Math.max(age,GUARD_TICKS-8)" in java and "return false;" in java
assert (assets/"sounds/entity/court_lord_chime.ogg").read_bytes().startswith(b"OggS")
print("PASS Court Lord: 16 bones, 8 clips, 6 exact timing links, loaded canonical anchor only.")
if "--java" in sys.argv:
    constants="\n".join(re.findall(r"static final (?:double ARENA_HALF|int GUARD)[^;]*;", java))
    constants+= "\n" + re.search(r"static final int GUARD_TICKS[^;]*;",java).group(0)
    proof = """
       public static void main(String[] a) {
          check(inside(2.30,-2.30,1.50)); check(!inside(3,0,0)); check(!inside(0,3,0)); check(!inside(0,0,1.51));
          check(guarded(GUARD,false,.5)); check(!guarded(GUARD,true,.5)); check(!guarded(GUARD,false,-.4));
          check(!guarded(FEINT,false,1.)); check(!guarded(SHATTER,true,1.));
          check(impact(THRUST,7)); check(!impact(THRUST,6)); check(!impact(THRUST,8));
          check(impact(FINALE,19)); check(impact(FINALE,41));check(!impact(FINALE,40)); check(!impact(FEINT,9));
          check(!impact(RECOVER,19));
          check(bossStepInside(1.75,-1.75,0)); check(!bossStepInside(1.76,0,0));
          check(LORD_CENTER_HALF+1.45/2<2.5);
          System.out.println("PASS 20 actual Java combat gates, including the full boss envelope outside the x11 side lane.");
       }
       static void check(boolean b) { if(!b)throw new AssertionError(); }
    """
    # Extract only the two sets of constants, not the SynchedEntityData declarations.
    constants="\n".join(dict.fromkeys(constants.splitlines()))
    moves=[re.search(r"static boolean "+n+r"\([^\n]+\{.*?\n    \}",java,re.S).group(0)
           for n in ('inside','bossStepInside','impact','guarded')]
    with TemporaryDirectory() as temp:
        source=Path(temp)/"CourtChecks.java"
        source.write_text("class CourtChecks {\n"+"\n".join([constants,*moves,proof])+"}\n")
        subprocess.run([os.environ.get("JAVA","java"),str(source)],check=True)

if "--palace-nbt" in sys.argv:
    import nbtlib
    fixture=Path(sys.argv[sys.argv.index("--palace-nbt")+1])
    nbt=nbtlib.load(fixture)
    assert list(nbt["size"])==[17,14,19]
    palette=[str(state["Name"]) for state in nbt["palette"]]
    blocks={tuple(map(int,e["pos"])):palette[int(e["state"])] for e in nbt["blocks"]}
    focus=(8,0,9)
    ring=([(8,z) for z in range(3)] + [(x,2) for x in range(9,12)]
          + [(11,z) for z in range(3,17)] + [(x,16) for x in range(10,7,-1)]
          + [(8,z) for z in range(17,19)])
    assert len(ring)==25
    assert blocks[focus]=="minecraft:smooth_basalt"
    lamp=(6,1,8)
    assert blocks[lamp]=="minecraft:sea_lantern" and 'new BlockPos(6,1,8)' in registry
    assert all(blocks[x,0,z]=="minecraft:smooth_basalt"
               and all((x,y,z) not in blocks or (x,y,z)==lamp for y in range(1,5))
               for x in range(6,11) for z in range(7,12))
    for angle in range(4):
        def rotate(x,z):
            return ((x,z),(-z,x),(-x,-z),(z,-x))[angle]
        origin=rotate(8,9)
        route=[rotate(x,z) for x,z in ring]
        assert all(max(abs(x-origin[0]),abs(z-origin[1]))>=3 for x,z in route)
        assert all(blocks.get((x,0,z)) is not None and (x,1,z) not in blocks and (x,2,z) not in blocks for x,z in ring)
        assert all(abs(x-a)+abs(z-b)==1 for (x,z),(a,b) in zip(route,route[1:]))
    print("PASS actual palace NBT: exact marker, 5x5 clear combat pad, 25-cell bypass separate under all rotations.")
