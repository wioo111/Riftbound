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

def build_special(kind,v):
    palette={'ice_temple':'packed_ice','sunken_palace':'prismarine_bricks','corrupt_altar':'deepslate_tiles'}
    a=nb.Build((W,12,L))
    a.box((0,0,0),(W-1,11,L-1),palette[kind])
    a.box((1,1,1),(17,10,21),'air')
    ent=5 if v==0 else 13
    a.box((ent-1,1,0),(ent+1,3,0),'air')
    a.box((8,1,22),(10,3,22),'air')
    if kind=='ice_temple':
        for z in range(1,22):
            a.put(9,0,z,'blue_ice')
        a.box((8,1,5),(8,1,16),'water')
        for z in (4,9,14,19):
            a.put(5,3,z,'redstone_lamp',{'lit':'false'})
            a.put(6,3,z,'lever',{'face':'wall','facing':'east','powered':'false'})
            a.put(5,2,z,'blue_ice')
        a.box((2,1,14),(4,3,14),'ice')
        loot='minecraft:chests/igloo_chest'
    elif kind=='sunken_palace':
        # Submerged center, with protected breathable side alcoves accessed from beneath.
        a.box((1,1,1),(17,4,21),'water')
        for z in (6,15):
            a.box((2,2,z-1),(5,6,z+2),'prismarine')
            a.box((3,3,z),(4,5,z+1),'air')
            a.box((3,2,z),(4,2,z+1),'water')
            a.put(3,5,z,'sea_lantern')
        a.box((7,5,17),(11,7,20),'dark_prismarine')
        a.box((8,5,18),(10,6,19),'air')
        a.put(9,4,18,'water')
        a.put(9,5,18,'air')
        a.put(9,5,19,'barrel',{'facing':'up','open':'false'},
              {'id':nb.T('minecraft:barrel'),'LootTable':nb.T('minecraft:chests/shipwreck_treasure')})
        loot='minecraft:chests/underwater_ruin_big'
    else:
        a.box((2,5,4),(16,5,17),'polished_deepslate')
        for x,z in ((5,6),(13,15)):
            a.box((x,5,z),(x,5,z),'air')
            for y in range(1,7):
                a.put(x+1,y,z,'cobbled_deepslate')
                a.put(x,y,z,'ladder',{'facing':'west','waterlogged':'false'})
        a.put(9,6,10,'crying_obsidian')
        for x in (6,12):
            a.put(x,6,10,'redstone_torch',{'lit':'true'})
        loot='minecraft:chests/ruined_portal'
    a.put(3,1,18,'barrel',{'facing':'up','open':'false'},
          {'id':nb.T('minecraft:barrel'),'LootTable':nb.T(loot)})
    return a

def library_mezzanine():
    # Preserve baseline rooms. This third library swaps the dead-end stacks
    # for a reading balcony: climb either ladder, cross, or stay downstairs.
    a=build('library',1)
    a.box((10,4,14),(16,4,20),'polished_deepslate')
    for x,z in ((11,15),(15,19)):
        a.put(x,4,z,'air')
        for y in range(1,6):
            a.put(x+1,y,z,'deepslate_bricks')
            a.put(x,y,z,'ladder',{'facing':'west','waterlogged':'false'})
    for x in range(10,17):
        a.put(x,5,14,'spruce_fence',
              {'east':'true' if x<16 else 'false','west':'true' if x>10 else 'false',
               'north':'false','south':'false','waterlogged':'false'})
    a.put(14,5,16,'bookshelf')
    a.put(15,5,16,'bookshelf')
    a.put(14,5,17,'lectern',{'facing':'south','has_book':'false','powered':'false'})
    a.put(16,5,18,'barrel',{'facing':'up','open':'false'},
          {'id':nb.T('minecraft:barrel'),'LootTable':nb.T('minecraft:chests/stronghold_library')})
    # Two optional acoustic corners. Direct vanilla plate-to-note power; no clock,
    # particles, item requirement, shared registration or risk to either ladder.
    acoustic=((10,18,11,18,'spruce_planks','bass','5'),
              (16,16,16,17,'packed_ice','chime','12'))
    for x,z,px,pz,support,instrument,note in acoustic:
        a.put(x,4,z,support)
        a.put(x,5,z,'note_block',{'instrument':instrument,'note':note,'powered':'false'})
        a.put(px,5,pz,'stone_pressure_plate',{'powered':'false'})
    validate(a,1)
    validate_mezzanine_acoustics(a,acoustic)
    for x,z in ((11,15),(15,19)):
        assert all(a.blocks[(x,y,z)][0]=='ladder' and a.blocks[(x+1,y,z)][0]=='deepslate_bricks' for y in range(1,6))
        assert a.blocks[(x,6,z)][0]=='air'
    assert a.blocks[(16,5,18)][0]=='barrel'
    return a

