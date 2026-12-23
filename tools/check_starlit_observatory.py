"""Check the installed compact observatory's walk on its authored pad.

Run from any directory. Tests the south entrance, stock barrel and lens
interaction standing cell. External island footing remains a native test.
"""
from collections import deque
import gzip
import io
import json
from pathlib import Path
import struct

from generate_starlit_observatory import emit

TEMPLATE = Path(__file__).resolve().parents[1] / (
    "src/main/resources/data/riftstrata/structures/far_rift/sites/starlit_observatory_compact.nbt"
)


def read_blueprint(blob):
    f = io.BytesIO(gzip.decompress(blob))

    def number(fmt):
        return struct.unpack(">" + fmt, f.read(struct.calcsize(">" + fmt)))[0]

    def string():
        return f.read(number("H")).decode()

    def tag(kind):
        if kind == 1:
            return number("b")
        if kind == 3:
            return number("i")
        if kind == 8:
            return string()
        if kind == 9:
            child, n = number("B"), number("i")
            if not 0 <= n <= 512:
                raise ValueError("NBT list outside expected bounds")
            return [tag(child) for _ in range(n)]
        if kind == 10:
            out = {}
            while (child := number("B")):
                key = string()
                if key in out:
                    raise ValueError("duplicate NBT field")
                out[key] = tag(child)
            return out
        raise ValueError(f"unexpected NBT type {kind}")

    if number("B") != 10 or string():
        raise ValueError("bad root tag")
    root = tag(10)
    if f.read() or root["size"] != [17,14,19] or root["entities"]:
        raise ValueError("invalid compact template")
    blocks = {tuple(row["pos"]):(root["palette"][row["state"]]["Name"],row.get("nbt"))
              for row in root["blocks"]}
    if len(blocks) != 58 or len(root["blocks"]) != len(blocks):
        raise ValueError("changed footprint")
    return blocks


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check_route(blocks, rotation):
    def rot(x,z):
        return ((x,z),(-z,x),(-x,-z),(z,-x))[rotation]
    walk={rot(x,z) for (x,y,z), (name,_) in blocks.items()
          if y==0 and name=="minecraft:polished_deepslate"
          and all((x,h,z) not in blocks for h in (1,2))}
    entrance=[rot(7,12),rot(8,12)]
    goals={rot(5,12),rot(8,7),rot(9,7)}  # adjacent barrel; one block south of the lens column
    for start in entrance:
        require(start in walk, "south entrance missing clearance")
        seen, todo={start},deque([start])
        while todo:
            x,z=todo.popleft()
            for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
                if p in walk and p not in seen:
                    seen.add(p);todo.append(p)
        require(goals.issubset(seen), "barrel, lens or lodestone standing cell unreachable from threshold")
    return len(walk)


def main():
    b=TEMPLATE.read_bytes()
    require(b==emit()==emit(), "tracked template differs from repeated generation")
    blocks=read_blueprint(b)
    require(blocks[(4,1,12)]==("minecraft:barrel",{"id":"minecraft:barrel","LootTable":"riftstrata:chests/wilderness/star_compact"}),"integrated barrel loot contract changed; review")
    table=Path(__file__).resolve().parents[1]/"src/main/resources/data/riftstrata/loot_tables/chests/wilderness/star_compact.json"
    pools=json.loads(table.read_bytes())["pools"]
    fixed=[p["entries"][0]["name"] for p in pools if p["rolls"]==1 and not p.get("conditions") and len(p["entries"])==1 and p["entries"][0]["type"]=="minecraft:item" and "functions" not in p["entries"][0]]
    require(sorted(fixed)==["minecraft:compass","minecraft:spyglass"],"barrel no longer guarantees compass and spyglass")
    require(any(any(e.get("name")=="riftstrata:star_fragment" for e in p["entries"]) for p in pools),"integrated star-fragment reward missing")
    require(blocks[(9,1,6)][0]=="minecraft:lodestone","lodestone fixture missing")
    require(blocks[(8,4,6)][0]=="minecraft:tinted_glass","lens contract changed")
    require(any(p.get("name")=="riftstrata_crafts_record_stars_fall" and any(c.get("condition")=="minecraft:random_chance" and c.get("chance")==0.15 for c in p.get("conditions",[])) and any(e.get("name")=="riftstrata:record_stars_fall" for e in p["entries"]) for p in pools),"integrated stars-fall record reward missing")
    for r in range(4):
        count=check_route(blocks,r)
        bad=blocks|{(7,2,12):("minecraft:stone",None)}
        try:
            check_route(bad,r)
        except ValueError as exc:
            require(str(exc)=="south entrance missing clearance","unexpected negative reason")
        else:
            raise ValueError("blocked threshold accepted")
        print(f"rotation {r}: {count} walkable pad coordinates, both starts, barrel, lens, lodestone and return")
    print("PASS: authored pad only; no external footing, compass, weather click or gameplay claim")


if __name__=="__main__":
    main()
