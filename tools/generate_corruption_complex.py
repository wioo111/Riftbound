#!/usr/bin/env python3
"""Organic, four-level purple-rift district around the exact old native core.
New aliases only. Preserve the original core, block entities and assets; the
two previously approved ladder top pads are materialized into the new source.
This is a source-only authored layout, not a natural world/gameplay result.
"""
from collections import deque
from itertools import product
from pathlib import Path
import argparse,gzip,json,math,struct,hashlib,re
from crafts_stonework_veins import read_nbt,write_nbt,int_value
from rework_dungeon_spaces import state,actor,decoded
R=Path(__file__).resolve().parents[1]
D=R/'src/main/resources/data/riftstrata'
BASE=D/'structures/world/corruption'
SIZE=(121,45,121);OFFSET=(45,8,48);DIR=((1,0),(-1,0),(0,1),(0,-1))
LEVELS=(33,25,17,9)
LOOT={'refuge':(56,34,15),'mineshaft':(15,26,64),'archive':(105,26,64),'nursery':(60,18,108),'abandoned_works':(33,26,25),'old_ward':(86,26,19),'root_gallery':(34,18,86),'cistern':(88,18,86)}
BIRTHS=(('crag_burrower',(19,26,57)),('crag_burrower',(23,26,66)),('corrosion_wing',(100,27,53)),('crag_burrower',(56,18,102)),('corrosion_wing',(64,19,99)),('crag_burrower',(37,26,18)),('corrosion_wing',(80,27,28)),('crag_burrower',(33,18,79)),('corrosion_wing',(90,19,80)))
def rawpos(p):return (9,(3,[struct.pack('>i',v) for v in p]))
def kind(row,palette):
    name=palette[int_value(row[b'state'][1])][b'Name'][1].decode()
    if re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9/._-]+',name) is None:raise ValueError(f'invalid native block ResourceLocation: {name!r}')
    return name.split(':',1)[1]
