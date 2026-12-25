"""#133: authored full ice hall, independent from the certified compact shrines.
Only these owned resource paths are owned here. Default is read-only --check.
"""
from pathlib import Path
from argparse import ArgumentParser
from collections import deque
from itertools import product
import gzip,io,json,zlib
import generate_ancient as nb
from exploration_reward_loot import new_table
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata'
NAME='expansion_ice_temple'; SIZE=(19,12,23)
def build(arm):
    a=nb.Build(SIZE)
    a.box((0,0,0),(18,11,22),'packed_ice')
    a.box((1,1,1),(17,10,21),'air')
    ent=5 if arm==0 else 13
    a.box((ent-1,1,0),(ent+1,3,0),'air')
    a.box((8,1,22),(10,3,22),'air')
    for z in range(1,22):a.put(11,0,z,'blue_ice')
    for z in range(5,17):
        a.put(8,1,z,'water',{'level':'0'})
        for x in (7,9):a.put(x,1,z,'packed_ice')
    for z in (4,17):a.put(8,1,z,'packed_ice')
    for z in (4,9,14,19):
        a.put(5,3,z,'redstone_lamp',{'lit':'false'})
        a.put(6,3,z,'lever',{'face':'wall','facing':'east','powered':'false'})
        a.put(5,2,z,'blue_ice')
    a.box((2,1,14),(4,3,14),'packed_ice')
    a.put(3,1,18,'barrel',{'facing':'up','open':'false'},{'id':nb.T('minecraft:barrel'),'LootTable':nb.T('riftstrata:chests/wilderness/full_ice_temple')})
    return a

def validate(a,arm):
    def name(p):return a.blocks[p][0]
    assert len(a.blocks)==19*12*23 and not a.entities
    wet={(8,1,z)for z in range(5,17)}
    assert {p for p,b in a.blocks.items()if b[0]=='water'}==wet
    for x,y,z in wet:
        assert dict(a.blocks[x,y,z][1])=={'level':'0'}
        for nx,ny,nz in ((x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y,z-1),(x,y,z+1)):
            assert name((nx,ny,nz)) in ('water','packed_ice')
    assert all(name((11,0,z))=='blue_ice' and name((11,1,z))==name((11,2,z))=='air' for z in range(1,22))
    switches={(6,3,z)for z in (4,9,14,19)}
    assert {p for p,b in a.blocks.items()if b[0]=='lever'}==switches
    assert all(name((5,3,z))=='redstone_lamp' and name((5,2,z))=='blue_ice' and dict(a.blocks[6,3,z][1])=={'face':'wall','facing':'east','powered':'false'} for z in (4,9,14,19))
    assert not any(b[0]=='ice' for b in a.blocks.values())
    target={(9,22),(3,17),(3,19)}|{(6,z)for z in (4,9,14,19)}|{(11,z)for z in range(1,22)}
    entry=(5 if arm==0 else 13,0);vis={entry};q=deque([entry])
    while q:
        x,z=q.popleft()
        for u,v in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if 0<=u<19 and 0<=v<23 and (u,v)not in vis and name((u,1,v))==name((u,2,v))=='air' and name((u,0,v))!='air':
                vis.add((u,v));q.append((u,v))
    assert target<=vis
    assert a.blocks[3,1,18][2]['LootTable']==nb.T('riftstrata:chests/wilderness/full_ice_temple')
    # Doors are the only perimeter breaches. Both are exactly 3×3.
    front=entry[0]
    expected={(x,y,0)for x in range(front-1,front+2)for y in range(1,4)}|{(x,y,22)for x in range(8,11)for y in range(1,4)}
    assert {p for p in a.blocks if (p[0] in (0,18)or p[1]in (0,11)or p[2]in(0,22))and name(p)=='air'}==expected
    return len(vis)
def encoded(a):
    buf=io.BytesIO()
    with gzip.GzipFile(fileobj=buf,mode='wb',mtime=0) as gz:gz.write(b'\x0a\x00\x00'+nb.value(10,a.to_data()))
    return buf.getvalue()
def jsonb(x):return (json.dumps(x,indent=2)+'\n').encode()
def files():
    out={}
    for arm in range(2):
        a=build(arm);nodes=validate(a,arm)
        out[f'structures/ancient/{NAME}_{arm}.nbt']=encoded(a)
        desc=f'riftstrata:ancient/{NAME}_{arm}'
        out[f'worldgen/template_pool/ancient/{NAME}_{arm}.json']=jsonb({'name':desc,'fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':desc,'processors':'riftstrata:full_ice_seam_guard','projection':'rigid'}}]})
        print(f'arm{arm}: water12 switches4 dry ice21, {nodes} connected dry floor nodes')
    out[f'worldgen/structure/{NAME}.json']=jsonb({'type':'riftstrata:full_ice_temple','biomes':'#riftstrata:has_structure/full_ice_temple','step':'surface_structures','terrain_adaptation':'none','spawn_overrides':{},'west_pool':f'riftstrata:ancient/{NAME}_0','east_pool':f'riftstrata:ancient/{NAME}_1'})
    out['worldgen/structure_set/full_ice_temple.json']=jsonb({'structures':[{'structure':f'riftstrata:{NAME}','weight':1}],'placement':{'type':'minecraft:random_spread','spacing':42,'separation':22,'salt':zlib.crc32(f'riftstrata:{NAME}'.encode())&0x7fffffff,'exclusion_zone':{'other_set':'riftstrata:shallow_ice_temple','chunk_count':8}}})
    out['worldgen/processor_list/full_ice_seam_guard.json']=jsonb({'processors':[{'processor_type':'riftstrata:full_ice_seam_guard'}]})
    out['tags/worldgen/biome/has_structure/full_ice_temple.json']=jsonb({'replace':False,'values':['minecraft:frozen_peaks','minecraft:snowy_slopes','minecraft:snowy_plains']})
    out['loot_tables/chests/wilderness/full_ice_temple.json']=jsonb(new_table('wilderness/full_ice_temple'))
    return out
if __name__=='__main__':
    p=ArgumentParser();p.add_argument('--write',action='store_true');p.add_argument('--check',action='store_true');a=p.parse_args()
    for path,data in files().items():
        target=ROOT/path
        if a.write:target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
        else:assert target.read_bytes()==data,path
    print('Full ice temple generator owned files byte-exact.')
