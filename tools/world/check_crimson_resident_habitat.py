"""Independent raw native entity, body/footprint and supported bypass audit. No Forge PASS."""
from pathlib import Path
from collections import deque
from itertools import product
import argparse, gzip, hashlib, json, math
from check_district_residents import nbt_lite, need, rotate

SITE={
    85:((23,18),(84,26),(29,24)),69:((18,87),(86,79),(26,83)),
    53:((49,27),(79,53),(82,48)),37:((29,76),(78,86),(72,89)),
    21:((19,55),(57,86),(51,78)),
}
SOLID={
    'minecraft:red_sandstone','minecraft:crimson_planks','minecraft:chiseled_red_sandstone',
    'minecraft:crimson_hyphae','minecraft:mud_bricks','minecraft:red_mushroom_block',
    'minecraft:red_terracotta','minecraft:redstone_block','minecraft:redstone_lamp',
    'minecraft:shroomlight','riftstrata:crimson_rock',
}
ACTORS=(('riftstrata:crimson_hunter',.90,.91),('riftstrata:corpse_dog',.91,.76))

def solve(area,source,goal):
    if source not in area or goal not in area:return None
    queue=deque([(source,0)]);seen={source}
    while queue:
        (x,z),dist=queue.popleft()
        if (x,z)==goal:return dist
        for a,b in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if (a,b) in area and (a,b) not in seen:
                seen.add((a,b));queue.append(((a,b),dist+1))
    return None

def audit(p):
    raw=p.read_bytes();t=nbt_lite(gzip.decompress(raw));need(t['size']==[117,113,117],'wrong full native alias shape')
    pal=t['palette'];g={}
    for row in t['blocks']:
        q=tuple(row['pos']);need(q not in g,('duplicate source',q));g[q]=(pal[row['state']]['Name'],row.get('nbt'))
    residents={tuple(e['blockPos']):e for e in t['entities']};need(len(residents)==len(t['entities'])==10,'duplicate or incomplete finite actor roster')
    rows=[];phase_count=0
    for y,points in SITE.items():
        safe=set()
        # Only actual authored two-air cells above a known full bearing block.
        for (x,h,z),state in g.items():
            if h!=y or state!=('minecraft:air',None):continue
            if g.get((x,y+1,z))!=('minecraft:air',None):continue
            foot=g.get((x,y-1,z))
            if foot is not None and foot[0]in SOLID and foot[1] is None:safe.add((x,z))
        for (x,z),(rid,width,height) in zip(points[:2],ACTORS):
            e=residents[(x,y,z)]
            need(e['pos']==[x+.5,float(y),z+.5]and e['nbt']=={'id':rid,'PersistenceRequired':1},('actor typed raw identity',rid,x,y,z))
            need(all((x+dx,z+dz)in safe for dx,dz in product(range(-2,3),repeat=2)),('5x5 true supported air footprint',rid,x,y,z))
            need(all(0 < half < 1 for half in (.5-width/2,.5+width/2,height)),('current actual bounding box must fit native block',rid,width,height))
            for r,ox,oz in product(range(4),range(16),range(16)):
                a,b=rotate(x,z,r);a+=ox-64;b+=oz-48
                # Minecraft structure entity transforms retain the center of
                # the same transformed local block for cardinal rotation.
                lo=a+.5-width*.5;hi=a+.5+width*.5
                need(a<lo<hi<a+1 and b<b+.5-width*.5<b+.5+width*.5<b+1,('source body extends beyond actual source block',r,ox,oz,rid))
                need(math.floor(lo/16)==math.floor(hi/16)==a//16 and math.floor((b+.5-width*.5)/16)==math.floor((b+.5+width*.5)/16)==b//16,('native source body crosses tile',rid,r,ox,oz))
                phase_count+=1
        # Remove each resident's actual nine-by-nine proximity neighborhood.
        # Require genuine supported route from both historical ladder landings
        # to one another and to the same-layer loot (without treating a ladder
        # or missing source row as a walkable ground floor).
        blocked={(x+dx,z+dz)for x,z in points[:2]for dx,dz in product(range(-4,5),repeat=2)}
        remaining=safe-blocked
        a,b=(51,54),(65,64);x,z=points[2];reward=(x+1,z)
        box=g[(x,y,z)]
        need(box[1]and box[1].get('LootTable','').startswith('riftstrata:chests/crimson_'),('actual reward',y,box))
        distances=(solve(remaining,a,b),solve(remaining,a,reward),solve(remaining,b,reward))
        need(all(d is not None and d>0 for d in distances),('blocked static bypass',y,distances))
        rows.append(dict(y=y,realSupportedCells=len(safe),afterBlocking=len(remaining),bypassLadderToLadderAndEachToRewardMoves=distances))
    return dict(sourceSHA=hashlib.sha256(raw).hexdigest(),typedRows=len(g),nativeSourceResidents=len(residents),actualBodyDimensions={name:[w,h]for name,w,h in ACTORS},phaseCount=phase_count,layers=rows,scope='Source-only actual NBT and discrete supported bypass geometry; no runtime spawn or trace/survival claim')
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('asset',type=Path,nargs='+');args=p.parse_args()
    for asset in args.asset:print(json.dumps(audit(asset),indent=2))
