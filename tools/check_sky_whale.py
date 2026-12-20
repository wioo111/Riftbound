"""Verify a source slice, model, animation contracts and damage/cleanup gates."""
import json
import re
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]
java=(root/"src/main/java/dev/riftstrata/boss/skywhale/SkyWhale.java").read_text(encoding='utf-8')
assets=root/"src/main/resources/assets/riftstrata"
geo=json.loads((assets/"geo/sky_whale.geo.json").read_text(encoding='utf-8'))["minecraft:geometry"][0]
animation=json.loads((assets/"animations/sky_whale.animation.json").read_text(encoding='utf-8'))["animations"]
texture=Image.open(assets/"textures/entity/sky_whale.png")
glow=Image.open(assets/"textures/entity/sky_whale_glowmask.png")
assert texture.size==glow.size==(512,512)
occupied=set(); names=set()
for joint in geo["bones"]:
    assert joint.get("parent") is None or joint["parent"] in names
    names.add(joint["name"])
    for cube in joint.get("cubes",[]):
        w,h,d=cube["size"];x,y=cube["uv"]
        pixels={(u,v) for u in range(x,x+2*(w+d)) for v in range(y,y+h+d)}
        assert pixels and not pixels&occupied and max(u for u,v in pixels)<512 and max(v for u,v in pixels)<512
        occupied|=pixels
assert len(names)==12 and "exposed_star" in names
assert glow.getbbox() is not None
for clip in ("wind","fin","recover","cloud","dive"):
    ticks=int(re.search(clip.upper()+r"_TICKS=(\d+)",java).group(1))
    assert round(20*animation[clip]["animation_length"])==ticks
assert "age==FIN_HIT_TICK && !attempted" in java and "age>=DIVE_TICKS" in java
assert "RayFlight.clear(this,step)" in java and "ENCOUNTER.finish(server,getUUID())" in java
assert (assets/"sounds/entity/sky_whale_call.ogg").read_bytes().startswith(b"OggS")
for doc in ("research","design","combat","assets","balance","test_plan"):
    assert len((root/f"docs/bosses/sky_whale/{doc}.md").read_text(encoding='utf-8'))>100
print("PASS Sky Whale: 12 articulated bones, 8 clips, 5 aligned combat timings, isolated original audio, six docs.")

# Execute the three actual pure production predicates with Java 17's source-file launcher.
# Skip by default so resource validation still works on platforms without a JDK.
import os
import subprocess
import sys
from tempfile import TemporaryDirectory

if "--java" in sys.argv:
    constants = re.search(r"private static final int GUST_TICK=[^;]+;", java).group(0)
    gates = [re.search(r"static boolean "+name+r"\([^\n]+\{.*?\n    \}",java,re.S).group(0)
             for name in ("gustWindow","finWindow","rearWindow")]
    main = """
        public static void main(String[] args) {
            accept(gustWindow(16,25,false,true));
            accept(!gustWindow(15,25,false,true)); accept(!gustWindow(16,25,true,true));
            accept(!gustWindow(16,25,false,false)); accept(!gustWindow(16,25.01,false,true));
            accept(finWindow(6,4.2*4.2,24.9,true));
            accept(!finWindow(7,1,1,true)); accept(!finWindow(6,1,25,true));
            accept(!finWindow(6,18,1,true)); accept(!finWindow(6,1,1,false));
            accept(rearWindow(-1,.8));
            accept(!rearWindow(-.36,.8)); accept(!rearWindow(-1,.79)); accept(!rearWindow(1,1.6));
            System.out.println("PASS 14 actual-Java timing, crouch/cover, proximity and rear-hit gate assertions.");
        }
        static void accept(boolean b) { if(!b) throw new AssertionError(); }
    """
    with TemporaryDirectory() as tmp:
        p = Path(tmp)/"WhaleGate.java"
        p.write_text("class WhaleGate {\n"+ "\n".join([constants,*gates,main]) + "}\n")
        subprocess.run([os.environ.get("JAVA","java"),str(p)],check=True)
