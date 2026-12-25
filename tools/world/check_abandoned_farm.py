"""Source/geometry QA for #66; no Minecraft launch or altered saved world."""
from collections import deque
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from abandoned_farm import Farm, ROOT, KEY, write

if not __debug__:
    raise SystemExit("Farm verification must run without Python optimization")


def unique_members(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON member: {key}")
        result[key] = value
    return result


def canonical_json(raw):
    return json.dumps(json.loads(raw, object_pairs_hook=unique_members),
                      sort_keys=True, separators=(",", ":"), allow_nan=False)


build=Farm(); b={p:s[0] for p,(s,e) in build.blocks.items()}
ground=b.get
def clear(p):
    return ground(p) in (None,"minecraft:air")

def supported(p):
    x,y,z=p
    return not clear((x,y-1,z)) and ground((x,y-1,z))!="minecraft:water"

for x in (7,8,9):
    for z in range(19):
        assert supported((x,2,z)) and clear((x,2,z)) and clear((x,3,z))
assert all(s!="minecraft:jigsaw" for s in b.values())

# Both repair cells are empty before the player's refill. Existing well is the only prefilled water.
targets=((4,1,9),(12,1,9))
water={(x,1,3) for x in (11,12,13)}
assert {p for p,s in b.items() if s=="minecraft:water"}==water
assert all(clear(p) for p in targets)
for x,y,z in (*water,*targets):
    assert not clear((x,y-1,z))
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        assert not clear((x+dx,y,z+dz))
# Model two vanilla middle-bucket refills with waterSourceConversion enabled (the default).
middle=(12,1,3)
for _ in range(2):
    water.remove(middle)
    assert water=={(11,1,3),(13,1,3)}
    assert ground((12,0,3))=="minecraft:stone_bricks"
    water.add(middle)
for x,y,z in targets:
    assert all(max(abs(px-x),abs(pz-z))<=4 for px in range(x-2,x+3) for pz in range(5,14))
assert sum(ground((x,1,z)) in {"minecraft:dirt","minecraft:farmland"}
           for cx in (4,12) for x in range(cx-2,cx+3) for z in range(5,14))>=80

# Traverse to each basin from both ends along actual template geometry without stepping in a water cell.
def walk(x,z):
    return 0<=x<=16 and 0<=z<=18 and supported((x,2,z)) and clear((x,2,z)) and clear((x,3,z))
for entry in ((8,0),(8,18)):
    q=deque([entry]); seen={entry}
    while q:
        x,z=q.popleft()
        for v in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if v not in seen and walk(*v):
                seen.add(v);q.append(v)
    for x,_,z in (*targets,(12,1,3)):
        assert any(p in seen for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)))
    assert (8,18 if entry[1]==0 else 0) in seen
# The well by itself can wet a corner of the east field, but separate repair
# actions materially extend both areas using the same vanilla 4-block water rule.
eligible=[(x,z) for c in (4,12) for x in range(c-2,c+3) for z in range(5,14)
          if ground((x,1,z)) in {"minecraft:dirt","minecraft:farmland"}]
def watered(points):
    return {p for p in eligible if any(max(abs(p[0]-x),abs(p[1]-z))<=4 for x,z in points)}
before=watered([(x,3) for x in (11,12,13)])
after=watered([(x,3) for x in (11,12,13)]+[(4,9),(12,9)])
assert (len(before),len(after))==(15,84) and before < after
with TemporaryDirectory() as temp:
    temp=Path(temp)
    paths = {
        "loot_tables/chests/facility/abandoned_farm.json",
        "structures/facility/abandoned_farm.nbt",
        "tags/worldgen/biome/has_structure/facility/abandoned_farm.json",
        "worldgen/structure/facility/abandoned_farm.json",
        "worldgen/structure_set/abandoned_farm.json",
        "worldgen/template_pool/facility/abandoned_farm.json",
    }
    authored = {p: (ROOT / p).read_bytes() for p in paths}
    write(temp)
    assert {p.relative_to(temp).as_posix() for p in temp.rglob("*") if p.is_file()} == paths
    generated = {p: (temp / p).read_bytes() for p in paths}
    write(temp)
    for p in paths:
        assert generated[p] == (temp / p).read_bytes(), p
        if p.endswith(".nbt"):
            assert gzip.decompress(generated[p]) == gzip.decompress(authored[p]), p
        else:
            assert canonical_json(generated[p]) == canonical_json(authored[p]), p
        assert (ROOT / p).read_bytes() == authored[p], p
    configured=json.loads((temp/"worldgen/structure/facility/abandoned_farm.json").read_text())
    sets=json.loads((temp/"worldgen/structure_set/abandoned_farm.json").read_text())
    assert configured["start_pool"]==KEY==sets["structures"][0]["structure"]
    assert sets["placement"]["exclusion_zone"]=={"other_set":"minecraft:villages","chunk_count":5}
java=ROOT.parents[2]/"java/dev/riftstrata/world/facilities/AbandonedFarmStructure.java"
src=java.read_text()
assert "Optional.empty(),1,start" in src and "AdaptiveStockSurfaceStructure.adapt(c,result,kind)" in src
shared=java.parents[1]/"reshape/AdaptiveStockSurfaceStructure.java"
ss=shared.read_text()
assert "pieces.size()!=1" in ss and "SurfaceRoute.adapt" in ss and "nativePlan(c,null)" in src
assert "getChunkNow" not in src and "getChunk(" not in src
print("PASS abandoned farm: 3×19 open main path, both entrances reach both empty basins and well, sealed renewable 3-water well and two empty plot sites, >=80 irrigable blocks, connector-free positive-depth root, deterministic NBT/data.")
