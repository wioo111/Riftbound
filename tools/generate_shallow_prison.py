"""Generate or verify the two authored shallow prison templates."""

from collections import deque
from pathlib import Path
from argparse import ArgumentParser
import gzip
import json
import generate_ancient as nb


W,H,L=19,8,23
MAIN=(9,1,2)
EXIT=(9,1,22)
TREASURE=(3,1,18)
BIOMES=[f'minecraft:{key}' for key in ('plains','sunflower_plains','meadow','forest','birch_forest','savanna')]

def build_old(variant):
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
        a.put(1,3,z,'wall_torch',{'facing':'east'})
        a.put(17,3,z,'wall_torch',{'facing':'west'})

    for x in (3,15):
        for z in (5,7,13,15):
            a.put(x,1,z,'chain',dict(axis='y',waterlogged='false'))
            a.put(x,2,z,'chain',dict(axis='y',waterlogged='false'))

    for x in range(1,7):
        if x!=5:
            a.box((x,1,16),(x,3,16),'cracked_deepslate_bricks')
    for z in range(16,22):
        a.box((7,1,z),(7,3,z),'deepslate_bricks')
    # Dogleg keeps the supply barrel hidden from the main corridor.
    a.put(*TREASURE,'barrel',dict(facing='up',open='false'),{'id':nb.T('minecraft:barrel'),'LootTable':nb.T('minecraft:chests/stronghold_corridor')})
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

AIR={'air','stone_button'}
def build_shallow(variant):
 a=build_old(variant)
 x=(9,14)[variant]
 # Full shell excluding only three-step headroom over the bounded stair flight.
 for y in (1,2,3):
  for xx in range(x-1,x+2): a.put(xx,y,0,'deepslate_bricks')
  for xx in range(8,11): a.put(xx,y,L-1,'deepslate_bricks')
 # Both top inlets are one-block wide; no surface digging outside the template.
 a.size=(W,10,L)
 a.put(x,7,0,'polished_deepslate')
 a.put(x,8,0,'air')
 a.put(x,9,0,'air')
 for z in range(1,8):
  y=8-z
  a.put(x,y,z,'deepslate_brick_stairs',dict(facing='north',half='bottom',shape='straight',waterlogged='false'))
  for yy in range(y+1,y+4):
   if yy<10:a.put(x,yy,z,'air')
 # Ground landing needs the same full floor as the existing prison.
 return a
def add_optional_recess(a):
    """A fixed-bar inspection nook with two open mouths; no new trigger or loot."""
    def place(x,y,z,block):
        assert a.blocks[(x,y,z)][0]=='air', ('protected authored cell', x,y,z)
        props=dict.fromkeys(('east','north','south','west','waterlogged'),'false') if block=='iron_bars' else {}
        a.put(x,y,z,block,props)
    for y in (1,2):
        for z in (17,19,21): place(12,y,z,'iron_bars')
        for x in range(13,17):
            for z in (17,21): place(x,y,z,'deepslate_bricks' if x%2==0 else 'iron_bars')
        for z in (18,19,20): place(16,y,z,'iron_bars')
    place(15,1,19,'cauldron')


def geom(a,v):
 x=(9,14)[v]
 cell=lambda x,y,z:a.blocks.get((x,y,z),('outside',))[0]
 start=(x,0,8)
 for z in range(1,8):
  y=8-z
  assert a.blocks[(x,y,z)][:2]==('deepslate_brick_stairs',tuple(sorted({'facing':'north','half':'bottom','shape':'straight','waterlogged':'false'}.items())))
  assert all(cell(x,yy,z)=='air' for yy in range(y+1,min(y+4,10)))
 assert cell(x,7,0)=='polished_deepslate' and cell(x,1,8)=='air' and cell(x,2,8)=='air'
 assert all(cell(i,j,L-1)=='deepslate_bricks' for i in range(8,11) for j in range(1,4))
 # Closed iron door stays solid. The existing side bypass reaches the hidden loot interaction spot.
 q=deque([(x,8)]); seen=set(q)
 while q:
  i,k=q.popleft()
  for xx,zz in ((i-1,k),(i+1,k),(i,k-1),(i,k+1)):
   if (xx,zz) in seen: continue
   if all(cell(xx,yy,zz) in AIR for yy in (1,2)):
    seen.add((xx,zz));q.append((xx,zz))
 assert {(3,17),(4,10),(9,9),(9,21)}<=seen and (9,10) not in seen
 assert cell(9,1,9)=='stone_button'
 assert a.blocks[(3,1,18)][2]['LootTable']==nb.T('minecraft:chests/stronghold_corridor')
 assert all(0<=i<W and 0<=j<10 and 0<=k<L for i,j,k in a.blocks)
 print('SCHEMATIC',v,'connected level nodes',len(seen),'rise',7, 'authored',len(a.blocks))

