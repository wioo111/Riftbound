"""Read-only QA trace of dry survival steps between two already-generated coordinates.

Usage: python inspect_dry_route.py WORLD SEED START_X START_Y START_Z ENTRY_X ENTRY_Y ENTRY_Z
Do not infer a route through unsaved or partially generated chunks.
"""
from pathlib import Path
import gzip, io, json, math, struct, sys, zlib
from functools import lru_cache
LEVEL=Path(sys.argv[1]).resolve(strict=True)
SEED=int(sys.argv[2])
def nbt(raw):
    b=io.BytesIO(raw)
    def num(code):
        return struct.unpack(">"+code,b.read(struct.calcsize(">"+code)))[0]
    def text(): return b.read(num("H")).decode("utf-8",errors="replace")
    def val(t):
        if t in (1,2,3,4,5,6):return num({1:"b",2:"h",3:"i",4:"q",5:"f",6:"d"}[t])
        if t==7:return b.read(num("i"))
        if t==8:return text()
        if t==9:
            typ,size=num("b"),num("i");return [val(typ) for _ in range(size)]
        if t==10:
            out={}
            while k:=num("b"):
                name=text();out[name]=val(k)
            return out
        if t in (11,12):return [num("i" if t==11 else "q") for _ in range(num("i"))]
        raise ValueError(t)
    k=num("b");text()
    return val(k)
@lru_cache(maxsize=400)
def chunk(store,cx,cz):
    file=LEVEL/store/f"r.{cx>>5}.{cz>>5}.mca"
    if not file.exists():return None
    with file.open("rb") as f:
        f.seek(4*((cx&31)+32*(cz&31)))
        pos=int.from_bytes(f.read(3),"big"); f.read(1)
        if not pos:return None
        f.seek(4096*pos)
        size=int.from_bytes(f.read(4),"big")
        code=f.read(1)[0]
        raw=f.read(size-1)
    if code&128: raw=(file.parent/f"c.{cx}.{cz}.mcc").read_bytes()
    data={1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[code&127](raw)
    return nbt(data)

AIR={"minecraft:air","minecraft:cave_air","minecraft:void_air"}
def state(x,y,z):
    ch=chunk("region",x>>4,z>>4)
    if ch is None:return "UNLOADED"
    sec=next((s for s in ch.get("sections",[]) if s["Y"]==y>>4),None)
    bs={} if sec is None else sec.get("block_states",{})
    palette=bs.get("palette",[])
    if not palette:return "minecraft:air"
    if len(palette)==1:return palette[0]["Name"]
    data=bs["data"]
    bits=max(4,(len(palette)-1).bit_length()); per=64//bits
    i=((y&15)<<8)|((z&15)<<4)|(x&15)
    return palette[(data[i//per]>>((i%per)*bits))&((1<<bits)-1)]["Name"]
# Geometry proof from a saved FULL footprint: no movement inputs, blocks changed or regions created.
from collections import deque
from functools import lru_cache
origin=tuple(map(int,sys.argv[3:6])); entrance=tuple(map(int,sys.argv[6:9]))
if len(origin)!=3 or len(entrance)!=3 or max(abs(a-b) for a,b in zip(origin,entrance))>192:
    raise SystemExit('Provide two nearby known coordinates in the isolated test world.')
lo=tuple(min(a,b)-margin for a,b,margin in zip(origin,entrance,(32,24,32)))
hi=tuple(max(a,b)+margin for a,b,margin in zip(origin,entrance,(32,24,32)))
def collision_free(name):
    return name in {'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:grass',
    'minecraft:tall_grass','minecraft:fern','minecraft:large_fern','minecraft:dead_bush'}
def bearing(name):
    return name in {
      'minecraft:grass_block','minecraft:stone','minecraft:dirt','minecraft:coarse_dirt','minecraft:podzol',
      'minecraft:dirt_path','minecraft:cobblestone','minecraft:cobbled_deepslate','minecraft:deepslate_bricks',
      'minecraft:deepslate','minecraft:gravel','minecraft:sand','minecraft:mossy_cobblestone','minecraft:andesite',
      'minecraft:diorite','minecraft:granite','minecraft:blackstone','minecraft:tuff','minecraft:crying_obsidian',
      'minecraft:clay','minecraft:packed_mud','minecraft:rooted_dirt','minecraft:spruce_planks',
      'minecraft:calcite','minecraft:stone_bricks','minecraft:polished_deepslate'}
@lru_cache(maxsize=100000)
def stand(p):
    x,y,z=p
    c=chunk('region',x>>4,z>>4)
    return c is not None and c.get('Status') in ('full','minecraft:full') and bearing(state(x,y-1,z)) and collision_free(state(x,y,z)) and collision_free(state(x,y+1,z))
def steps(p):
    x,y,z=p
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        for dy in (0,1,-1):
            q=(x+dx,y+dy,z+dz)
            if not all(l<=n<=h for l,n,h in zip(lo,q,hi)):continue
            if stand(q) and (dy==0 or collision_free(state(x,y+2,z) if dy>0 else state(q[0],q[1]+2,q[2]))):
                yield q
ex,ey,ez=entrance
stops={(ex+dx,ey+dy,ez+dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)) for dy in (0,-1) if stand((ex+dx,ey+dy,ez+dz))}
todo=deque((origin,)); prev={origin:None}
found=None
assert stand(origin),origin
while todo and len(prev)<120000:
    p=todo.popleft()
    if p in stops:found=p;break
    for q in steps(p):
        if q not in prev:prev[q]=p;todo.append(q)
path=[]
while found is not None:
    path.append(found);found=prev[found]
path.reverse()
assert all(a in set(steps(b)) for a,b in zip(path,path[1:])), 'reverse route must meet the same dry headroom conditions'
print(json.dumps({
 'seed':SEED,'mode':'saved FULL Anvil dry walk geometry with +/-1 step and overstep head clearance',
 'origin':origin,'entry':entrance,'adjacent_dry_stops':sorted(stops),'positions_expanded':len(prev),'path':path,
 'steps':max(0,len(path)-1),'path_length':round(sum(math.dist(a,b) for a,b in zip(path,path[1:])),3),
 'height_bounds': [min(p[1] for p in path),max(p[1] for p in path)] if path else None,
 'verdict':'GEOMETRY_PASS' if path else 'HOLD_NO_DRY_PATH_IN_BOUND',
 'scope':'no live movement; whitelist conservatively ignores many collision-free terrain/rest spots'},ensure_ascii=False))
