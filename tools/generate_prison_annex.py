"""Optional large prison annex built from the final stock layered NBT.

Compact templates remain available for saved pieces and unsupported terrain.
Only new expanded-template IDs use these annex assets; no direct world edits.
"""
from collections import deque
from itertools import product
from hashlib import sha256
from pathlib import Path
from argparse import ArgumentParser
import gzip,json,struct
from crafts_stonework_veins import read_nbt,write_nbt,int_value
from rework_dungeon_spaces import state,actor,STAIRS,BARS,BARREL,PRISON_SUPPLY,decoded
from rework_dungeon_spaces import reachable,DIRS

ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata'
WIDTH=33
ADDITION={(x,z)for x,z in product(range(19,32),range(7,18))}|{(x,z)for x,z in product(range(19,28),range(3,7))}|{(x,z)for x,z in product(range(23,33),range(18,22))}
NEW_ACTORS=(('corpse_dog',(21,1,9)),('iron_mask_prisoner',(26,1,14)),('lampless_watchman',(30,1,20)))
MOUTHS={(x,y,z)for x,y,z in product((18,19),(1,2,3),(11,16))}

def cell(x,y,z,name,props=None,table=None):
    return (state(name,props or {}),None if table is None else (10,{b'id':(8,b'minecraft:barrel'),b'LootTable':(8,table.encode())}))
def generate(base):
    head,doc=read_nbt(gzip.decompress(base));palette=doc[b'palette'][1][1];blocks=doc[b'blocks'][1][1]
    assert tuple(map(int_value,doc[b'size'][1][1]))==(19,10,23)
    before={tuple(map(int_value,r[b'pos'][1][1])):r for r in blocks}
    assert len(before)==len(blocks)
    changes={}
    def put(x,y,z,n,props=None,table=None):
        p=(x,y,z);assert 0<=x<WIDTH and 0<=y<10 and 0<=z<23
        changes[p]=cell(*p,n,props,table)
    # Irregular wings avoid the old rectangular silhouette. All rooms share
    # solid support and a sealed roof at old underground grade.
    for x,z in sorted(ADDITION):
        boundary=any((x+dx,z+dz) not in ADDITION for dx,dz in DIRS)
        for y in range(8):
            block='deepslate_tiles' if y==0 else 'deepslate_bricks' if y==7 or boundary else 'air'
            put(x,y,z,block)
    # Two independent doorways loop back to the established prison.
    for p in MOUTHS:
        if p[0]==18:
            assert palette[int_value(before[p][b'state'][1])]==state('deepslate_bricks',{}) and b'nbt'not in before[p]
        put(*p,'air')
    # North evidence office has a two-lane open entrance and ruined shelves.
    for x in range(20,27):
        if x not in (22,23):
            for y in (1,2,3):put(x,y,6,'chiseled_deepslate' if x in (20,26) else 'deepslate_bricks')
    for x in (20,25,26):put(x,1,4,'bookshelf')
    # Interior split wall makes the central courtroom navigable from two
    # routes; room arches and tall open ceiling prevent a single giant box.
    for z in range(8,17):
        if z not in (10,11,15,16):
            for y in (1,2,3):put(24,y,z,'deepslate_bricks' if z%2==0 else 'iron_bars',None if z%2==0 else BARS)
        put(24,4,z,'deepslate_bricks')
    for x,z in ((20,8),(22,16),(27,8),(30,16)):
        for y in range(1,6):put(x,y,z,'chiseled_deepslate' if y in (1,5) else 'deepslate_bricks')
    for x,z in ((23,9),(25,13),(28,16),(25,20)):
        put(x,6,z,'ochre_froglight',{'axis':'y'})
    # Rear courtroom gives a raised sightline and a guarded but accessible
    # supply cache. Three ordinary vanilla steps, no redstone/loot lock.
    for i in range(3):put(29,i+1,i+8,'deepslate_brick_stairs',STAIRS)
    for x,z in product(range(28,31),range(11,16)):put(x,3,z,'deepslate_tiles')
    for z in range(11,16):put(30,4,z,'iron_bars',BARS)
    for x in range(28,30):put(x,4,15,'iron_bars',BARS)
    put(28,4,13,'barrel',BARREL,PRISON_SUPPLY)
    # Southern service wing is physically separate and accessible: two
    # retaining walls, one open route. Distinct resident/ambient room.
    for x in (23,24,28,29,30,31,32):
        if x in (23,32):continue # exterior wall remains the shell
        for y in (1,2):put(x,y,18,'deepslate_bricks')
    for x in (25,26,27):
        for y in (1,2,3):put(x,y,18,'air')
    for x in (25,27,30):put(x,1,19,'cauldron')
    # Build typed NBT by retaining old order, adding support blocks before
    # new soft states and block entities, and never replacing original loot.
    for p,(new,be) in sorted(changes.items(),key=lambda r:(2 if r[1][1] else 1 if r[1][0][b'Name'][1] in (b'minecraft:air',b'minecraft:iron_bars') else 0,r[0][1],r[0][0],r[0][2])):
        if new not in palette:palette.append(new)
        if p in before:
            assert p in MOUTHS and b'nbt' not in before[p]
            row=before[p]
        else:
            assert (p[0],p[2]) in ADDITION
            row={b'pos':(9,(3,[struct.pack('>i',a)for a in p]))}
            blocks.append(row)
        row[b'state']=(3,struct.pack('>i',palette.index(new)))
        if be:row[b'nbt']=be
    doc[b'size']=(9,(3,[struct.pack('>i',a)for a in (WIDTH,10,23)]))
    already=doc[b'entities'][1][1]
    assert len(already)==3
    already.extend(actor(mob,p)for mob,p in NEW_ACTORS)
    return gzip.compress(write_nbt(head,doc),compresslevel=9,mtime=0)

