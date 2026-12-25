"""Generate the transparent shell of exact omitted cells around the original lift AIR source.
No original template material, entry, repair item or entity is altered.
"""
import argparse,collections,gzip,itertools,sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2];sys.path.insert(0,str(ROOT/'tools'))
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
SRC=ROOT/'src/main/resources/data/riftstrata/structures/ancient/facility/water_lift_station.nbt'
OUT=ROOT/'src/main/java/dev/riftstrata/world/abyss/FacilityLiftSealMask.java'
D=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def add(p,d):return tuple(a+b for a,b in zip(p,d))
def masks():
    t=parse_spans(gzip.decompress(SRC.read_bytes()));pal=t['palette'][1];rows={tuple(map(number,b['pos'][1])):pal[number(b['state'][1])]['Name'][1].split(':')[-1] for b in t['blocks'][1]}
    air={p for p,s in rows.items() if s=='air'};open_={add(p,d) for p in air for d in (D[0],D[1],D[2],D[4],D[5]) if add(p,d) not in rows}
    shell={add(p,d) for p in air for d in itertools.product((-1,0,1),(0,1),(-1,0,1)) if d!=(0,0,0) and add(p,d) not in rows}
    assert len(air)==580 and len(open_)==130 and len(shell)==233 and open_<=shell and not shell&set(rows)
    # Source AIR has no direct same-height/downward source water opening. Two intended ports connect explicit typed air paths.
    wet={'water','bubble_column'};assert not any(rows.get(add(p,d)) in wet for p in air for d in (D[0],D[1],D[2],D[4],D[5]))
    allowed=air|{p for p,s in rows.items() if s in ('ladder','water','warped_wall_sign')};start=(7,9,0);seen={start};q=collections.deque([start])
    while q:
      p=q.popleft()
      for d in D:
       k=add(p,d)
       if k in allowed and k not in seen:seen.add(k);q.append(k)
    assert (19,9,12) in seen and (19,9,13) in seen and (7,1,10) in seen and all((5,y,16) in seen for y in range(1,11))
    # Every transparent shell component is face-connected and tied to multiple real authored structural blocks.
    left=set(shell);components=[]
    while left:
      start=left.pop();q=collections.deque([start]);component={start};bearing=set()
      while q:
       p=q.popleft()
       for d in D:
        k=add(p,d);s=rows.get(k)
        if k in left:left.remove(k);component.add(k);q.append(k)
        if s is not None and s not in {'air','water','bubble_column','ladder','warped_wall_sign','spruce_sign'}:bearing.add(k)
      assert bearing;components.append((len(component),len(bearing)))
    assert sorted(components)==[(87,20),(146,37)]
    return rows,shell,open_,components

def source(shell):
    p=[]
    for x,y,z in sorted(shell):
      assert 0<=x<32 and 0<=y<32 and -1<=z<31;p.append(x|(y<<5)|((z+1)<<10))
    lines=[', '.join(str(v) for v in p[i:i+12]) for i in range(0,len(p),12)]
    return ('package dev.riftstrata.world.abyss;\n\n/** Generated exact transparent corner/surface shell of original lift AIR only. */\nfinal class FacilityLiftSealMask {\n    private FacilityLiftSealMask(){}\n    static final int[] CELLS={\n        '+',\n        '.join(lines)+'\n    };\n}\n')
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--write',action='store_true');args=a.parse_args();rows,shell,open_,components=masks();text=source(shell)
    if args.write:OUT.write_text(text)
    else:assert OUT.read_text()==text,'stale exact source glass mask'
    print('original AIR',580,'omitted faces',len(open_),'owned corner-connected glass',len(shell),'components and actual ties',components)