def generate():
    for variant in (0,1):
        candidate=build_shallow(variant)
        add_optional_recess(candidate)
        from generate_dungeon_room_variants import apply_build_room
        apply_build_room("expansion_prison",variant,candidate)
        from rework_dungeon_spaces import apply_build
        apply_build("expansion_prison",variant,candidate)
        geom(candidate,variant)
        name=f'expansion_prison_{variant}'
        candidate.write(name)
        nb.j('worldgen/template_pool/ancient/'+name+'.json', {'name':'riftstrata:ancient/'+name,
            'fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element',
                 'location':'riftstrata:ancient/'+name,'processors':'minecraft:empty','projection':'rigid'}}]})
    nb.j('tags/worldgen/biome/has_structure/expansion_prison.json', {'replace':False,'values':BIOMES})
    nb.j('worldgen/structure/expansion_prison.json', {'type':'riftstrata:shallow_prison',
        'biomes':'#riftstrata:has_structure/expansion_prison','step':'surface_structures','terrain_adaptation':'none',
        'spawn_overrides':{},'west_pool':'riftstrata:ancient/expansion_prison_0','east_pool':'riftstrata:ancient/expansion_prison_1'})
    nb.j('worldgen/structure_set/expansion_prison.json', {'structures':[{'structure':'riftstrata:expansion_prison','weight':1}],
        'placement':{'type':'minecraft:random_spread','spacing':48,'separation':24,'salt':1104661428,
           'exclusion_zone':{'other_set':'riftstrata:expansion_mine','chunk_count':5}}})

def unique_members(pairs):
    result={}
    for k,v in pairs:
        if k in result: raise ValueError(f"duplicate JSON member: {k}")
        result[k]=v
    return result


def canonical_json(raw):
    return json.dumps(json.loads(raw,object_pairs_hook=unique_members),
                      sort_keys=True,separators=(',',':'),allow_nan=False)


def matches(path, actual, expected):
    # Compare the whole native NBT document, not the local DEFLATE encoding.
    if path.suffix=='.nbt':
        return gzip.decompress(actual)==gzip.decompress(expected)
    if path.suffix=='.json':
        return canonical_json(actual)==canonical_json(expected)
    raise ValueError(f'unsupported Prison asset: {path}')


if __name__=='__main__':
    if not __debug__:raise SystemExit('Prison verification must run without Python optimization')
    opts=ArgumentParser()
    opts.add_argument('--write', action='store_true')
    update=opts.parse_args().write
    batch={}
    nb._pending=batch
    try:generate()
    finally:nb._pending=None
    required={
        'structures/ancient/expansion_prison_0.nbt','structures/ancient/expansion_prison_1.nbt',
        'worldgen/template_pool/ancient/expansion_prison_0.json','worldgen/template_pool/ancient/expansion_prison_1.json',
        'tags/worldgen/biome/has_structure/expansion_prison.json',
        'worldgen/structure/expansion_prison.json','worldgen/structure_set/expansion_prison.json',
    }
    assert {Path(path).as_posix() for path in batch}==required
    for path,expected in batch.items():
        dest=nb.ROOT/Path(path)
        try:
            equal=dest.is_file() and matches(dest,dest.read_bytes(),expected)
        except (ValueError,OSError,EOFError) as error:
            if not update:raise SystemExit(f'asset mismatch: {path}: {error}') from error
            equal=False
        if not equal and update:nb.write(path,expected)
        elif not equal:raise SystemExit(f'asset mismatch: {path}')
    print(f'PASS authored shallow prison assets: {len(batch)}')
