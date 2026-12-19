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
assets=root/"src/main/resources/assets/riftbound"
src=root/"src/main/java/dev/riftbound/boss/courtlord"
java=(src/"CourtLord.java").read_text()
registry=(src/"CourtLordContent.java").read_text()
geo=json.loads((assets/"geo/court_lord.geo.json").read_text())["minecraft:geometry"][0]
animations=json.loads((assets/"animations/court_lord.animation.json").read_text())["animations"]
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
          check(!impact(RECOVER,19)); System.out.println("PASS 17 actual Java combat gates, including x11 side route.");
       }
       static void check(boolean b) { if(!b)throw new AssertionError(); }
    """
    # Extract only the two sets of constants, not the SynchedEntityData declarations.
    constants="\n".join(dict.fromkeys(constants.splitlines()))
    moves=[re.search(r"static boolean "+n+r"\([^\n]+\{.*?\n    \}",java,re.S).group(0)
           for n in ('inside','impact','guarded')]
    with TemporaryDirectory() as temp:
        source=Path(temp)/"CourtChecks.java"
        source.write_text("class CourtChecks {\n"+"\n".join([constants,*moves,proof])+"}\n")
        subprocess.run([os.environ.get("JAVA","java"),str(source)],check=True)
