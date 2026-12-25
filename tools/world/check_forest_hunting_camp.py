"""Independent readback of actual authored NBT, path and support graph.
No generated-world, game client or natural encounter acceptance claim.
"""
from collections import deque,Counter
from pathlib import Path
import gzip,hashlib,json,itertools
from check_district_residents import nbt_lite,need,rotate

ROOT=Path(__file__).resolve().parents[2]/'src/main/resources/data/riftstrata'
ASSET=ROOT/'structures/long_night/forest_hunting_camp.nbt'
SIZE=(21,10,23)
FLOOR={'coarse_dirt','gravel','podzol','mossy_cobblestone','cobblestone','spruce_planks'}

def read(asset=ASSET):
    raw=asset.read_bytes();t=nbt_lite(gzip.decompress(raw));need(tuple(t['size'])==SIZE,'actual native source dimensions')
    need(t['entities']==[],'forest ambience only existing natural entities; no fixed extra births')
    g={};pal=t['palette']
    for e in t['blocks']:
        pos=tuple(e['pos']);need(pos not in g and all(0<=n<s for n,s in zip(pos,SIZE)),('native source cell',pos))
        s=pal[e['state']];g[pos]=(s['Name'].split(':',1)[1],s.get('Properties',{}),e.get('nbt'))
    return hashlib.sha256(raw).hexdigest(),g

def neighbors(q):
    if len(q)==3:
        x,y,z=q;return ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1))
    x,z=q;return ((x+1,z),(x-1,z),(x,z+1),(x,z-1))

def component(area,origins):
    seen=set(origins);todo=deque(origins)
    while todo:
        for q in neighbors(todo.popleft()):
            if q in area and q not in seen:seen.add(q);todo.append(q)
    return seen

def path(area,a,b):
    need(a in area and b in area,('real stable two-high endpoint',a,b));todo=deque([a]);prev={a:None}
    while todo:
        p=todo.popleft()
        if p==b:
            route=[]
            while p!=None:route.append(p);p=prev[p]
            return route[::-1]
        for q in neighbors(p):
            if q in area and q not in prev:prev[q]=p;todo.append(q)
    raise AssertionError(('disconnected source path',a,b))

def audit(root=ROOT):
    digest,g=read(root/'structures/long_night/forest_hunting_camp.nbt')
    block=lambda q:g.get(q,('unknown',{},None))[0]
    nbt={q:r[2] for q,r in g.items() if r[2] is not None}
    need(nbt=={(4,2,16):{'id':'minecraft:chest','LootTable':'riftstrata:chests/wilderness/hunter'},(15,2,7):{'id':'minecraft:campfire'}},'the two true block entities and exactly one original loot table')
    need(block((4,3,16))=='air' and g[(4,2,16)][1]['facing']=='east','actual opened lid and reachable front')
    need(g[(15,2,7)][1]=={'facing':'north','lit':'false','signal_fire':'false','waterlogged':'false'},'real extinguished vanilla hearth')
    need(all(block((x,1,10)) in FLOOR for x in (17,18)),'both bones on actual authored ground')
    occupied={q for q,r in g.items()if r[0]!='air'};base={q for q in occupied if q[1]<=1}
    supported=component(occupied,base)
    need(supported==occupied,('unrooted typed component',occupied-supported))
    walk={(x,z)for (x,y,z),r in g.items()if y==1 and r[0] in FLOOR and block((x,2,z))==block((x,3,z))=='air'}
    N,S,H,F=(10,0),(10,22),(5,16),(14,7)
    # Both routes are true grid floors, using no slab collision or diagonal
    # corner cutting. Remove the north and east cabin openings separately.
    northDoor={(5,10),(6,10)};eastDoor={(9,z)for z in range(12,16)}
    cases=[('north_south',walk,N,S),('north_cache',walk,N,H),('south_cache',walk,S,H),
           ('north_fire',walk,N,F),('south_fire',walk,S,F),('cache_when_east_blocked',walk-eastDoor,N,H),
           ('cache_when_north_blocked',walk-northDoor,S,H),('east_cabin_door',walk,(10,13),H),
           ('north_cabin_door',walk,(5,9),H)]
    routes={name:path(area,a,b)for name,area,a,b in cases}
    for z in (0,22):need(all((x,z)in walk for x in (9,10,11)),('native 3-wide exact mouth',z))
    for turn in range(4):
        transformed={rotate(*q,turn)for q in walk};need(len(transformed)==len(walk) and len(path(transformed,rotate(*N,turn),rotate(*S,turn)))==len(routes['north_south']),('native 4 rotation route',turn))
    site=json.loads((root/'worldgen/structure/long_night/forest_hunting_camp.json').read_text());pool=json.loads((root/'worldgen/template_pool/long_night/forest_hunting_camp.json').read_text());key='riftstrata:long_night/forest_hunting_camp'
    need(site['type']=='riftstrata:adaptive_stock_surface' and site['family']=='forest_hunting_camp' and site['start_pool']==pool['name']==key and site['spawn_overrides']=={},'native structure and exact authored pool family')
    need(pool['elements']==[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':key,'processors':'minecraft:empty','projection':'rigid'}}],'native exact template no extra processors')
    sg=json.loads((root/'worldgen/structure_set/forest_hunting_camps.json').read_text());need(sg['structures']==[{'structure':key,'weight':1}] and sg['placement']=={'type':'minecraft:random_spread','salt':137571963,'spacing':34,'separation':14},'native natural set bounded frequency')
    for p in (root/'worldgen/structure_set').rglob('*.json'):
        if p.stem!='forest_hunting_camps':need(json.loads(p.read_text()).get('placement',{}).get('salt')!=137571963,('salt collision',p.name))
    b=json.loads((root/'tags/worldgen/biome/has_structure/long_night/forest_hunting_camp.json').read_text());need(len(set(b['values']))==7 and all('forest' in n or 'taiga' in n for n in b['values']),'bounded original forest and taiga habitats')
    loot=json.loads((root/'loot_tables/chests/wilderness/hunter.json').read_text());names={e.get('name')for p in loot['pools']for e in p['entries']};need({'riftstrata:chests/wild_badlands/hunter','riftstrata:hunter_finger','riftstrata:pale_hunter_bow'}<=names,'keeps actual established reward pool')
    return {'scope':'source-only exact native authored blocks, conservative feet/head/support connectivity; no generated-world or player claim','sourceSHA':digest,'size':list(SIZE),'typedRows':len(g),'materialCells':len(occupied),'bearingConnected':len(supported),'actualStockEntities':{str(q):e for q,e in nbt.items()},'residentCount':0,'twoHighWalkCells':len(walk),'nativeForestBiomes':b['values'],'fourRigidRotations':4,'nativeSpacingChunks':34,'nativeSeparationChunks':14,'nativeSalt':137571963,'routes':{name:len(r)-1 for name,r in routes.items()},'positiveSourceMaterials':dict(Counter(r[0]for r in g.values()))},g,walk,routes

if __name__=='__main__':print(json.dumps(audit()[0],indent=2))
