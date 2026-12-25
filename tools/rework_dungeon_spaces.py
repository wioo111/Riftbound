"""Bounded, reproducible exploration-space overhaul for four native templates.

Preserves established structure IDs, sizes, generation admission and spacing,
entrances, safe exits, original loot, existing residents and old room variants.
Only authored air/water and optional roof surface cells may change. Source
builders and existing layered NBT use this exact same typed coordinate contract.
"""
from collections import deque
from pathlib import Path
from argparse import ArgumentParser
from itertools import product
from hashlib import sha256
import gzip,json,struct
from crafts_stonework_veins import read_nbt,write_nbt,int_value
import generate_ancient as nb

ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata/structures/ancient'
BARREL={'facing':'up','open':'false'}
BARS=dict.fromkeys(('east','north','south','west','waterlogged'),'false')
STAIRS={'facing':'south','half':'bottom','shape':'straight','waterlogged':'false'}
PRISON_SUPPLY='riftstrata:chests/wilderness/iron_gallery_supply'
PALACE_SUPPLY='riftstrata:chests/wilderness/palace_reliquary_supply'
# One-shot residents (template entities), never a repeating spawner. IDs
# already exist in WildCreatures/AbyssEcology. Keep original prison slot first.
PRISON_RESIDENTS=(('iron_mask_prisoner',(14,1,13)),('lampless_watchman',(6,1,8)),('iron_mask_prisoner',(9,1,18)))
PALACE_RESIDENTS=(('abyss_stalker',(12,2,5)),('lantern_jelly',(8,4,11)))
DIRS=((1,0),(-1,0),(0,1),(0,-1))
SWIM_DIRS=(*((x,0,z)for x,z in DIRS),(0,1,0),(0,-1,0))

def changes(name,variant):
    edits={}
    def put(x,y,z,old,new,props=None,table=None):
        p=(x,y,z)
        assert p not in edits,p
        edits[p]=(old,new,props or {},table)
    if name=='expansion_prison':
        # Two cells with open doorways along the x14 aisle. Existing chains
        # remain intact; prisoners can move into the central corridor.
        for z in (12,16):
            for x in (12,13,15,16,17):
                for y in (1,2):
                    put(x,y,z,'air','deepslate_bricks' if x in (12,17) else 'iron_bars',BARS if x in (13,15,16) else None)
        # West ramp rises to a genuine guard gallery over the cells. Each
        # step has two air cells above; lower floor still has two-high headroom.
        for i in range(3):
            put(11,i+1,i+11,'air','deepslate_brick_stairs',STAIRS)
        for x,z in product(range(11,17),range(14,17)):
            put(x,3,z,'air','deepslate_tiles')
        # Solid rail caps broken into a crenellation, without blocking the
        # approaching upper player or the side cache. Outer edges have rails.
        for x in (11,12,13,14,15,16):
            put(x,4,16,'air','iron_bars',BARS)
        for z in (14,15):put(16,4,z,'air','iron_bars',BARS)
        for x in (14,15):put(x,4,14,'air','iron_bars',BARS)
        put(11,4,15,'air','barrel',BARREL,PRISON_SUPPLY)
        # Worn archway and deliberately unlit lamps on cell rear wall; two
        # arms show different masonry, but retain identical safe route.
        for z in (12,16):
            for x in (12,) if z==16 else (12,17):
                put(x,3,z,'air','chiseled_deepslate' if variant==0 else 'cracked_deepslate_bricks') if (x,3,z) not in edits else None
        put(16,5,15,'air','chain',{'axis':'y','waterlogged':'false'})
        # Upper floor marker gives the player a visible target, leaving
        # x13 and x15 unobstructed to stand near the chest or look down cells.
        put(13,5,16,'air','ochre_froglight',{'axis':'y'})
    elif name=='expansion_sunken_palace':
        # Central reliquary bounded by submerged columns and vaulted ceiling.
        # It is distinct from the two dry bells and existing variant-one room.
        for x in (7,11):
            for z in range(9,14):
                for y in (1,2,3,4,5):
                    if z==11 and y in (2,3,4):continue # lateral swim door
                    put(x,y,z,'water','dark_prismarine' if z in (9,13) else 'prismarine_bricks')
        for z in (9,13):
            for x in range(8,11):
                for y in range(1,6):
                    if x in (9,10) and y<=4:continue # axial two-lane arch
                    put(x,y,z,'water','dark_prismarine' if y==5 else 'prismarine_bricks')
        for x,z in product(range(7,12),range(9,14)):
            put(x,6,z,'water','prismarine_bricks' if (x+z)%2 else 'dark_prismarine')
        put(9,1,12,'water','barrel',BARREL,PALACE_SUPPLY)
        for x,z in ((8,10),(10,12)):
            put(x,0,z,'prismarine_bricks','sea_lantern')
        # Actual stepped ceiling profile: outer roof loses a shallow water
        # terrace while an unbroken solid ceiling directly below seals the
        # original interior. Keep the tested front/rear faces untouched.
        for x,z in product(range(0,19),range(1,22)):
            if x in (0,18) or (2<=x<=16 and (z in (1,2,20,21) or x in (2,16))):
                put(x,11,z,'prismarine_bricks','water')
                if x not in (0,18):
                    put(x,10,z,'water','prismarine_bricks')
        # Two stylized roof ribs at different lengths; top remains within
        # the original 19×12×23 reserved native volume.
        for z in (6,15):
            for x in range(4,15):
                put(x,11,z,'prismarine_bricks','dark_prismarine' if variant==0 else 'prismarine')
    else:raise ValueError(name)
    return edits