def boxmask(cx,cz,rx,rz,phase):
    # Broad asymmetric organic profile: each contour derives from a coherent
    # lobe radius and directional deformation, not randomized missing blocks.
    out=set()
    for x in range(cx-rx,cx+rx+1):
        for z in range(cz-rz,cz+rz+1):
            dx=x-cx;dz=z-cz
            wobble=((dx//4+dz//5+phase)%5-2)*rx*rz//15
            if dx*dx*rz*rz+dz*dz*rx*rx<=rx*rx*rz*rz+wobble*rx*rz:
                out.add((x,z))
    return out
def template(raw,variant):
    head,doc=read_nbt(gzip.decompress(raw));pal=doc[b'palette'][1][1];rows=doc[b'blocks'][1][1]
    assert tuple(map(int_value,doc[b'size'][1][1]))==(31,28,25)
    assert not doc[b'entities'][1][1]
    old={}
    for row in rows:
        original=tuple(map(int_value,row[b'pos'][1][1]));p=tuple(a+b for a,b in zip(original,OFFSET))
        row[b'pos']=rawpos(p);old[p]=row
    rows.clear()
    new={};replaced=set();walk={}
    def put(p,n,props=None,be=None,pad=False):
        assert all(0<=a<b for a,b in zip(p,SIZE)),p
        if p in old:
            if not pad:return
            before=kind(old[p],pal)
            assert before in ('air','cave_air') or before==n,('pad hits original solid',p,before,n)
            if before==n:return
            assert b'nbt' not in old[p],p
            replaced.add(p)
        new[p]=(state(n,props or {}),be)
    def grade(x,z,y,material='cobbled_deepslate',roof=True,stair=None,pad=False):
        props={'facing':stair,'half':'bottom','shape':'straight','waterlogged':'false'} if stair else {}
        put((x,y,z),material,props,pad=pad)
        if not pad:put((x,y-1,z),'tuff')
        for h in (1,2,3):put((x,y+h,z),'air',pad=pad)
        if roof and not pad:put((x,y+4,z),'deepslate')
        walk[x,z]=y
    # The two originally accepted 3-wide ladder-top extensions, preserving all
    # original non-air and all BlockEntity payloads. The old asset stays byte-identical.
    for hx,hz,dx in ((10,7,1),(20,16,-1)):
        for n in range(1,32):
            x=hx+n*dx
            if not 0<=x<31:break
            for side in (-1,0,1):
                grade(x+OFFSET[0],hz+side+OFFSET[2],33,roof=False,pad=True)
    def cavern(cx,cz,y,rx,rz,phase,maxh,ground,shell):
        pts=boxmask(cx,cz,rx,rz,phase)
        height={(x,z):3+int(max(0,1-((x-cx)**2*rz*rz+(z-cz)**2*rx*rx)/(rx*rx*rz*rz))*maxh) for x,z in pts}
        for x,z in pts:
            dx=x-cx;dz=z-cz
            edge=any((x+a,z+b)not in pts for a,b in DIR)
            h=height[x,z]
            put((x,y-1,z),'tuff');put((x,y,z),ground)
            for k in range(1,h+1):put((x,y+k,z),shell if edge or k==h else 'air')
            # A few exposed bands track the contour of the existing shell,
            # giving the growing tissue an underlying attachment.
            if edge and (x*7+z*11+phase)%11<3:
                for k in range(1,min(h,3)+1):put((x,y+k,z),'crying_obsidian' if k==2 else 'polished_deepslate')
            if not edge:walk[x,z]=y
        # The actual stepped dome layers connect through full side shoulders.
        # Keep at least three blocks from floor to the first shell block.
        # Borders of the later exact three-wide route remain cut and supported.
        for x,z in pts:
            h=height[x,z]
            nearby=[height[x+a,z+b] for a,b in DIR if (x+a,z+b) in height]
            if nearby:
                for k in range(max(3,min(nearby)),h):put((x,y+k,z),shell)
        return pts
    north=cavern(60,18,33,16,13,variant,8,'deepslate_bricks','tuff')
    west=cavern(18,60,25,14,16,2+variant,8,'cobbled_deepslate','riftstrata:corruption_rock')
    east=cavern(101,59,25,14,15,4+variant,7,'polished_deepslate','deepslate')
    south=cavern(60,102,17,15,14,6+variant,10,'riftstrata:corruption_rock','blackstone')
    works=cavern(36,22,25,10,8,8+variant,5,'cobbled_deepslate','tuff')
    ward=cavern(84,22,25,8,12,11+variant,7,'deepslate_bricks','deepslate_tiles')
    root_gallery=cavern(34,83,17,11,8,13+variant,8,'riftstrata:corruption_rock','polished_blackstone')
    cistern=cavern(86,83,17,8,12,16+variant,9,'polished_deepslate','blackstone')

    # A broken ancestral entry chapel retains a broad axial nave and irregular
    # tall ribs. The red-purple parasite is concentrated at joints, not random.
    for x in (48,72):
        for z in (11,19,26):
            for k in range(1,6):put((x,33+k,z),'deepslate_tiles' if k<=3 else 'cracked_deepslate_bricks')
            put((x,39,z),'chiseled_deepslate')
    for x in range(49,72):
        if abs(x-60)>3:
            put((x,40,11),'deepslate_bricks')
            put((x,39,11),'blackstone')
    for x,z in ((50,22),(70,23),(52,12),(67,12)):
        put((x,34,z),'polished_deepslate');put((x,35,z),'purple_stained_glass')
    # The west lobe has mineral growth through a cracked ancient mine wall,
    # deliberately asymmetrical ribs and clear alternate foot routes.
    for x,z in ((7,53),(9,65),(12,71),(23,48),(27,66),(24,72)):
        for h in range(1,5):put((x,25+h,z),'polished_basalt',{'axis':'y'})
        put((x,30,z),'amethyst_block')
        if x<18:put((x+1,28,z),'crying_obsidian')
    # East archive retains worn beams and relic niches; its plan is not a
    # mirrored cavern copy. Actual ledges, old stairs and material crates.
    for x in (92,110):
        for z in (50,56,65):
            for h in range(1,5):put((x,25+h,z),'stripped_dark_oak_log',{'axis':'y'})
            put((x,30,z),'chiseled_deepslate')
    for x in (96,98,104,106):
        put((x,26,70),'cracked_deepslate_bricks')
        put((x,27,70),'amethyst_block')
    # Deep nursery ribs converge on a higher, clearly visible organic heart
    # while leaving a two-sided ring for actual retreat and tactical movement.
    for x,z in ((48,98),(50,108),(54,114),(70,98),(68,108),(64,114)):
        for h in range(1,6):put((x,17+h,z),'riftstrata:corruption_rock')
        put((x,23,z),'crying_obsidian');put((x,24,z),'polished_basalt',{'axis':'y'})
    for x,z in product(range(57,64),range(96,99)):
        put((x,18,z),'blackstone')
    for x,z in product(range(59,62),range(96,98)):
        put((x,19,z),'amethyst_block')
    # A compact broken works gallery exposes the old mineral handling line.
    # Timber rows stop exactly at a fractured support instead of random holes.
    for z in (17,21,27):
        for x in (29,43):
            for y in range(26,29):put((x,y,z),'stripped_spruce_log',{'axis':'y'})
            if z!=21:put((x,29,z),'spruce_planks')
    for z in range(18,26):put((29,26,z),'rail',{'shape':'north_south','waterlogged':'false'})
    for x,z in ((32,18),(40,25),(42,22)):put((x,26,z),'raw_iron_block')
    # Eastern quarantine ward: cracked masonry screen and two alcoves,
    # visible breach with corruption intruding along the old column joints.
    for x in (78,90):
        for z in (15,23,30):
            for y in range(26,30):put((x,y,z),'cracked_deepslate_bricks')
            put((x,30,z),'crying_obsidian')
    for z in (18,19,20):
        put((92,26,z),'polished_deepslate');put((92,27,z),'chiseled_deepslate')
    # Root gallery crawls over the collapsed original mine; side route still dry.
    for x,z in ((27,78),(27,87),(40,77),(41,85)):
        for h in range(1,5):put((x,17+h,z),'riftstrata:corruption_rock')
        put((x,22,z),'amethyst_block')
    # The cistern's real water pocket sits behind a raised blackstone curb,
    # not across the mandatory dry return path.
    for x in (79,84):
        for z in range(75,82):put((x,18,z),'polished_blackstone_bricks')
    for z in (75,81):
        for x in range(79,85):put((x,18,z),'polished_blackstone_bricks')
    for x in range(80,84):
        for z in range(76,81):put((x,18,z),'water',{'level':'0'})
    for x,z in ((90,75),(91,83),(90,91)):
        for h in range(1,5):put((x,17+h,z),'polished_basalt',{'axis':'y'})
    # Corridors are 3-wide clear lanes, with attached shell only on the sides
    # and one block graded rises. The topology is a true loop, not disconnected rooms.
    def tube(a,b):
        x,z,y=a;X,Z,Y=b;dx=0 if X==x else (1 if X>x else -1);dz=0 if Z==z else (1 if Z>z else -1)
        assert (dx==0)!=(dz==0);steps=abs(X-x)+abs(Z-z);assert steps>=abs(Y-y)
        for i in range(steps+1):
            gx=x+dx*i;gz=z+dz*i;gy=y+(1 if Y>=y else -1)*min(abs(Y-y),i)
            changing=i>0 and i<=abs(Y-y);face=None
            if changing:
                # Stair ascends toward its facing; reverse for descending.
                ix,iz=(dx,dz)if Y>y else(-dx,-dz)
                face={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[(ix,iz)]
            for side in (-1,0,1):
                px=gx-dz*side;pz=gz+dx*side
                grade(px,pz,gy,'deepslate_brick_stairs'if face else 'cobbled_deepslate',roof=True,stair=face)
            # Low broken support bays and directional lamps extend from the
            # same roof on an actual side; never intersect the walkable throat.
            if i%7==3:
                side=2;x2=gx-dz*side;z2=gz+dx*side
                if 0<=x2<121 and 0<=z2<121:
                    put((x2,gy,z2),'polished_deepslate');put((x2,gy+1,z2),'soul_lantern',{'hanging':'false','waterlogged':'false'})
    # Top ring/reliable entrances; old pad links emerge on the east and west
    # boundaries of the old native core at their exact original elevation.
    tube((60,0,33),(60,42,33));tube((60,42,33),(36,42,33));tube((60,42,33),(84,42,33))
    tube((0,42,33),(36,42,33));tube((84,42,33),(120,42,33))
    tube((36,42,33),(36,64,33));tube((36,64,33),(44,64,33))
    tube((84,42,33),(84,55,33));tube((76,55,33),(84,55,33))
    tube((36,64,33),(18,64,25));tube((84,55,33),(101,55,25))
    tube((18,64,25),(18,102,17));tube((18,102,17),(60,102,17))
    tube((101,55,25),(101,102,17));tube((101,102,17),(60,102,17))
    # Two middle pockets are actual alternate descent paths, not dead-end
    # galleries. The lower two pockets create a second shorter ring and
    # three ways through the nursery approach.
    tube((36,42,33),(36,22,25));tube((36,22,25),(18,22,25));tube((18,22,25),(18,64,25))
    tube((84,42,33),(84,22,25));tube((84,22,25),(101,22,25));tube((101,22,25),(101,55,25))
    tube((18,83,17),(34,83,17));tube((34,83,17),(34,90,17));tube((34,90,17),(60,90,17))
    tube((101,83,17),(86,83,17));tube((86,83,17),(86,90,17));tube((86,90,17),(60,90,17));tube((60,90,17),(60,102,17))
    # Explicitly clear the previously omitted ladder-head air so native terrain
    # cannot seal either preserved shaft. Do not replace archived source solids.
    for hx,hz in ((55,55),(65,64)):
        for y in (34,35):put((hx,y,hz),'air',pad=True)
    # Different uses are physically legible at player height. Every piece
    # must sit on an existing exact solid floor and occupy air with no old
    # cell or known route/caches/actor anchor replaced. Shape differences,
    # not a common prefab, give each former room its own story.
    reserved={p for p in LOOT.values()} | {p for _,p in BIRTHS}
    def furnishing(x,y,z,name,props=None,height=1):
        # y is actual feet height; no independent workbench system is added.
        for dy in range(height):
            p=(x,y+dy,z)
            if p in old or any(abs(p[0]-q[0])<=2 and abs(p[2]-q[2])<=2 and abs(p[1]-q[1])<=2 for q in reserved):return False
            if p not in new or new[p][0][b'Name'][1]!=b'minecraft:air':return False
        below=new.get((x,y-1,z))
        if below is None or below[0][b'Name'][1] in (b'minecraft:air',b'minecraft:water',b'minecraft:soul_lantern'):return False
        for dy in range(height):put((x,y+dy,z),name,props)
        return True
    # North chapel: broken benches face the single lowered stone altar,
    # with asymmetrical side rubble and a lost congregation rather than pillars alone.
    for z in (13,19,25):
        for x in (*range(51,55),*range(66,70)):
            furnishing(x,34,z,'dark_oak_stairs',{'facing':'north','half':'bottom','shape':'straight','waterlogged':'false'})
    for x in (58,59,61,62):furnishing(x,34,10,'chiseled_deepslate')
    # Archive: reading tables, low stone desks and genuine book stacks in two
    # blind alcoves, not another duplicate circular combat room.
    for z in range(48,55):
        for x in (94,109):furnishing(x,26,z,'bookshelf',height=2)
    for x in (96,104,106):furnishing(x,26,60,'lectern',{'facing':'north','has_book':'false','powered':'false'})
    for x,z in ((98,62),(104,62),(109,68)):furnishing(x,26,z,'polished_deepslate_slab',{'type':'bottom','waterlogged':'false'})
    # Timber works: actual repair stations and sorting foot space with the
    # rail leading past them; ore and damaged equipment read as useful history.
    for x,z,name,props in ((40,18,'anvil',{'facing':'north'}),(39,23,'stonecutter',{'facing':'west'}),(41,20,'crafting_table',{}),(31,19,'raw_iron_block',{}),(41,25,'raw_copper_block',{})):
        furnishing(x,26,z,name,props)
    # Ward beds became improvised quarantine pallets. Use visible wool and
    # stone thresholds rather than inaccessible/interactable false bed halves.
    for x,z in ((79,18),(89,18),(79,26),(89,26)):
        for dz in (0,1):furnishing(x,26,z+dz,'white_wool')
        furnishing(x,26,z+2,'spruce_slab',{'type':'bottom','waterlogged':'false'})
    # Cistern plumbing grows from the edge of the known enclosed water pocket;
    # the mandatory return path remains clear. The lower gallery has real
    # excavation faces and fragments of timber support.
    for x,z in ((77,75),(77,78),(85,75),(85,80)):
        furnishing(x,18,z,'oxidized_cut_copper',height=2)
    for x,z in ((27,80),(40,84),(32,78),(39,88)):
        furnishing(x,18,z,'raw_iron_block')
    # Preserve functional loot and rewards, off the main route where the
    # player can stand and open. Native vanilla barrel NBT with real table.
    for name,p in LOOT.items():
        loot=(10,{b'id':(8,b'minecraft:barrel'),b'LootTable':(8,('riftstrata:chests/production/corruption/'+name).encode())})
        put(p,'barrel',{'facing':'up','open':'false'},loot)
    rows.extend(row for p,row in old.items()if p not in replaced)
    for p,(b,be) in sorted(new.items(),key=lambda row:(row[0][1],row[0][0],row[0][2])):
        if b not in pal:pal.append(b)
        row={b'pos':rawpos(p),b'state':(3,struct.pack('>i',pal.index(b)))}
        if be:row[b'nbt']=be
        rows.append(row)
    doc[b'size']=rawpos(SIZE)
    doc[b'entities']=(9,(10,[actor(m,p)for m,p in BIRTHS]))
    return gzip.compress(write_nbt(head,doc),9,mtime=0),replaced
def validate(raw,old,replaced):
    size,s,kinds,be,entities=decoded(raw);o,os,ok,ob,oe=decoded(old);assert size==SIZE
    for p,b in os.items():
        q=tuple(a+c for a,c in zip(p,OFFSET))
        if q in replaced:assert ok[p] in ('air','cave_air')
        else:assert s[q]==b,(p,q)
    assert all(be[tuple(a+c for a,c in zip(p,OFFSET))]==v for p,v in ob.items())
    assert len(entities[1][1])==len(BIRTHS)
    full={'tuff','cobbled_deepslate','deepslate_bricks','polished_deepslate','deepslate_tiles','blackstone','corruption_rock','riftstrata:corruption_rock','deepslate_brick_stairs','deepslate'}
    def free(p):return kinds.get(p)in ('air','cave_air','ladder')
    def stand(p):
        x,y,z=p
        return 0<=x<121 and 0<=z<121 and 1<=y<44 and free(p) and free((x,y+1,z)) and kinds.get((x,y-1,z))in full
    start=(60,34,0);assert stand(start);seen={start};todo=deque(seen)
    while todo:
        x,y,z=todo.popleft()
        for dx,dz in DIR:
            for dy in (0,1,-1):
                p=x+dx,y+dy,z+dz
                if p not in seen and stand(p):seen.add(p);todo.append(p)
    for p in [(0,34,42),(120,34,42),(18,26,64),(101,26,55),(60,18,102)]:
        assert p in seen,p
    for key,(x,y,z)in LOOT.items():
        assert kinds.get((x,y,z))=='barrel'
        assert any((x+dx,y,z+dz)in seen for dx,dz in DIR),(key,(x,y,z))
    for name,p in BIRTHS:
        assert free(p) and free((p[0],p[1]+1,p[2])),(name,p)
    solid=[p for p,k in kinds.items() if k not in ('air','cave_air')]
    dims=[max(p[i]for p in solid)-min(p[i]for p in solid)+1 for i in range(3)]
    assert dims[0]>=100 and dims[2]>=100 and len(seen)>1200 and {18,26,34}.issubset({p[1]for p in seen})
    return {'size':list(size),'occupiedExtent':dims,'originalRows':len(os),'originalNonAirPreserved':sum(k not in ('air','cave_air')for k in ok.values()),'exactApprovedPadAirOverlays':len(replaced),'typedRows':len(kinds),'reachableFeet':len(seen),'originalCaches':len(ob),'newCaches':len(LOOT),'authoredResidents':len(BIRTHS)}
def pool(items):
    return {'type':'minecraft:chest','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':name,**({'functions':[{'function':'minecraft:set_count','count':count}]}if count>1 else {})}]}for name,count in items]}