def validate(blob,base,variant):
    size,states,k,nbt,entities=decoded(blob);old,oc,ok,onbt,oe=decoded(base)
    assert size==(WIDTH,10,23)
    assert all(states[p]==v for p,v in oc.items() if p not in MOUTHS)
    assert all(nbt[p]==v for p,v in onbt.items())
    assert len(nbt)==len(onbt)+1 and len(entities[1][1])==6
    assert oe[1][1]==entities[1][1][:3]
    free={'air','stone_button'}
    lower=lambda p:k.get((p[0],1,p[1])) in free and k.get((p[0],2,p[1])) in free and k.get((p[0],0,p[1])) not in (None,'air')
    seen=reachable(((9,14)[variant],8),DIRS,lower)
    assert {(18,11),(19,11),(18,16),(19,16),(22,5),(26,14),(26,19),(30,20),(28,8),(3,17),(4,10)}<=seen,({(18,11),(19,11),(18,16),(19,16),(22,5),(26,14),(26,19),(30,20),(28,8),(3,17),(4,10)}-seen,variant)
    assert all((x,z)in seen for _,(x,y,z)in NEW_ACTORS)
    for i in range(3):
        p=(29,i+1,i+8);assert states[p]==state('deepslate_brick_stairs',STAIRS)
        assert all(k[(p[0],p[1]+d,p[2])]=='air'for d in (1,2))
    upper=lambda p:k.get((p[0],3,p[1]))=='deepslate_tiles' and k.get((p[0],4,p[1]))=='air' and k.get((p[0],5,p[1]))=='air'
    deck=reachable((29,11),DIRS,upper)
    assert (29,13) in deck and k[28,4,13]=='barrel'
    # Every authored extension floor/roof, excluding intended connections,
    # is closed and supported. No placement extends beyond 33×10×23.
    assert all(k[x,0,z]=='deepslate_tiles' and k[x,7,z]=='deepslate_bricks'for x,z in ADDITION)
    assert all(k.get((x,y,z))!='air' for x,z in ADDITION if any((x+dx,z+dz) not in ADDITION for dx,dz in DIRS) for y in range(1,7) if (x,y,z)not in MOUTHS and not(z==18 and x in(25,26,27)))
    return {'bounds':size,'annex_ground_columns':len(ADDITION),'annex_reachable_lower':sum(x>=19 for x,z in seen),'upper_nodes':len(deck),'resident_count':6,'cache_count':len(nbt),'sha256':sha256(blob).hexdigest()}

def run(directory,apply):
    out={}
    for v in (0,1):
        name=f'expansion_prison_extended_{v}'
        base=(directory/'structures/ancient'/f'expansion_prison_{v}.nbt').read_bytes()
        data=generate(base);out[name]=validate(data,base,v)
        loc='riftstrata:ancient/'+name
        pool=(json.dumps({'name':loc,'fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':loc,'processors':'minecraft:empty','projection':'rigid'}}]},indent=2)+'\n').encode()
        paths={directory/'structures/ancient'/(name+'.nbt'):data,directory/'worldgen/template_pool/ancient'/(name+'.json'):pool}
        for path,raw in paths.items():
            if apply:path.write_bytes(raw)
            else:assert path.read_bytes()==raw,path
    print(json.dumps(out,indent=2))
if __name__=='__main__':
    p=ArgumentParser(description=__doc__);p.add_argument('--write',action='store_true');p.add_argument('--root',type=Path,default=ROOT);a=p.parse_args();run(a.root,a.write)
