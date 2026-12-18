"""Read a disposable naturally saved seed-12001 origin to verify bell 4 return water clearance."""
from argparse import ArgumentParser
from itertools import product
from pathlib import Path
import json
import math
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from probe_abyss_v013 import Regions

PASS = {"minecraft:air", "minecraft:cave_air", "minecraft:water", "minecraft:bubble_column",
        "minecraft:kelp", "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass"}
OLD = [(370.4301786407,24.9770301032,-535.3000000119),(370.5,25.35,-530.5)]
RETURN = [(371.5,28.0,-535.5),(370.5,28.0,-535.5),(370.5,23.50,-535.5),
          (370.5,23.50,-530.5),(370.5,32.15,-530.5),(370.5,32.15,-531.5),
          (365.5,32.15,-531.5),(365.5,30.35,-531.5),(365.5,30.35,-535.5),
          (365.5,35.0,-535.5),(365.5,35.0,-534.5)]
BELL2_LOW_RETURN = [(358.5,43.0,-534.5),(358.5,43.0,-535.5),(358.5,38.55,-535.5),
                    (354.5,38.55,-535.5),(354.5,39.05,-535.5),(353.5,39.05,-535.5),
                    (353.5,42.10,-535.5),(350.5,42.10,-535.5),(350.5,55.0,-535.5),
                    (350.5,55.0,-534.5)]

def sweep(regions, points, margin=.17):
    output=[]
    for a,b in zip(points,points[1:]):
        hit=set()
        sampled=set()
        n=max(200,math.ceil(math.dist(a,b)*100))
        for j in range(n+1):
            x,y,z=(s+(t-s)*j/n for s,t in zip(a,b))
            hitbox=product(range(math.floor(x-.3-margin),math.floor(x+.3+margin-1e-9)+1),
                           range(math.floor(y),math.floor(y+1.8-1e-9)+1),
                           range(math.floor(z-.3-margin),math.floor(z+.3+margin-1e-9)+1))
            for xyz in hitbox:
                name=regions.block(*xyz)
                sampled.add(name)
                if name not in PASS:
                    hit.add((xyz,name))
        output.append({"a":a,"b":b,"samples":n+1,"block_families":sorted(sampled, key=str),
                       "solid_or_unloaded":sorted(hit,key=str),"extra_horizontal_margin":margin})
    return output

def main():
    p=ArgumentParser(description=__doc__)
    p.add_argument("world",type=Path)
    a=p.parse_args()
    regions=Regions(a.world.resolve(strict=True)/"region")
    old=sweep(regions,OLD,0)
    new=sweep(regions,RETURN)
    second=sweep(regions,BELL2_LOW_RETURN)
    print(json.dumps({"old_direct":old,"revised_return":new,"bell2_low_return":second},indent=2))
    assert any(s["solid_or_unloaded"] for s in old), "The expected old roof interference is missing"
    assert not any(s["solid_or_unloaded"] for s in new+second), "A new leg touches solid/unloaded data"

if __name__ == "__main__":
    main()
