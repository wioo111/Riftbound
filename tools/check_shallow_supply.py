"""Exact shallow supply geometry plus production Java gate fixtures."""
from collections import deque
from pathlib import Path
import os
import re
import subprocess
import sys
import json
from tempfile import TemporaryDirectory
import generate_ancient as n
from generate_shallow_supply import station, write

b={p:s[0] for p,s in station().blocks.items()}
wet={p for p,s in b.items() if s=="water"}
air={p for p,s in b.items() if s in ("air","spruce_sign")}
assert not any(s=="jigsaw" for s in b.values())
assert {(4,1,0),(5,1,0),(4,1,10),(5,1,10)}<=wet

def routes(blocks):
    seen=set()
    def free(p):
        x,y,z=p
        return all(blocks.get((x,y+i,z)) in {"water","air","spruce_sign"} for i in (0,1))
    for start in ((4,1,0),(5,1,10)):
        cache={start}
        q=deque(cache)
        while q:
            x,y,z=q.popleft()
            for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y+1,z),(x,y-1,z)):
                if p not in cache and free(p): cache.add(p);q.append(p)
        assert {(4,1,0),(5,1,10),(4,4,5),(6,5,6)}<=cache
        seen |= cache
    return seen
before=routes(b)
assert (3,4,7) in air and b[3,3,7]=="dark_prismarine"
repaired=dict(b);repaired[3,4,7]="prismarine"
assert (3,5,7) in routes(repaired)
assert b[3,4,7]=="air" and repaired[3,4,7]=="prismarine"  # same shelf is now supported

# Water is allowed to expand sideways/down through arbitrary adjacent open cells, but never up.
seen=set(wet); queue=deque(wet)
while queue:
    x,y,z=queue.popleft()
    for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y-1,z)):
        if p not in seen and p in air: seen.add(p);queue.append(p)
assert not (seen&air), "static flood model reaches breathable volume"
root=n.ROOT
with TemporaryDirectory() as t:
    n.ROOT=Path(t);write()
    for asset in n.ROOT.rglob("*"):
        if asset.is_file():
            rel=asset.relative_to(n.ROOT)
            # Raw NBT is canonical; DEFLATE bytes can vary (e.g. CPython 3.14 Windows zlib-ng).
            assert n.equivalent(rel.as_posix(), (root/rel).read_bytes(), asset.read_bytes()), rel
    pool=json.loads((n.ROOT/"worldgen/template_pool/facility/shallow_supply.json").read_text())
    loc=pool["elements"][0]["element"]["location"].split(":",1)[1]
    assert (n.ROOT/"structures"/(loc+".nbt")).is_file()
    n.ROOT=root
java=(root.parents[2]/"java/dev/riftstrata/world/facilities/ShallowSupplyStructure.java").read_text()
assert "getBaseColumn" in java and "getChunk(" not in java and "pieces.size()!=1" in java
if "--java" in sys.argv:
    methods=[re.search(r"static boolean "+m+r"\([^\n]+\)\{.*?\}",java,re.S).group(0)
             for m in ("shallow","continuous")]
    checks="""
       public static void main(String[] arg) {
          check(continuous(52,63,y->true)); check(continuous(46,63,y->true));
          check(!continuous(53,63,y->true)); check(!continuous(45,63,y->true));
          check(!continuous(52,63,y->false)); check(!continuous(52,63,y->y!=56));
          check(!continuous(52,63,y->y<62));check(!continuous(52,63,y->y>53));
          System.out.println("PASS eight actual Java shallow/continuous-water gates.");
       }
       static void check(boolean b) {if(!b)throw new AssertionError();}
    """
    with TemporaryDirectory() as t:
        unit=Path(t)/"ShallowChecks.java"
        unit.write_text("import java.util.function.IntPredicate; class ShallowChecks {\n"+"\n".join(methods)+checks+"\n}")
        subprocess.run([os.environ.get("JAVA","java"),str(unit)],check=True)
print("PASS both entry and return ports independently reach sealed dry shelf, optional repair preserves access, exact pool NBT resolves.")