def validate_mezzanine_acoustics(a,acoustic):
    def cell(x,y,z):
        return a.blocks.get((x,y,z),('air',))[0]
    pads={(p,q) for _,_,p,q,*_ in acoustic}
    for x,z,px,pz,support,_,_ in acoustic:
        assert abs(x-px)+abs(z-pz)==1
        assert cell(x,4,z)==support and cell(x,5,z)=='note_block' and cell(x,6,z)=='air'
        assert cell(px,4,pz)=='polished_deepslate' and cell(px,5,pz)=='stone_pressure_plate'
    # The reading lane and treasure remain reachable without actuating the plates.
    # Ladder cells work as endpoints even though their floor is open.
    ladders={(11,15),(15,19)}
    def walk(x,z):
        return 10<=x<=16 and 14<=z<=20 and (x,z) not in pads and (
            (x,z) in ladders or cell(x,4,z)!='air' and cell(x,5,z)=='air' and cell(x,6,z)=='air')
    start=(11,15)
    seen={start}
    queue=deque([start])
    while queue:
        x,z=queue.popleft()
        for q in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if q not in seen and walk(*q):
                seen.add(q)
                queue.append(q)
    assert (15,19) in seen and ((15,18) in seen or (16,19) in seen)

def check_special(a,kind,v):
    x=5 if v==0 else 13
    assert a.blocks[(x,2,0)][0]=='air' and a.blocks[(9,2,22)][0]=='air'
    assert a.blocks[(3,1,18)][0]=='barrel'
    if kind=='ice_temple':
        assert a.blocks[(8,1,10)][0]=='water'
        assert all(a.blocks[(6,3,z)][0]=='lever' and a.blocks[(5,3,z)][0]=='redstone_lamp' for z in (4,9,14,19))
    elif kind=='sunken_palace':
        assert all(a.blocks[(3,3,z)][0]=='air' and a.blocks[(3,2,z)][0]=='water' for z in (6,15))
        assert a.blocks[(9,5,19)][0]=='barrel'
    else:
        assert all(a.blocks[(x,y,z)][0]=='ladder' for x,z in ((5,6),(13,15)) for y in range(1,7))

def main():
    nb.j('tags/worldgen/biome/has_structure/expansion_dungeons.json',{'replace':False,'values':BIOMES})
    sets={'caves':[],'ice':[],'ocean':[],'corruption':[]}
    kinds={'prison':'caves','library':'caves','mine':'caves','ice_temple':'ice','sunken_palace':'ocean','corrupt_altar':'corruption'}
    for k,values in {'ice':['minecraft:frozen_peaks','minecraft:snowy_slopes'],'ocean':['minecraft:deep_ocean','minecraft:deep_cold_ocean'],'corruption':['riftbound:corruption']}.items():
        nb.j('tags/worldgen/biome/has_structure/expansion_dungeons_'+k+'.json',{'replace':False,'values':values})
    for kind,group in kinds.items():
        key='expansion_'+kind
        for v in range(2):
            a=build_mine(v) if kind=='mine' else build(kind,v) if group=='caves' else build_special(kind,v)
            (check_mine(a) if kind=='mine' else validate(a,v) if group=='caves' else check_special(a,kind,v))
            a.write(key+'_'+str(v))
        options=[key+'_0',key+'_1']
        if kind=='library':
            library_mezzanine().write(key+'_mezzanine')
            options.append(key+'_mezzanine')
        nb.pool(key,options)
        nb.j('worldgen/structure/'+key+'.json',dict(type='minecraft:jigsaw',
            biomes='#riftbound:has_structure/expansion_dungeons'+('' if group=='caves' else '_'+group),step='underground_structures',
            terrain_adaptation='none',start_pool='riftbound:ancient/'+key,size=0,
            start_height={'type':'minecraft:uniform','min_inclusive':{'absolute':31 if group=='ocean' else -29},'max_inclusive':{'absolute':41 if group=='ocean' else -12}},
            max_distance_from_center=28,spawn_overrides={},use_expansion_hack=False))
        sets[group].append({'structure':'riftbound:'+key,'weight':1})
    for n,(key,structures) in enumerate(sets.items()):
        path='expansion_dungeons'+('' if key=='caves' else '_'+key)
        nb.j('worldgen/structure_set/'+path+'.json',{'structures':structures,
            'placement':{'type':'minecraft:random_spread','spacing':42,'separation':22,'salt':80361509+n*977,
             'exclusion_zone':{'other_set':'riftbound:ancient_waystations','chunk_count':8}}})
    print('PASS: prison/library routes, mine rails, temple lamps, palace air pockets, altar ladder geometry')

if __name__=='__main__':
    main()
