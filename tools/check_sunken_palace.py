"""Both exact template variants plus Java dry/saturated pressure contract; no world launch."""
import os
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

import generate_ancient as n
import generate_expansion_dungeons as d
from generate_sunken_palace import build_palace, check_palace

root=Path(__file__).resolve().parents[1]
data=n.ROOT
for variant in (0,1):
    check_palace(build_palace(variant),variant)
with TemporaryDirectory() as t:
    n.ROOT=Path(t)
    d.main()
    for asset in n.ROOT.rglob("*"):
        if asset.is_file():
            rel=asset.relative_to(n.ROOT)
            assert (data/rel).read_bytes()==asset.read_bytes(), rel
    n.ROOT=data
src=(root/"src/main/java/dev/riftbound/world/dungeon/SunkenPalaceStructure.java").read_text()
assert "OCEAN_FLOOR_WG" in src and "Optional.empty(),1,start" in src
assert "getBaseColumn" in src and "getChunk(" not in src
assert src.count("mouth(c,root,")==3 and "wet(near,h) && wet(far,h)" in src
if "--java" in sys.argv:
    pressure=re.search(r"static boolean pressure\([^\n]+\{.*?\n    \}",src,re.S).group(0)
    body="""
      public static void main(String[] args) {
          expect(pressure(40,52,y->y>=40 && y<=52));
          expect(!pressure(40,52,y->false));
          expect(!pressure(40,52,y->y!=46));
          expect(!pressure(40,52,y->y<=51));
          expect(!pressure(40,52,y->y>=41));
          expect(pressure(39,41,y->y==39 || y==40 || y==41));
          System.out.println("PASS 6 actual Java pressure cases: full water, air, dry inclusion, roof, sill and exact port interval.");
      }
      static void expect(boolean value){if(!value)throw new AssertionError();}
    """
    with TemporaryDirectory() as t:
        p=Path(t)/"PalaceChecks.java"
        p.write_text("import java.util.function.IntPredicate; class PalaceChecks {\n"+pressure+body+"}")
        subprocess.run([os.environ.get("JAVA","java"),str(p)],check=True)
print("PASS actual template geometry: both entries to two dry pockets, sealed vault, alternate exit; isolated palace and its related assets byte reproducible.")
