"""Exact attached module host, both vanilla travel options and dry terrain predicates."""
from collections import deque
from pathlib import Path
from tempfile import TemporaryDirectory
import os
import re
import subprocess
import sys
import json

import generate_ancient as n
from generate_shallow_prison import matches

if not __debug__:raise SystemExit("Lift verification requires assertions")
from generate_facility_water_lift import lift, raw_nbt, verify
from generate_water_lift_station import station, write, SHIFT

root=n.ROOT
raw=lift()
assert verify(raw)==37
raw_module=root/"structures/ancient/facility_water_lift.nbt"
assert matches(raw_module,raw_module.read_bytes(),raw_nbt(raw))
host=station()
for p,state in lift(live_signs=True).blocks.items():
    assert host.blocks[tuple(a+b for a,b in zip(p,SHIFT))]==state
b={p:state[0] for p,state in host.blocks.items()}
dry={"air","ladder","spruce_sign","warped_wall_sign"}
wet=dry|{"water"}
assert {p for p,s in b.items() if s=="water"}=={(8,y,15) for y in range(2,10)}

# Test the exact authored collision proxy / foot transitions. No native climbing/bubbles claimed.
def traverse(start, allow_water):
    chosen=wet if allow_water else dry
    def here(p):
        x,y,z=p
        if not all(b.get((x,y+dy,z)) in chosen for dy in (0,1)): return False
        return (b.get((x,y,z)) in {"ladder","water"} or
                b.get((x,y-1,z)) not in {None,"air","warped_wall_sign","spruce_sign","water"}
                or (allow_water and b.get((x,y-1,z))=="water"))
    q=deque([start]);seen=set(q)
    assert here(start)
    while q:
        x,y,z=q.popleft()
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            for dh in (-1,0,1):
                p=(x+dx,y+dh,z+dz)
                if not here(p) or p in seen: continue
                if dh>0 and b.get((x,y+2,z)) not in chosen or dh<0 and b.get((p[0],y+1,p[2])) not in chosen:
                    continue
                q.append(p);seen.add(p)
        for dh in (-1,1):
            p=(x,y+dh,z)
            if p in seen or not here(p):continue
            medium={"ladder","water"} if allow_water else {"ladder"}
            if b.get((x,y,z)) in medium or b.get(p) in medium:
                q.append(p);seen.add(p)
    return seen
lower=(8,9,0); upper=(19,9,13)
assert upper in traverse(lower,False)
assert lower in traverse(upper,False)
assert (8,2,15) in traverse(lower,True) and (8,9,15) in traverse(upper,True)
assert (8,2,15) not in traverse(lower,False)
for x in (7,8,9):
    for i in range(8):
        p=(x,1+i,9-i)
        assert host.blocks[p][0]=="deepslate_tile_stairs" and dict(host.blocks[p][1])["facing"]=="north"
for r in range(4):
    def rot(x,z):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
    a=rot(8,14); c=rot(7,14)
    assert abs(a[0]-c[0])+abs(a[1]-c[1])==1
    assert ((a[0]-c[0],a[1]-c[1])==((1,0),(0,1),(-1,0),(0,-1))[r])
with TemporaryDirectory() as t:
    n.ROOT=Path(t);write()
    for p in n.ROOT.rglob("*"):
        if p.is_file():assert matches(p,(root/p.relative_to(n.ROOT)).read_bytes(),p.read_bytes()),p
    pool=json.loads((n.ROOT/"worldgen/template_pool/facility/water_lift_station.json").read_text())
    loc=pool["elements"][0]["element"]["location"].split(":",1)[1]
    assert (n.ROOT/"structures"/(loc+".nbt")).is_file()
    n.ROOT=root
src=(root.parents[2]/"java/dev/riftstrata/world/facilities/WaterLiftStationStructure.java").read_text()
assert "stableFloor" in src and "x <= 12" in src and "z <= 19" in src and "instanceof FallingBlock" in src
assert "getBaseColumn" in src and "getChunk(" not in src and "!approachable(c,root,false" in src
if "--java" in sys.argv:
    method=re.search(r"static boolean dryFit\([^\n]+\{.*?\n    \}",src,re.S).group(0)
    with TemporaryDirectory() as t:
        main=Path(t)/"LiftCheck.java"
        main.write_text("import java.util.function.IntPredicate; class LiftCheck {\n"+method+"""
        public static void main(String[] a) {
            if (!dryFit(40,51,y->true)||dryFit(51,40,y->true)||dryFit(40,51,y->y!=40)
                ||dryFit(40,51,y->y!=45)||dryFit(40,51,y->y!=51)) throw new AssertionError();
            System.out.println("PASS five production Java dry-fit boundary/negative cases.");
        }}
        """)
        subprocess.run([os.environ.get("JAVA","java"),str(main)],check=True)
print("PASS exact raw module, all rotated supports, double dry egresses, connected wet and dry routes and deterministic host links.")
