"""Independent wet interior with dry bells sealed vertically; all geometry uses vanilla blocks."""
from collections import deque
from itertools import product
import generate_ancient as n

def put_cache(a,p,table):
    a.put(*p,'barrel',{'facing':'up','open':'false'},
          {'id':n.T('minecraft:barrel'),'LootTable':n.T('minecraft:chests/'+table)})

def build_palace(v):
    a=n.Build((19,12,23))
    a.box((0,0,0),(18,11,22),'prismarine_bricks')
    a.box((1,1,1),(17,10,21),'water')
    ent=5 if v==0 else 13
    for z,x in ((0,ent),(22,9)):
        a.box((x-1,1,z),(x+1,3,z),'water')
        # Both doors were blue. Reserve the warm pair for the common retreat.
        for dx in (-2,2):
            if z==22: a.put(x+dx,2,z,'ochre_froglight',{'axis':'y'})
            else: a.put(x+dx,2,z,'sea_lantern')
        for xx in range(x-1,x+2): a.put(xx,4,z,'dark_prismarine')
    # Entrances route around different central ribs without closing the broad swim corridor.
    span=(3,8) if v==0 else (10,15)
    a.box((span[0],1,4),(span[1],4,4),'dark_prismarine')
    for z in (5,10,15,20): a.put(9,0,z,'sea_lantern')
    a.put(9,0,20,'ochre_froglight',{'axis':'y'})
    for dx,z in ((3,6),(14,13)):
        a.box((dx-1,3,z-1),(dx+2,7,z+2),'prismarine')
        a.box((dx,4,z),(dx+1,6,z+1),'air')
        a.box((dx,2,z),(dx+1,3,z+1),'water')
        a.put(dx,6,z,'sea_lantern')
        # One raised dry ledge, with a separate column still open between water and trapped air.
        a.put(dx+1,4,z+1,'prismarine_bricks')
    # Dry treasure bell and wet supply barrel preserve old table choices.
    a.box((7,4,16),(12,8,20),'dark_prismarine')
    a.box((8,6,17),(11,7,19),'air')
    a.box((9,4,18),(10,5,18),'water')
    put_cache(a,(10,6,19),'shipwreck_treasure')
    a.put(8,6,19,'dark_prismarine')
    a.put(11,7,17,'sea_lantern')
    put_cache(a,(3,1,18),'underwater_ruin_big')
    return a

def check_palace(a,v):
    states={p:t[0] for p,t in a.blocks.items()}
    ent=5 if v==0 else 13
    assert {p for p,s in states.items() if p[2] in (0,22) and s=='water'}=={
        (x,y,z) for z,mid in ((0,ent),(22,9)) for x in range(mid-1,mid+2) for y in (1,2,3)}
    assert not any(s=='jigsaw' for s in states.values())
    water={p for p,s in states.items() if s=='water'}
    air={p for p,s in states.items() if s=='air'}
    # Conservative existing source-flow reach in all four horizontal directions and down.
    # This intentionally ignores pressure climbing (vanilla does not flow up into empty air).
    touched=set(water)
    queue=deque(water)
    while queue:
        x,y,z=queue.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y-1,z)):
            if p not in touched and p in air: touched.add(p);queue.append(p)
    assert not (air&touched)
    # A two-block tall swimmable approach/retreat and lateral loot access.
    def free(p):
        x,y,z=p
        return states.get(p) in ('air','water') and states.get((x,y+1,z)) in ('air','water')
    start=(ent,1,0); seen={start}; queue=deque([start])
    while queue:
        x,y,z=queue.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y+1,z),(x,y-1,z)):
            if p not in seen and free(p): seen.add(p);queue.append(p)
    assert {(9,1,22),(3,4,6),(14,4,13),(9,6,18),(3,1,17)}<=seen
    assert states[10,6,19]=='barrel' and states[3,1,18]=='barrel'

if __name__=='__main__':
    # Target just these two templates; do not recompress other #69 dungeons.
    for variant in (0,1):
        palace=build_palace(variant)
        check_palace(palace,variant)
        palace.write(f'expansion_sunken_palace_{variant}')