TABLES={'refuge':pool([('minecraft:torch',10),('minecraft:bread',4),('riftstrata:holy_salt_bottle',1)]),
 'mineshaft':pool([('minecraft:iron_ingot',4),('riftstrata:rusted_iron_parts',3),('minecraft:coal',5)]),
 'archive':pool([('minecraft:amethyst_shard',5),('minecraft:book',2),('riftstrata:mana_crystal',1)]),
 'nursery':pool([('riftstrata:life_crystal',1),('riftstrata:silverlight_arrow',6),('minecraft:gold_ingot',3)]),
 'abandoned_works':pool([('minecraft:iron_ingot',3),('riftstrata:scrap_copper_parts',3)]),
 'old_ward':pool([('minecraft:golden_apple',1),('riftstrata:holy_salt_bottle',2)]),
 'root_gallery':pool([('minecraft:amethyst_shard',5),('minecraft:torch',6)]),
 'cistern':pool([('riftstrata:mana_crystal',1),('minecraft:bread',3)])}
def main():
    a=argparse.ArgumentParser();a.add_argument('--write',action='store_true');args=a.parse_args()
    outputs={};reports=[]
    for i in range(2):
        old=(BASE/f'rift_{i}.nbt').read_bytes();raw,over=template(old,i);rep=validate(raw,old,over)
        name=f'rift_complex_{i}.nbt';rep.update({'asset':name,'sourceSHA256':hashlib.sha256(old).hexdigest(),'assetSHA256':hashlib.sha256(raw).hexdigest()})
        reports.append(rep);outputs[BASE/name]=raw
    for name,value in TABLES.items():outputs[D/'loot_tables/chests/production/corruption'/f'{name}.json']=(json.dumps(value,indent=2)+'\n').encode()
    outputs[R/'docs/world/reshape/corruption-complex-source.json']=(json.dumps({'status':'source only; no native generation, art client or survival verification','variants':reports},indent=2)+'\n').encode()
    for path,raw in outputs.items():
        if args.write:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(raw)
        else:assert path.read_bytes()==raw,path
    print(json.dumps(reports,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
