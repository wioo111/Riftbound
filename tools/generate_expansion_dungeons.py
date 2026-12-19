"""Editable Java 1.20.1 vanilla dungeon structures; python tools/generate_expansion_dungeons.py."""
import generate_ancient as nb
from collections import deque

W,H,L=19,8,23
MAIN=(9,1,2)
EXIT=(9,1,22)
TREASURE=(3,1,18)
BIOMES=['minecraft:dripstone_caves','minecraft:lush_caves']

def build(kind, variant):
    a=nb.Build((W,H,L))
    a.room((0,0,0),(W-1,H-1,L-1))
    a.box((1,0,1),(17,0,21),'deepslate_tiles')
    for x in range(1,18):
        if x not in (4,9):
            a.box((x,1,10),(x,5,10),'deepslate_bricks')
    for y,half in ((1,'lower'),(2,'upper')):
        a.put(9,y,10,'iron_door',dict(half=half,facing='north',hinge='left',open='false',powered='false'))
    # Side bypass remains walkable when the iron door is shut.
    a.box((4,1,10),(4,2,10),'air')
    a.put(4,0,10,'cracked_deepslate_bricks')
    for z in (5,8,13,16,19):
        a.put(1,3,z,'torch')
        a.put(17,3,z,'torch')
    for x in (3,15):
        for z in (5,7,13,15):
            if kind=='prison':
                a.put(x,1,z,'chain',dict(axis='y',waterlogged='false'))
                a.put(x,2,z,'chain',dict(axis='y',waterlogged='false'))
            else:
                a.put(x,1,z,'bookshelf')
                a.put(x,2,z,'bookshelf')
                a.put(x+1 if x<9 else x-1,1,z,'bookshelf')
    for x in range(1,7):
        if x!=5:
            a.box((x,1,16),(x,3,16),'cracked_deepslate_bricks' if kind=='prison' else 'bookshelf')
    for z in range(16,22):
        a.box((7,1,z),(7,3,z),'deepslate_bricks')
    # Dogleg keeps the supply barrel hidden from the main corridor.
    a.put(*TREASURE,'barrel',dict(facing='up',open='false'),{'id':nb.T('minecraft:barrel'),'LootTable':nb.T('minecraft:chests/stronghold_corridor' if kind=='prison' else 'minecraft:chests/stronghold_library')})
    # Climbable natural cave entrance where terrain intersects the open edge.
    if variant==0:
        a.box((8,1,0),(10,3,0),'air')
        a.box((7,1,1),(7,2,3),'deepslate_bricks')
    else:
        a.box((13,1,0),(15,3,0),'air')
        a.box((11,1,2),(13,3,2),'deepslate_bricks')
        a.put(14,0,1,'polished_deepslate')
    a.box((8,1,22),(10,3,22),'air')
    a.put(9,0,21,'yellow_terracotta')
    # Vanilla button can open main door from one side, but no item or
    # mechanism is required to pass the ruin via the side opening.
    a.put(9,1,9,'stone_button',dict(face='floor',facing='north',powered='false'))
    return a

def validate(a, variant):
    def cell(x,y,z): return a.blocks.get((x,y,z),('air',))[0]
    def free(x,z): return 0<=x<W and 0<=z<L and all(cell(x,y,z) in {'air','stone_button'} for y in (1,2))
    origin=(9 if variant==0 else 14,0)
    targets={(9,22),(3,17),(4,10)}
    seen={origin}
    q=deque([origin])
    while q:
        x,z=q.popleft()
        for p in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            if p not in seen and free(*p):
                seen.add(p); q.append(p)
    assert targets<=seen and (9,10) not in seen
    assert cell(3,1,18)=='barrel'

def build_mine(variant):
    a=nb.Build((W,12,L))
    a.room((0,0,0),(W-1,11,L-1))
    # Independent upper cart platform and lower drift; loose carts are player-placed.
    for y,x,za,zb in ((1,8,2,20),(6,11,4,18)):
        a.box((x-2,y-1,za),(x+2,y-1,zb),'polished_deepslate')
        for z in range(za+1,zb):
            a.put(x,y,z,'rail',dict(shape='north_south',waterlogged='false'))
    for y in range(1,7):
        for x,z,facing in ((13,5,'west'),(13,17,'west')):
            a.put(x+1,y,z,'deepslate_bricks')
            a.put(x,y,z,'ladder',dict(facing=facing,waterlogged='false'))
            a.put(x-1,y,z,'air')
    for z in (5,17):
        a.put(12,5,z,'polished_deepslate')
        a.put(12,6,z,'air')
        a.put(12,7,z,'air')
    a.box((1,1,13),(6,4,13),'deepslate_bricks')
    a.box((4,1,13),(4,2,13),'air')
    a.put(3,1,17,'barrel',dict(facing='up',open='false'),
          {'id':nb.T('minecraft:barrel'),'LootTable':nb.T('minecraft:chests/abandoned_mineshaft')})
    ent=8 if variant==0 else 12
    a.box((ent-1,1,0),(ent+1,3,0),'air')
    a.box((7,1,22),(9,3,22),'air')
    if variant:
        a.box((8,1,2),(10,3,2),'cobbled_deepslate')
    for z in (5,10,14,19):
        a.put(7,3,z,'lantern',dict(hanging='false',waterlogged='false'))
        a.put(7,2,z,'deepslate_bricks')
    return a

def check_mine(a):
    for y,x,start,end in ((1,8,3,20),(6,11,5,18)):
        assert all(a.blocks[(x,y,z)][0]=='rail' for z in range(start,end))
    for z in (5,17):
        assert all(a.blocks[(13,y,z)][0]=='ladder' and a.blocks[(14,y,z)][0]=='deepslate_bricks' for y in range(1,7))
    assert a.blocks[(3,1,17)][0]=='barrel'

def main():
    nb.j('tags/worldgen/biome/has_structure/expansion_dungeons.json',{'replace':False,'values':BIOMES})
    structures=[]
    for kind in ('prison','library','mine'):
        key='expansion_'+kind
        for v in range(2):
            a=build_mine(v) if kind=='mine' else build(kind,v)
            (check_mine(a) if kind=='mine' else validate(a,v))
            a.write(key+'_'+str(v))
        nb.pool(key,[key+'_0',key+'_1'])
        nb.j('worldgen/structure/'+key+'.json',dict(type='minecraft:jigsaw',
            biomes='#riftbound:has_structure/expansion_dungeons',step='underground_structures',
            terrain_adaptation='none',start_pool='riftbound:ancient/'+key,size=0,
            start_height={'type':'minecraft:uniform','min_inclusive':{'absolute':-29},'max_inclusive':{'absolute':-12}},
            max_distance_from_center=28,spawn_overrides={},use_expansion_hack=False))
        structures.append({'structure':'riftbound:'+key,'weight':1})
    nb.j('worldgen/structure_set/expansion_dungeons.json',{'structures':structures,
       'placement':{'type':'minecraft:random_spread','spacing':42,'separation':22,'salt':80361509,
         'exclusion_zone':{'other_set':'riftbound:ancient_waystations','chunk_count':8}}})
    print('PASS: prison/library paths and closed-door bypasses; mine rails, ladders and loot; static geometry')

if __name__=='__main__':
    main()