def apply_build(name,variant,a):
    for p,(old,new,props,table) in changes(name,variant).items():
        before=a.blocks[p]
        assert before==(old,(),None),(name,variant,p,before)
        a.put(*p,new,props,{'id':nb.T('minecraft:barrel'),'LootTable':nb.T(table)} if table else None)
    if name=='expansion_sunken_palace':
        for mob,(x,y,z) in PALACE_RESIDENTS:
            a.entity('riftstrata:'+mob,(x+.5,y,z+.5),(x,y,z))
    return a

def actor(mob,p):
    x,y,z=p
    def group(fields):return (10,fields)
    return {b'pos':(9,(6,[struct.pack('>d',v) for v in (x+.5,y,z+.5)])),
            b'blockPos':(9,(3,[struct.pack('>i',v) for v in p])),
            b'nbt':group({b'id':(8,('riftstrata:'+mob).encode()),b'PersistenceRequired':(1,b'\x01')})}

def state(name,props):
    import re
    qualified=name if ':' in name else 'minecraft:'+name
    if re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9/._-]+',qualified) is None:raise ValueError(f'invalid native block ResourceLocation: {qualified!r}')
    result={b'Name':(8,qualified.encode())}
    if props:result[b'Properties']=(10,{k.encode():(8,v.encode()) for k,v in sorted(props.items())})
    return result

def overlay(raw,name,variant):
    head,doc=read_nbt(gzip.decompress(raw))
    palette=doc[b'palette'][1][1]
    blocks=doc[b'blocks'][1][1]
    by={tuple(map(int_value,row[b'pos'][1][1])):row for row in blocks}
    assert len(by)==len(blocks)
    def nbt(table):return {b'id':(8,b'minecraft:barrel'),b'LootTable':(8,table.encode())}
    statuses=[]
    for p,(old,new,props,table) in changes(name,variant).items():
        row=by[p]; current=palette[int_value(row[b'state'][1])]
        wanted=state(new,props)
        payload=(10,nbt(table)) if table else None
        if current==wanted and row.get(b'nbt')==payload:
            statuses.append(True);continue
        assert current==state(old,{}) and b'nbt' not in row,(name,variant,p,current)
        statuses.append(False)
        if wanted not in palette:palette.append(wanted)
        row[b'state']=(3,struct.pack('>i',palette.index(wanted)))
        if payload:row[b'nbt']=payload
    assert all(statuses) or not any(statuses),'partially applied coordinate contract'
    old_actors=doc[b'entities'][1][1]
    wanted=[actor(mob,p) for mob,p in (PRISON_RESIDENTS if name=='expansion_prison' else PALACE_RESIDENTS)]
    if name=='expansion_prison':
        assert old_actors in (wanted[:1],wanted),'Unknown existing prison actors'
    else:
        assert old_actors in ([],wanted),'Unknown existing palace actors'
    actor_same=old_actors==wanted
    doc[b'entities']=(9,(10,wanted))
    return raw if all(statuses) and actor_same else gzip.compress(write_nbt(head,doc),compresslevel=9,mtime=0)

def decoded(raw):
    h,d=read_nbt(gzip.decompress(raw));pal=d[b'palette'][1][1]
    import re
    for row in pal:
        name=row[b'Name'][1].decode()
        if re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9/._-]+',name) is None:raise ValueError(f'invalid native block ResourceLocation: {name!r}')
    def pos(b):return tuple(map(int_value,b[b'pos'][1][1]))
    rows={pos(row):row for row in d[b'blocks'][1][1]}
    c={p:pal[int_value(row[b'state'][1])] for p,row in rows.items()}
    kinds={p:r[b'Name'][1].decode().split(':',1)[1] for p,r in c.items()}
    nbt={p:r[b'nbt'] for p,r in rows.items() if b'nbt'in r}
    size=tuple(map(int_value,d[b'size'][1][1]))
    return size,c,kinds,nbt,d[b'entities']

def reachable(start,adj,valid):
    seen={start};q=deque(seen);assert valid(start)
    while q:
        p=q.popleft()
        for d in adj:
            n=tuple(a+b for a,b in zip(p,d))
            if n not in seen and valid(n):seen.add(n);q.append(n)
    return seen

