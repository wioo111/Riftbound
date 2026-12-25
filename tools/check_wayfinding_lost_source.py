#!/usr/bin/env python3
"""Independent serialized source audit; never loads Minecraft, synthesizes a world or claims runtime pass."""
import argparse, gzip, hashlib, json, re, struct
from collections import Counter,deque
from pathlib import Path

def check(src, repo, blocked_baseline=False):
    folder=src/'src/main/resources/data/riftstrata/lost_village_production'
    manifest=json.loads((folder/'source-manifest.json').read_text())
    data=json.loads((folder/'integration.json').read_text())
    pal=(folder/'palette.txt').read_text().splitlines(); tiles={}
    for name,want in manifest['partsSHA'].items():
        raw=(folder/name).read_bytes()
        assert hashlib.sha256(raw).hexdigest()==want,name
        tile=gzip.decompress(raw); assert len(tile)==32768
        tiles[int(Path(name).name[:3])]=tile
    assert set(tiles)==set(range(81))
    def state(x,y,z):
        assert 0<=x<144 and 0<=z<144 and 0<=y<64
        return pal[struct.unpack_from('<H',tiles[x//16*9+z//16],((x%16*16+z%16)*64+y)*2)[0]]
    marker=(repo/'src/main/java/dev/riftstrata/world/longnight/LostVillageSourceMarkers.java').read_text()
    rows=[tuple(map(int,v))for v in re.findall(r'row\((\d+),(\d+),(\d+),(\d+),(\d+),(\d+)\)',marker)]
    names=['entry','west_pier','east_pier','sign','lectern','frame','cartographer_cache','grave_gate','forge_anvil','bell','forge_cage','forge_room_min','forge_room_max']
    assert len(rows)==15 and len({v[:3] for v in rows})==len(rows)
    for name,row in zip(names,rows):assert tuple(data['markers'][name])==row[3:],(name,row)
    fixed={(61,30,92):'spruce_wall_sign:facing=west',(62,30,92):'white_terracotta',(55,28,89):'lectern:facing=south',
        (58,29,87):'air',(58,29,86):'spruce_planks',(58,28,89):'chest:facing=east',
        (86,14,39):'chiseled_stone_bricks',(86,15,39):'iron_door:half=lower,facing=west,open=false',
        (86,16,39):'iron_door:half=upper,facing=west,open=false',(115,29,65):'stone',(115,30,65):'anvil',
        (70,45,39):'bell:attachment=ceiling,facing=south',(70,46,39):'spruce_log:axis=x',(108,30,66):'spawner',
        rows[-2][3:]:'mossy_cobblestone',rows[-1][3:]:'spruce_planks'}
    for pos,want in fixed.items():assert state(*pos)==want,(pos,state(*pos),want)
    for x in range(105,111):
        for z in range(63,69):
            assert state(x,29,z)=='mossy_cobblestone'
            for y in range(30,33):assert state(x,y,z)==('spawner' if(x,y,z)==(108,30,66) else 'air')
    route=[(65,z)for z in range(121,129)]+[(x,128)for x in range(66,73)]+[(72,z)for z in range(129,144)]
    floor=Counter(state(x,24,z)for x,z in route)
    assert len(route)==30 and set(floor)=={'coarse_dirt','packed_mud'}
    def travel(read):
        return all(read(x,24,z)in ('coarse_dirt','packed_mud') and read(x,25,z)=='air' and read(x,26,z)=='air' for x,z in route)
    assert travel(state) and (72,142)in route
    for x,z in route:
        for y,v in ((24,'air'),(25,'stone'),(26,'stone')):
            assert not travel(lambda a,b,c:v if(a,b,c)==(x,y,z) else state(a,b,c))
    # Actual ordinary route to the wagon. The direct south approach is blocked by a structural member.
    wagon=[(x,25,142) for x in range(72,83)]+[(82,25,z) for z in range(141,135,-1)]+[(82,26,z) for z in range(135,132,-1)]+[(81,26,133),(81,26,132)]
    road=next(v for v in data['containers'] if v['key']=='road_supply')
    assert road['table']=='riftstrata:chests/reshape/lost_village/road_supply' and tuple(road['block'])==(82,26,132)
    mats={'coarse_dirt','packed_mud','grass_block','spruce_log','spruce_planks'}
    def wagon_path(read):
        for i,(x,y,z) in enumerate(wagon):
            if read(x,y-1,z).split(':')[0] not in mats or read(x,y,z)!='air' or read(x,y+1,z)!='air':return False
            if i:
                a,b,c=wagon[i-1]
                if abs(x-a)+abs(z-c)!=1 or abs(y-b)>1 or y!=b and (read(a,b+2,c)!='air' or read(x,y+2,z)!='air'):return False
        return True
    assert len(wagon)==22 and wagon_path(state)
    assert state(81,27,134)=='spruce_log:axis=x' # actually obstructed direct south shortcut on the alternate board
    for x,y,z in wagon:
        for h,replacement in ((y-1,'air'),(y,'stone'),(y+1,'stone')):
            assert not wagon_path(lambda a,b,c:replacement if (a,b,c)==(x,h,z) else state(a,b,c))
    def usable_box(body,above):
        return body.startswith('barrel:') or body.startswith('chest:') and above=='air'
    assert not usable_box('chest:facing=east','dark_oak_log') and usable_box('barrel:facing=west','dark_oak_log')
    usable=usable_box(state(82,26,132),state(82,27,132))
    if blocked_baseline:
        assert not usable and state(82,27,132)=='dark_oak_log', 'fixture must really contain the historic blocked chest'
    else:
        assert usable, ('real roadside supply cannot open', state(82,26,132), state(82,27,132))
    for rec in data['containers']:
        x,y,z=rec['block'];typ=state(x,y,z);assert typ.startswith(('barrel:','chest:')),rec
        if not (blocked_baseline and rec['key']=='road_supply'):
            assert usable_box(typ,state(x,y+1,z)),('blocked original cache',rec['key'],typ,state(x,y+1,z))
    # Independent actual player-width ground graph: two-air standing cells only, full solid
    # dry support, at most one-block rise with old/new overhead clearance. No stairs, ladders,
    # jump across a gap, climb atop the suspicious block, fly, dig or pass a closed door.
    deposits={(70,32,17),(98,32,11)}
    records={(tuple(row['block']),row['table']) for row in data.get('archaeology',[])}
    if blocked_baseline and not records:deposits=set()
    assert records=={(p,'riftstrata:archaeology/village') for p in deposits}
    for x,y,z in deposits:
        assert state(x,y,z)=='suspicious_gravel' and state(x,y-1,z)=='mossy_cobblestone' and state(x+1,y,z)=='gravel'
    solid={'stone','andesite','dirt','coarse_dirt','grass_block','packed_mud','cobblestone','mossy_cobblestone','spruce_planks',
           'dark_oak_planks','stone_bricks','mossy_stone_bricks','chiseled_stone_bricks','white_terracotta','light_gray_terracotta'}
    def dry(q):
        x,y,z=q
        return 0<=x<144 and 0<=z<144 and 1<=y<62 and state(x,y,z)=='air' and state(x,y+1,z)=='air' and state(x,y-1,z) in solid
    start=(72,25,142);assert dry(start);work=deque([start]);walk={start:None}
    targets={(69,32,17),(70,32,18),(97,32,11),(98,32,12)} if deposits else set()
    while work:
        q=work.popleft();x,y,z=q
        for dx,dz in ((0,1),(1,0),(0,-1),(-1,0)):
            for dy in (0,1,-1):
                n=(x+dx,y+dy,z+dz)
                if n in walk or not dry(n) or dy and (state(x,y+2,z)!='air' or state(n[0],n[1]+2,n[2])!='air'):continue
                walk[n]=q;work.append(n)
    assert targets<=walk.keys(),('cannot physically walk to an excavation face',targets-walk.keys())
    deposits_walk={}
    for t in sorted(targets):
        hit=next(q for q in deposits if abs(q[0]-t[0])+abs(q[2]-t[2])==1 and q[1]==t[1])
        path=[];q=t
        while q:path.append(q);q=walk[q]
        # Resident graph route must be physically reversible and not rely on standing on the grave spoil.
        for a,b in zip(path,path[1:]):
            assert dry(a) and dry(b) and abs(a[0]-b[0])+abs(a[2]-b[2])==1 and abs(a[1]-b[1])<=1
        assert path[-1]==start and dry(t)
        deposits_walk[str(t)]={'steps':len(path)-1,'deposit':hit,'path':list(reversed(path))}
    rot=lambda x,z:(143-z,x)
    # A successful chart of this very village is NOT a new discovery. Both brush cells
    # are beyond the original 96-block horizontal exclusion radius in all four rotations.
    own_reader=(repo/'src/main/java/dev/riftstrata/world/wayfinding/WayfindingTargets.java').read_text()
    local_test=own_reader.split('static boolean modernVillageOwnDeposit(',1)[1].split('private static final List<BlockPos> MINE_RECORDS',1)[0]
    claimed={tuple(map(int,i)) for i in re.findall(r'new BlockPos\((\d+),(\d+),(\d+)\)',local_test)}
    if deposits:assert claimed==deposits
    cases=0
    for x,y,z in deposits:
        a,b=x,z;gx,gz=72,142
        for n in range(4):
            assert (a-gx)**2+(b-gz)**2>96**2
            u,v=a,b
            for _ in range((4-n)%4):u,v=rot(u,v)
            assert (u,y,v) in claimed # exact own-root hit
            # Move the *candidate native root* away; a coordinate belonging to a different
            # site's root at the same local brush offset cannot be this player's excavation.
            assert all((u+dx,y+dy,v+dz) not in claimed for dx,dy,dz in ((144,0,0),(-144,0,0),(0,0,144),(0,0,-144),(0,1,0),(0,-1,0)))
            cases+=7;a,b=rot(a,b);gx,gz=rot(gx,gz)
    cells=set(fixed)|{(x,25,z)for x,z in route}|deposits|targets
    for x,y,z in cells:
        a,b=x,z
        for _ in range(4):a,b=rot(a,b);assert 0<=a<144 and 0<=b<144
        assert (a,b)==(x,z)
    assert not any(v['type']=='riftstrata:coffin_revenant' for v in data['encounters'])
    assert any(tuple(v['block'])==(58,28,89) for v in data['containers'])
    return dict(scope='independent serialized production source; no native, client, or unassisted survival claim',
                tiles=81,originalMarkerKeys=15,physicalAnchorsWithBacking=16,entranceFloor=dict(floor),
                entranceSteps=30,blockedOrMissingStepNegatives=90,forgeRoomClearColumns=36,wagonWalk=22,wagonObstructionCases=66,wagonSourceContainer=state(82,26,132),wagonSourceAbove=state(82,27,132),wagonCanOpen=usable,
                archaeologySourceSpots=len(deposits),archaeologyOwnRootCases=cases,archaeologyBrushFaces=len(targets),strictDryReachable=len(walk),archaeologyPaths=deposits_walk,forgeNativeCage=state(108,30,66),naturalResidents=len(data['encounters']),sourceGridSHA=manifest['gridSHA'])
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('source',nargs='?',type=Path,default=Path('.'));p.add_argument('--inspect-blocked-baseline',action='store_true');args=p.parse_args()
    print(json.dumps(check(args.source,Path(__file__).resolve().parents[1],args.inspect_blocked_baseline),indent=2))
