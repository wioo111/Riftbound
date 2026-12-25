#!/usr/bin/env python3
"""Independent serialized source audit; never loads Minecraft, synthesizes a world or claims runtime pass."""
import argparse, gzip, hashlib, json, re, struct
from collections import Counter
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
    rot=lambda x,z:(143-z,x)
    cells=set(fixed)|{(x,25,z)for x,z in route}
    for x,y,z in cells:
        a,b=x,z
        for _ in range(4):a,b=rot(a,b);assert 0<=a<144 and 0<=b<144
        assert (a,b)==(x,z)
    assert not any(v['type']=='riftstrata:coffin_revenant' for v in data['encounters'])
    assert any(tuple(v['block'])==(58,28,89) for v in data['containers'])
    return dict(scope='independent serialized production source; no native, client, or unassisted survival claim',
                tiles=81,originalMarkerKeys=15,physicalAnchorsWithBacking=16,entranceFloor=dict(floor),
                entranceSteps=30,blockedOrMissingStepNegatives=90,forgeRoomClearColumns=36,wagonWalk=22,wagonObstructionCases=66,wagonSourceContainer=state(82,26,132),wagonSourceAbove=state(82,27,132),wagonCanOpen=usable,
                forgeNativeCage=state(108,30,66),naturalResidents=len(data['encounters']),sourceGridSHA=manifest['gridSHA'])
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('source',nargs='?',type=Path,default=Path('.'));p.add_argument('--inspect-blocked-baseline',action='store_true');args=p.parse_args()
    print(json.dumps(check(args.source,Path(__file__).resolve().parents[1],args.inspect_blocked_baseline),indent=2))