def validate(raw,original,name,v):
    assert overlay(raw,name,v)==raw
    size,c,k,nbt,entities=decoded(raw)
    old_size,oc,ok,onbt,oe=decoded(original)
    assert size==old_size and set(c)==set(oc) and all(0<=a<b for p in c for a,b in zip(p,size))
    assert set(p for p in c if c[p]!=oc[p])==set(changes(name,v))
    assert all(nbt[p]==val for p,val in onbt.items())
    assert len(nbt)==len(onbt)+1
    wanted=[actor(mob,p)for mob,p in (PRISON_RESIDENTS if name=='expansion_prison' else PALACE_RESIDENTS)]
    assert entities==(9,(10,wanted))
    assert wanted[:len(oe[1][1])]==oe[1][1]
    if name=='expansion_prison':
        assert size==(19,10,23)
        free={'air','stone_button'}
        lower=lambda p:k.get((p[0],1,p[1])) in free and k.get((p[0],2,p[1])) in free and k.get((p[0],0,p[1])) not in (None,'air')
        seen=reachable(((9,14)[v],8),DIRS,lower)
        assert {(3,17),(4,10),(9,9),(9,21),(14,13),(14,16),(13,13),(16,14)}<=seen
        # Stair face, ascending support and sufficient overhead.
        for i in range(3):
            p=(11,i+1,i+11)
            assert c[p]==state('deepslate_brick_stairs',STAIRS)
            assert all(k[(p[0],p[1]+d,p[2])] in free for d in (1,2))
        upper=lambda p:k.get((p[0],3,p[1]))=='deepslate_tiles' and k.get((p[0],4,p[1])) in free and k.get((p[0],5,p[1])) in free
        above=reachable((11,14),DIRS,upper)
        # Chest can be reached from the ramp or the neighboring upper deck cell.
        assert k[11,4,15]=='barrel' and ((11,14) in above or (12,15) in above)
        assert all((x,z)in seen for _,(x,y,z) in PRISON_RESIDENTS)
        return {'resident_count':len(wanted),'ground_nodes':len(seen),'mezzanine_nodes':len(above),'stair_steps':3,'additional_cache':PRISON_SUPPLY}
    else:
        assert size==(19,12,23)
        valid=lambda p:k.get(p) in {'water','air','bubble_column'} and k.get((p[0],p[1]+1,p[2])) in {'water','air','bubble_column'}
        entrance=((5,13)[v],3,0)
        seen=reachable(entrance,SWIM_DIRS,valid)
        assert {(3,4,6),(14,4,13),(9,6,18),(3,1,17),(9,2,11),(9,2,12),(8,2,11),(12,2,11),(9,2,9),(9,2,13)}<=seen
        assert k[9,1,12]=='barrel'
        # Water may only move horizontally/down; no new reachable dry air.
        w={p for p,n in k.items() if n in ('water','bubble_column')}
        air={p for p,n in k.items() if n=='air'}
        q=deque(w);touch=set(w)
        while q:
            x,y,z=q.popleft()
            for p in ((x+1,y,z),(x-1,y,z),(x,y,z+1),(x,y,z-1),(x,y-1,z)):
                if p in air and p not in touch:touch.add(p);q.append(p)
        assert not air&touch
        # Native AbyssStalker openWater samples x/z +/-3, y -1/0/+5.
        # The real sea-level depth gate still applies to the tested native root.
        shark=PALACE_RESIDENTS[0][1]
        assert all(k.get((shark[0]+dx,shark[1]+dy,shark[2]+dz))=='water'
                   for dx,dy,dz in product((-3,0,3),(-1,0,5),(-3,0,3)))
        assert all(p in seen and k[p]=='water' for _,p in PALACE_RESIDENTS)
        return {'resident_count':len(wanted),'swim_nodes':len(seen),'wet_terrace_cells':sum(1 for p,x in changes(name,v).items() if x[:2]==('prismarine_bricks','water')),'dry_bells_same':True,'additional_cache':PALACE_SUPPLY}

def main():
    cli=ArgumentParser(description=__doc__)
    cli.add_argument('--apply',action='store_true')
    cli.add_argument('--directory',type=Path,default=ROOT)
    cli.add_argument('--baseline',type=Path,help='Optional immutable original artifact directory for full regression contrast')
    args=cli.parse_args();stats={}
    for n in ('expansion_prison','expansion_sunken_palace'):
        for v in (0,1):
            f=f'{n}_{v}.nbt';p=args.directory/f;raw=p.read_bytes()
            new=overlay(raw,n,v)
            if args.apply:p.write_bytes(new)
            else:assert raw==new,f
            if args.baseline:stats[f]=validate(new,(args.baseline/f).read_bytes(),n,v)
            else:stats[f]={'coordinate_contract_cells':len(changes(n,v))}
            stats[f]['sha256']=sha256(new).hexdigest()
    print(json.dumps(stats,indent=2))

if __name__=='__main__':main()
