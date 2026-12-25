"""Independent wet interior with dry bells sealed vertically; all geometry uses vanilla blocks."""
from collections import deque
import generate_ancient as n

BELL_SHAFTS = ((3, 6), (14, 13))
BELL_LIFT_PALETTE_TAIL = ("minecraft:soul_sand", "minecraft:bubble_column")
WET = frozenset(("water", "bubble_column"))
FREE = WET | {"air"}


class PalaceBuild(n.Build):
    def to_data(self):
        data = super().to_data()
        # Preserve #153's reviewed placement stream and exact append-only palette:
        # the two new types occupy a tail while all existing state indices stay put.
        palette = data["palette"][1][1]
        names = [entry["Name"][1] for entry in palette]
        original = [i for i, name in enumerate(names) if name not in BELL_LIFT_PALETTE_TAIL]
        order = original + [names.index(name) for name in BELL_LIFT_PALETTE_TAIL]
        assert len(order) == len(palette)
        new_index = {old: i for i, old in enumerate(order)}
        data["palette"] = n.L(10, [palette[i] for i in order])
        for block in data["blocks"][1][1]:
            block["state"] = n.I(new_index[block["state"][1]])
        # #153 wrote an empty entity ListTag with TAG_End (zero length,
        # so either type is equivalent). Keep those already reviewed bytes.
        if not self.entities:
            data["entities"] = n.L(0, [])
        return data

def put_cache(a,p,table):
    a.put(*p,'barrel',{'facing':'up','open':'false'},
          {'id':n.T('minecraft:barrel'),'LootTable':n.T('minecraft:chests/'+table)})

def build_palace(v):
    a=PalaceBuild((19,12,23))
    a.box((0,0,0),(18,11,22),'prismarine_bricks')
    a.box((1,1,1),(17,10,21),'water')
    ent=5 if v==0 else 13
    # Raised front is the only opening and is also the return. Never bore into the rear ridge.
    a.box((ent-1,3,0),(ent+1,5,0),'water')
    for dx in (-2,2):
        a.put(ent+dx,4,0,'ochre_froglight',{'axis':'y'})
        a.put(9+dx,2,22,'sea_lantern')
    for x in range(ent-1,ent+2): a.put(x,6,0,'dark_prismarine')
    for x in range(8,11): a.put(x,4,22,'dark_prismarine')
    a.put(ent,0,2,'ochre_froglight',{'axis':'y'})
    # Entrances route around different central ribs without closing the broad swim corridor.
    span=(3,8) if v==0 else (10,15)
    a.box((span[0],1,4),(span[1],4,4),'dark_prismarine')
    for z in (5,10,15,20): a.put(9,0,z,'sea_lantern')
    for dx,z in BELL_SHAFTS:
        a.box((dx-1,3,z-1),(dx+2,7,z+2),'prismarine')
        a.box((dx,4,z),(dx+1,6,z+1),'air')
        a.box((dx,2,z),(dx+1,3,z+1),'water')
        a.put(dx,6,z,'sea_lantern')
        # One raised dry ledge, with a separate column still open between water and trapped air.
        a.put(dx+1,4,z+1,'prismarine_bricks')
        # A lamp in the original side wall marks the lift; the next column
        # remains ordinary source water, allowing players to swim down.
        a.put(dx-1,3,z,'sea_lantern')
        a.put(dx,0,z,'soul_sand')
        for y in (1, 2, 3):
            a.put(dx,y,z,'bubble_column',{'drag':'false'})
    # Dry treasure bell and wet supply barrel preserve old table choices.
    a.box((7,4,16),(12,8,20),'dark_prismarine')
    a.box((8,6,17),(11,7,19),'air')
    a.box((9,4,18),(10,5,18),'water')
    put_cache(a,(10,6,19),'shipwreck_treasure')
    a.put(8,6,19,'dark_prismarine')
    a.put(11,7,17,'sea_lantern')
    put_cache(a,(3,1,18),'underwater_ruin_big')
    from generate_dungeon_room_variants import apply_build_room
    apply_build_room('expansion_sunken_palace',v,a)
    from rework_dungeon_spaces import apply_build
    apply_build('expansion_sunken_palace',v,a)
    return a

def check_palace(a,v):
    states={p:t[0] for p,t in a.blocks.items()}
    ent=5 if v==0 else 13
    assert {p for p,s in states.items() if p[2] in (0,22) and s in WET}=={
        (x,y,0) for x in range(ent-1,ent+2) for y in (3,4,5)}
    assert not any(s=='jigsaw' for s in states.values())
    water={p for p,s in states.items() if s in WET}
    assert {p for p,s in states.items() if s=='bubble_column'}=={
        (x,y,z) for x,z in BELL_SHAFTS for y in (1,2,3)}
    for x,z in BELL_SHAFTS:
        assert states[x,0,z]=='soul_sand' and states[x-1,3,z]=='sea_lantern'
        for y in (1,2,3):
            assert a.blocks[x,y,z]==('bubble_column',(('drag','false'),),None)
            assert states[x+1,y,z]=='water'
        assert states[x+1,4,z]=='air' and all(states[x,y,z]=='air' for y in (4,5))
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
        return states.get(p) in FREE and states.get((x,y+1,z)) in FREE
    start=(ent,3,0); seen={start}; queue=deque([start])
    while queue:
        x,y,z=queue.popleft()
        for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y+1,z),(x,y-1,z)):
            if p not in seen and free(p): seen.add(p);queue.append(p)
    assert {(ent,4,0),(3,4,6),(14,4,13),(9,6,18),(3,1,17)}<=seen
    assert states[10,6,19]=='barrel' and states[3,1,18]=='barrel'

if __name__=='__main__':
    # Target just these two templates; do not recompress other #69 dungeons.
    for variant in (0,1):
        palace=build_palace(variant)
        check_palace(palace,variant)
        palace.write(f'expansion_sunken_palace_{variant}')
