"""Recovery sea-city source: stock roots are immutable; new districts have explicit wet ports."""
import gzip,sys
from collections import deque
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import abyss
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import replace,put_state,number
R=abyss.ROOT/'structures/abyss'
W='water'; P='prismarine_bricks'; D='dark_prismarine'; L='sea_lantern'; S='shroomlight'
PORTS=((5,5),(19,5),(5,19),(19,19))
NAMES=('archive','market','foundry','ossuary','relay')
def build(size):
    abyss.SIZE=size
    return abyss.Build(localized_signs=True)
def write(b,name): b.write('district/'+name)
def bell(b,x,z,kind):
    for xx in range(x-3,x+4):
      for zz in range(z-3,z+4):
       for y in range(2,8):
        edge=abs(xx-x)==3 or abs(zz-z)==3
        m=P if edge or y in (2,7) else W if y==3 else 'air'
        if edge and y in (4,5) and (xx==x or zz==z):m='glass'
        b.put(xx,y,zz,m)
    for xx in range(x-1,x+2):
      for zz in range(z-1,z+2): b.put(xx,2,zz,W)
    for xx in range(x-2,x+3):b.put(xx,3,z+2,D)
    b.chest(x,4,z+2,kind)
    b.put(x-2,4,z+2,L);b.put(x+2,4,z+2,S)
def body(i):
    b=build((25,27,25)); name=NAMES[i]
    for x in range(25):
      for z in range(25):
        main=abs(x-12)<=2 or abs(z-12)<=2
        spoke=any((abs(x-a)<=2 and min(c,12)<=z<=max(c,12)) or (abs(z-c)<=2 and min(a,12)<=x<=max(a,12)) for a,c in PORTS)
        if main or spoke:
          b.put(x,0,z,D);b.put(x,1,z,P if (x+z)%5 else L)
          b.fill(x,x,2,6,z,z,W)
    for a,c in PORTS:
      for x in range(a-2,a+3):
       for z in range(c-2,c+3):
        for y in range(2,11):
         rim=max(abs(x-a),abs(z-c))==2
         b.put(x,y,z,P if (rim and y>=6) or ((x,z)==(a,c) and y==10) else W)
    if i==0:
      for x in range(7,18):
       for z in (21,22,23):
        if abs(x-12)<=2:continue
        b.put(x,1,z,D)
        for y in range(2,5+int(z==23)):b.put(x,y,z,'bookshelf' if y%2 else P)
      for x in (7,17):
       for y in range(2,9):b.put(x,y,21,D)
      for x in range(7,18):b.put(x,8,21,P if x%2 else L)
    elif i==1:
      for x in (2,22):
       for z in (9,15):
        for y in range(2,7):b.put(x,y,z,'stripped_dark_oak_log',axis='y')
      for x in (1,2,3,21,22,23):
       for z in (8,9,15,16):b.put(x,7,z,'dark_oak_planks' if x%2 else D)
      for x,z in ((2,10),(22,14)):b.put(x,3,z,L)
    elif i==2:
      for x,z,h in ((2,9,12),(3,15,8),(21,9,10),(22,15,14)):
       for y in range(1,h):b.put(x,y,z,'polished_basalt',axis='y')
       b.put(x,h,z,L);b.put(x,1,z+1,'blackstone')
      for z in (8,16):
       for x in range(7,18):
        if abs(x-12)>2:b.put(x,7,z,'polished_blackstone_bricks')
    elif i==3:
      for z in (8,16):
       for x in (7,9,15,17):
        h=5 if x in (7,17) else 9
        for y in range(2,h):b.put(x,y,z,'bone_block',axis='y')
       for x in range(9,16):b.put(x,9,z,'bone_block',axis='x')
      for x,z in ((2,9),(22,15)):b.put(x,2,z,'chiseled_stone_bricks');b.put(x,3,z,L)
    else:
      for x in range(7,18):
       for z in range(7,18):
        if max(abs(x-12),abs(z-12))==5 and abs(x-12)>2 and abs(z-12)>2:
         b.put(x,8,z,P if (x+z)%2 else L)
      for x,z in ((7,7),(17,7),(7,17),(17,17)):
       for y in range(2,8):b.put(x,y,z,D)
    for x,z,kind in ((5,12,'supply'),(19,12,'wreck' if i in (0,3) else 'thermal' if i==2 else 'city_v013')):
      bell(b,x,z,kind)
      for xx in range(x-1,x+2):
       for zz in range(z-1,z+2):b.put(xx,1,zz,W)
      for xx in (x-3,x+3):
       for yy in (2,3):
        for zz in range(z-1,z+2):b.put(xx,yy,zz,W)
    # Every lower mouth has exact wet clearance; the root tower only on the first body.
    if i==0:
      for x in range(10,15):
       for z in range(0,5):
        for y in range(2,27):
         wall=x in (10,14) or z in (0,4)
         if z==0 and 24<=y<=26 and 11<=x<=13:wall=False
         if z in (0,4) and 2<=y<=4 and 11<=x<=13:wall=False
         b.put(x,y,z,P if wall else W)
    # Retained authored bed and navigable volume follow each district's distinct profile.
    # Never replace a prior route, facade, source chest, refuge or upward port.
    for x in range(25):
      for z in range(25):
       dx,dz=abs(x-12),abs(z-12)
       if i==0: inside=dx<=11 and dz<=11 and dx+dz<=19; ceiling=16-((dx+dz)//6)
       elif i==1:inside=dx*dx+dz*dz<=145 or dz<=4;ceiling=13+int(dx>=7)*4
       elif i==2:inside=dx<=10 and dz<=12 and dx+dz<=20;ceiling=18+int(dx>6)*4
       elif i==3:inside=dx+dz<=18;ceiling=21-max(dx,dz)//2
       else:inside=dx*dx+dz*dz<=145;ceiling=20-(dx*dx+dz*dz)//25
       if not inside:continue
       # Actual masonry terrace beneath the specific authored volume. No foundation blanket outside it.
       if (x,0,z) not in b.blocks:b.put(x,0,z,D)
       if (x,1,z) not in b.blocks:b.put(x,1,z,P if (x+2*z)%6 else L)
       # The 20 shaft cells have their own independent typed ownership above y10.
       for y in range(2,ceiling+1):
        if y>=11 and any(max(abs(x-a),abs(z-c))<=2 for a,c in PORTS):continue
        if (x,y,z) not in b.blocks:b.put(x,y,z,W)
    if i==0:
      # Additional separate archive salvage in the outer reading terrace (not a refuge or path cell).
      b.put(8,1,21,D);b.put(8,2,21,'barrel',abyss.tagmap({'id':abyss.strtag('minecraft:barrel'),'LootTable':abyss.strtag('riftstrata:chests/abyss/wreck')}),facing='up',open='false')
    return b

# Full recovery city: explicitly retain the exact first 25×27×25 court, then add
# the east/south wings and larger public gateways. No proxy cube or empty footprint.
FULL_C=((0,27),(48,78),(88,0),(8,-78),(-88,-30))
FULL_K=((48,27),(88,78),(88,-78),(-88,-78))
FULL_LENGTHS=(18,24,26,32,35,56,58,62,64,74,80)
def small_refuge(b,x,z,mat,base=3):
    for xx in range(x-2,x+3):
      for zz in range(z-2,z+3):
       for y in range(base,base+7):
        edge=max(abs(xx-x),abs(zz-z))==2
        state=mat if edge or y in (base,base+6) else W if y==base+1 else 'air'
        if edge and y in (base+3,base+4) and (xx==x or zz==z):state='glass'
        b.put(xx,y,zz,state)
    for xx in range(x-1,x+2):
      for zz in range(z-1,z+2):b.put(xx,base,zz,W)
    for xx in range(x-1,x+2):b.put(xx,base+1,z+1,mat)
    b.put(x-1,base+2,z+1,L);b.put(x+1,base+2,z+1,S)
    # Real flooded landing under lower lock; no new container/loot duplication.
    for xx in range(x-1,x+2):
      for zz in range(z-1,z+2):b.put(xx,base-1,zz,W)

# Functional outer-wing levels. Each authored deck is (height, facing wing, along-start/end,
# floor material, actual role station pair, optional native loot table). The old typed 25-square
# court, every lower public mouth and every air refuge are excluded from ALL changes.
# Fewer large layered rooms and different role-specific stations, not five interchangeable boxes.
DISTRICT_DECKS=(
 ((8,'E',3,7,'prismarine_bricks',('bookshelf','cartography_table'),'wreck'),(12,'E',9,16,'dark_prismarine',('bookshelf','bookshelf'),None),(18,'E',21,27,'prismarine_bricks',('bookshelf','cartography_table'),'city_v013'),(23,'S',7,17,'prismarine_bricks',('bookshelf','crafting_table'),None)),
 ((8,'S',16,24,'dark_oak_planks',('barrel','crafting_table'),'supply'),(13,'S',9,17,'dark_oak_planks',('cartography_table','loom'),None),(18,'E',8,15,'dark_oak_planks',('barrel','crafting_table'),'city_v013'),(23,'S',20,28,'dark_oak_planks',('cartography_table','fletching_table'),None)),
 ((8,'E',3,7,'polished_blackstone_bricks',('smithing_table','polished_basalt'),'thermal'),(13,'E',15,22,'blackstone',('smithing_table','stonecutter'),None),(18,'S',7,16,'polished_blackstone_bricks',('smithing_table','polished_basalt'),'thermal'),(23,'E',7,14,'polished_blackstone_bricks',('smithing_table','crafting_table'),None)),
 ((8,'E',13,19,'calcite',('bone_block','chiseled_stone_bricks'),'wreck'),(13,'S',6,13,'prismarine_bricks',('bone_block','chiseled_stone_bricks'),None),(18,'S',18,26,'calcite',('bone_block','chiseled_stone_bricks'),'city_v013'),(23,'E',20,27,'prismarine_bricks',('bone_block','chiseled_stone_bricks'),None)),
 ((8,'S',3,9,'prismarine',('cartography_table','copper_block'),'city_v013'),(13,'E',4,11,'prismarine_bricks',('cut_copper','cartography_table'),None),(18,'E',20,26,'dark_prismarine',('copper_block','redstone_block'),'supply'),(23,'S',15,23,'prismarine_bricks',('cartography_table','cut_copper'),None)))
OUTER_REFUGES=((27,20),(6,27),(21,27),(27,6),(27,17))

def deck_pos(wing,across,along):return (across,along) if wing=='E' else (along,across)
def wet_barrel(b,x,y,z,kind):
    b.put(x,y,z,'barrel',abyss.tagmap({'id':abyss.strtag('minecraft:barrel'),'LootTable':abyss.strtag('riftstrata:chests/abyss/'+kind)}),facing='up',open='false')

def functional_decks(b,i,core):
    rx,rz=OUTER_REFUGES[i]
    refuge={(x,y,z) for x in range(rx-2,rx+3) for z in range(rz-2,rz+3) for y in range(2,10)}
    fixed={**core,**{p:b.blocks[p] for p in refuge if p in b.blocks},**{p:v for p,v in b.blocks.items() if v[1] is not None}}
    written=set();reserved_wet=set();before=dict(b.blocks)
    def write(x,y,z,material,**props):
      assert x>=25 or z>=25,(x,y,z);p=(x,y,z)
      assert p not in fixed,(i,p,material)
      b.put(x,y,z,material,**props);written.add(p)
    for index,(y,wing,lo,hi,mat,objects,loot) in enumerate(DISTRICT_DECKS[i]):
      # Exact two-wide swim riser from original wet ground, open through this deck's near edge.
      candidates=sorted(range(lo,hi),key=lambda a:(abs((lo+hi)/2-(a+.5)),a))
      a=next(a for a in candidates if all((x,h,z) not in fixed for n in(a,a+1) for across in(25,26) for x,z in [deck_pos(wing,across,n)] for h in range(2,y+4)))
      well={deck_pos(wing,across,n) for n in(a,a+1) for across in(25,26)}
      # The near edge is open water; outer rail/role work furniture lies at the back edge.
      platform={deck_pos(wing,across,n) for across in range(26,30) for n in range(lo,hi+1)}-well
      assert len(platform)>=18
      for x,z in platform:
       write(x,y,z,mat if (x+z)%6 else L)
       for h in range(y+1,y+4):write(x,h,z,W)
       reserved_wet.update((x,h,z) for h in (y+1,y+2))
      for x,z in well:
       for h in range(2,y+4):write(x,h,z,W);reserved_wet.add((x,h,z))
      # Two genuine bearing piers outside the platform and the public mouth. Keep all ground approaches.
      for n in (lo,hi):
       if 10<=n<=14:continue
       x,z=deck_pos(wing,30,n)
       for h in range(2,y+1):write(x,h,z,'stripped_dark_oak_log' if i==1 else 'polished_basalt' if i==2 else 'bone_block' if i==3 else D,**({'axis':'y'} if i in(1,2,3) else {}))
       if y+4<=26:write(x,y+4,z,L)
      # Actual functional items with two wet access rows, not floating shelves. Back-edge objects
      # and reward occupy distinct positions; preserve the entire near-side navigation strip.
      n1,n2=lo,hi
      for n,kind in zip((n1,n2),objects):
       x,z=deck_pos(wing,29,n)
       if kind=='barrel':kind='dark_oak_planks' # rewards are the explicitly typed actual barrel below
       write(x,y+1,z,kind,**({'axis':'y'} if kind in('bone_block','polished_basalt') else {}))
      if loot:
       n=lo+1 if lo+1!=a else hi-1;x,z=deck_pos(wing,29,n)
       assert (x,y+1,z) not in fixed;wet_barrel(b,x,y+1,z,loot);written.add((x,y+1,z))
      # Role-defining upper volumes above the actual use stations. These are not generic boxes:
      # archive stacked book racks/ceiling strips, market awning, foundry hood and chimney,
      # ossuary bone vault ribs, relay exposed copper signal mast. Two feet/head rows remain open.
      if i==0:
       for n in (lo,hi):
        x,z=deck_pos(wing,29,n);write(x,y+2,z,'bookshelf')
       for n in range(lo,hi+1,3):
        for across in (28,29):
         x,z=deck_pos(wing,across,n);write(x,y+3,z,P if across==28 else D)
      elif i==1:
       for n in (lo,hi):
        x,z=deck_pos(wing,29,n);write(x,y+2,z,'stripped_dark_oak_log',axis='y')
       for n in range(lo,hi+1):
        for across in (27,28,29):
         x,z=deck_pos(wing,across,n);write(x,y+3,z,'dark_oak_planks' if n%3 else 'stripped_dark_oak_log',**({'axis':'x' if wing=='E' else 'z'} if n%3==0 else {}))
      elif i==2:
       x,z=deck_pos(wing,29,hi);write(x,y+2,z,'polished_basalt',axis='y');write(x,y+3,z,'polished_basalt',axis='y')
       for n in range(lo,min(lo+3,hi+1)):
        for across in (28,29):
         x,z=deck_pos(wing,across,n);write(x,y+3,z,'polished_blackstone_bricks' if n!=lo else L)
      elif i==3:
       for n in (lo,hi):
        x,z=deck_pos(wing,29,n);write(x,y+2,z,'bone_block',axis='y')
       for n in range(lo,hi+1,3):
        for across in (27,28,29):
         x,z=deck_pos(wing,across,n);write(x,y+3,z,'bone_block',axis='x' if wing=='E' else 'z')
      else:
       for n in (lo,hi):
        x,z=deck_pos(wing,29,n);write(x,y+2,z,'cut_copper');write(x,y+3,z,L if n==hi else 'copper_block')
       for n in range(lo+1,hi):
        x,z=deck_pos(wing,29,n);write(x,y+3,z,'cut_copper')
      # Front edge marked by actual material/light. The visible open well is left unchanged.
      for n in (lo,hi):
       x,z=deck_pos(wing,27,n)
       if (x,z) in platform:write(x,y,z,L)
    # One additional high refuge at the least-invasive genuinely available outer bay, to shorten
    # the highest deck's oxygen return. Airlock mechanism is the existing small refuge, no new UI.
    choices=[]
    for wing in ('E','S'):
     for n in range(3,28):
      x,z=deck_pos(wing,27,n);shell={(xx,h,zz) for xx in range(x-2,x+3) for zz in range(z-2,z+3) for h in range(18,26)}
      if shell&(written|fixed.keys()):continue
      # Original lower public mouth must not be obstructed by high refuge bearing columns.
      ends=[deck_pos(wing,30,t) for t in(n-2,n+2) if not 10<=t<=14]
      if len(ends)!=2 or any((xx,h,zz) in written or (xx,h,zz) in fixed for xx,zz in ends for h in range(2,23)):continue
      _,lastwing,lo,hi,*_=DISTRICT_DECKS[i][-1];tx,tz=deck_pos(lastwing,27,(lo+hi)//2)
      choices.append((abs(x-tx)+abs(z-tz),wing,n,x,z,ends))
    assert choices,('no safe high refuge',i)
    _,wing,n,x,z,ends=min(choices);small_refuge(b,x,z,P,19)
    reserved_wet.update((xx,h,zz) for xx in range(x-2,x+3) for zz in range(z-2,z+3) for h in range(18,26))
    for xx,zz in ends:
     for h in range(2,23):write(xx,h,zz,D)
     # Corbels meet the actual shell edge at y19 and higher.
     for h in (19,22):
      u,v=deck_pos(wing,29,zz if wing=='E' else xx);write(u,h,v,D)
    # The retained five-wide source approach is never closed. A role-specific gateway stands
    # above/alongside it in the new wing, visible along the old corridor. Real wall sign is
    # backed by the left pier and waterlogged, so navigation is readable at ordinary approach.
    gate_material=(D,'stripped_dark_oak_log','polished_basalt','bone_block','cut_copper')[i]
    ridge_material=('bookshelf','dark_oak_planks','polished_blackstone_bricks','bone_block','copper_block')[i]
    for x in (9,15):
     for h in range(0,8):
      p=(x,h,27)
      if p not in written and p not in fixed:write(x,h,27,gate_material,**({'axis':'y'} if i in(1,2,3) else {}))
     for h in (3,6):
      if (x,h,27) not in fixed and b.blocks.get((x,h,27),((W,),None))[0][0]!='minecraft:water':write(x,h,27,S if i in(1,2) else L)
    for x in range(10,15):
     p=(x,7,27)
     if p not in written and p not in fixed:write(x,7,27,L if x==12 else ridge_material,**({'axis':'x'} if i==3 and x!=12 else {}))
    labels=(('档案区','ARCHIVE'),('商市','MARKET'),('铸造区','FOUNDRY'),('墓窟','OSSUARY'),('中继站','RELAY'))
    sign=next((x,4,26) for x in (9,15) if (x,4,26) not in fixed and (x,4,26) not in written and b.blocks[(x,4,27)][0][0] not in ('minecraft:air','minecraft:water'))
    b.sign(*sign,[labels[i][0],labels[i][1],'上游 ↑','Swim up ↑']);_,be=b.blocks[sign];b.put(*sign,'spruce_wall_sign',be,facing='north',waterlogged='true')
    # Three formerly omitted edge bed cells under genuine outer columns need authored masonry
    # contacts; never place a foot in a known water approach. Exact native y0 support writer roots them.
    for xx in range(31):
     for zz in range(31):
      if xx!=30 and zz!=30:continue
      v=b.blocks.get((xx,2,zz))
      if v and v[0][0] in ('minecraft:'+D,'minecraft:stripped_dark_oak_log','minecraft:polished_basalt','minecraft:bone_block'):
       for h in (0,1):
        if (xx,h,zz) not in b.blocks:write(xx,h,zz,D)
    # Independent review found disconnected ornamental upper hoods/lamps while all actual
    # decks were rooted. Tie each NEW detached group to a real source y0-connected member
    # by a shortest local support (maximum four members), never through any reserved wet route.
    steps=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
    def neighbors(p):return [tuple(a+b for a,b in zip(p,d)) for d in steps]
    def solid_source():return {p for p,v in b.blocks.items() if v[0][0] not in ('minecraft:air','minecraft:water','minecraft:bubble_column')}
    def connected(solid,starts):
     got=set(starts);q=deque(sorted(starts))
     while q:
      for n in neighbors(q.popleft()):
       if n in solid and n not in got:got.add(n);q.append(n)
     return got
    prior_solid={p for p,v in before.items() if v[0][0] not in ('minecraft:air','minecraft:water','minecraft:bubble_column')}
    prior_rooted=connected(prior_solid,{p for p in prior_solid if p[1]==0})
    repairs=0
    while True:
     solid=solid_source();rooted=connected(solid,{p for p in solid if p[1]==0})
     unrooted={p for p in written&solid-rooted if b.blocks[p]!=before.get(p)}|((solid-rooted)&prior_rooted)
     if not unrooted:break
     group=connected(solid,{min(unrooted)});assert not group&fixed.keys()
     def safe(p):
      x,y,z=p
      return 0<=x<31 and 0<=z<31 and (x>=25 or z>=25) and 7<=y<=26 and p not in solid and p not in fixed and p not in reserved_wet
     q=deque((p,()) for p in sorted(group));seen=set(group);route=None
     while q and route is None:
      p,path=q.popleft()
      for u in sorted(neighbors(p)):
       if u in rooted:route=path;break
       if len(path)<4 and u not in seen and safe(u):seen.add(u);q.append((u,path+(u,)))
     assert route,('detached new marine fixture needs structural revision',i,min(group),len(group))
     kind=(D,'stripped_dark_oak_log','polished_basalt','bone_block','cut_copper')[i]
     for p in route:write(*p,kind,**({'axis':'y'} if i in(1,2,3) else {}));repairs+=1
     assert repairs<=128
    assert all(b.blocks[k]==v for k,v in fixed.items())

def full_body(i):
    b=body(i);prior=dict(b.blocks);abyss.SIZE=(31,27,31)
    for x in range(31):
      for z in range(31):
       if x<25 and z<25:continue
       # Each outer wing follows a different plan: archive rectilinear, market quay,
       # thermal taper, ossuary curved ribs, relay open ring. Main five-wide routes stay exact.
       main=(x>=25 and abs(z-12)<=2) or (z>=25 and abs(x-12)<=2)
       if i==0:inside=(x>=25 and 1<=z<=27) or (z>=25 and 3<=x<=28);ceiling=24-(abs(z-12)//8)
       elif i==1:inside=(z>=25 and 1<=x<=30) or (x>=25 and 3<=z<=24);ceiling=23+int(z>=27)*3
       elif i==2:inside=(x>=25 and 2<=z<=28 and abs(z-15)+x-25<=17) or (z>=25 and 3<=x<=26);ceiling=25-(abs(z-12)//12)
       elif i==3:inside=(z>=25 and abs(x-15)+z-25<=18) or (x>=25 and 2<=z<=28);ceiling=26-(abs(x-15)//9)
       else:inside=(x>=25 and 1<=z<=29) or (z>=25 and 1<=x<=29);ceiling=24+int((x+z)%4==0)
       if not main and not inside:continue
       b.put(x,0,z,D);b.put(x,1,z,P if (x+z)%6 else L)
       for y in range(2,ceiling+1):b.put(x,y,z,W)
    # Explicit continuation of old five-wide public east/south mouths.
    for d in range(25,31):
      for lane in range(10,15):
       for x,z in ((d,lane),(lane,d)):
        b.put(x,0,z,D);b.put(x,1,z,P)
        for y in range(2,7):b.put(x,y,z,W)
    # The new external workspaces are individually legible and have genuine lower wet access.
    if i==0:
      for z in (2,8,16,22,28):
       for x in (25,30):
        for y in range(2,18):b.put(x,y,z,D)
       for x in range(25,31):b.put(x,18,z,P if x%2 else L)
      for z in (3,4,5,6,7):
       for x in range(25,31):b.put(x,11,z,D)
       b.put(30,12,z,'bookshelf');b.put(30,13,z,'bookshelf')
      small_refuge(b,27,20,P)
    elif i==1:
      for x in (2,8,16,22,28):
       for z in (25,30):
        for y in range(2,11+(x%3)):b.put(x,y,z,'stripped_dark_oak_log',axis='y')
       for z in range(25,31):b.put(x,11+(x%3),z,'dark_oak_planks' if z%2 else D)
      for x in range(25,31):
       for z in (3,4,5,6,7):b.put(x,7,z,'dark_oak_planks')
      small_refuge(b,6,27,D)
    elif i==2:
      for x,z,h in ((26,3,23),(28,8,19),(26,18,25),(28,23,16)):
       for y in range(2,h):b.put(x,y,z,'polished_basalt',axis='y')
       b.put(x,h,z,L);b.put(x+1,1,z,'blackstone')
      for x in range(25,31):
       for z in (4,5,19,20):b.put(x,9,z,'polished_blackstone_bricks')
      small_refuge(b,21,27,'polished_blackstone_bricks')
    elif i==3:
      for x in (3,8,16,22,27):
       for z in (25,30):
        for y in range(2,17):b.put(x,y,z,'bone_block',axis='y')
       for z in range(26,30):b.put(x,17,z,'bone_block',axis='z')
       b.put(x,18,27,L)
      for z in (4,18,23):
       for x in range(25,31):b.put(x,14,z,'calcite' if x%2 else 'bone_block',**({'axis':'x'} if x%2==0 else {}))
      small_refuge(b,27,6,P)
    else:
      for z in (3,8,17,22,27):
       for x in (25,30):
        for y in range(2,20):b.put(x,y,z,D)
       for x in range(25,31):b.put(x,20,z,'prismarine' if x%2 else L)
      for x in range(2,29):
       if x in (10,11,12,13,14):continue
       b.put(x,13,28,P);b.put(x,14,28,L if x%3==0 else 'prismarine')
      small_refuge(b,27,17,'prismarine')
    functional_decks(b,i,prior)
    # Old core byte-semantic rows, source BEs and all existing resident positions untouched.
    assert all(b.blocks[k]==v for k,v in prior.items())
    return b

def full_gallery(length):
    assert length in FULL_LENGTHS
    b=build((7,7,length))
    for z in range(length):
      for x in range(7):
       for y in range(7):
        mat=D if y==0 else (L if z%8==0 and x in (0,6) else P) if y==6 or x in (0,6) else W
        # Deep recessed windows and repeated authentic rib construction, not a closed featureless tube.
        if x in (0,6) and y in (2,3,4) and z%8 in (3,4,5):mat='glass'
        b.put(x,y,z,mat)
    return b

def full_turn(faces):
    b=build((7,7,7))
    for x in range(7):
      for z in range(7):
       for y in range(7):
        edge=x in (0,6) or z in (0,6)
        mouth=1<=z<=5 and ((x==0 and 'w' in faces) or (x==6 and 'e' in faces)) or 1<=x<=5 and ((z==0 and 'n' in faces) or (z==6 and 's' in faces))
        b.put(x,y,z,D if y==0 else L if y==6 and (x,z)==(3,3) else P if y==6 or edge and not mouth else W)
    return b

def full_marker():
    b=build((1,8,1))
    for y in range(8):b.put(0,y,0,D if y==0 else P if y<6 else 'chiseled_stone_bricks' if y==6 else S)
    return b

def shaft(up):
    b=build((5,27,5));mat=S if up else L
    for y in range(27):
      for x in range(5):
       for z in range(5):
        rim=max(abs(x-2),abs(z-2))==2
        if y>=25:m=W if not rim else mat if (x,z) in ((0,2),(4,2)) else P
        elif rim:m=W if y in (0,1,2) and (x==2 or z==2) else mat if y%7==0 else P
        elif (x,z)==(2,2):m=('soul_sand' if up else 'magma_block') if y==0 else 'bubble_column'
        else:m=W
        b.put(x,y,z,m,**({'drag':'false' if up else 'true'} if m=='bubble_column' else {}))
    return b

def gallery():
    b=build((5,5,25))
    for z in range(25):
      for x in range(5):
       for y in range(5):
        m=D if y==0 else (L if z%6==0 and x in (0,4) else P) if y==4 or x in (0,4) else W
        b.put(x,y,z,m)
    return b

def turn(faces):
    b=build((5,5,5))
    for x in range(5):
      for z in range(5):
       for y in range(5):
        edge=x in (0,4) or z in (0,4)
        mouth=1<=z<=3 and ((x==0 and 'w' in faces) or (x==4 and 'e' in faces)) or 1<=x<=3 and ((z==0 and 'n' in faces) or (z==4 and 's' in faces))
        b.put(x,y,z,D if y==0 else L if y==4 and (x,z)==(2,2) else P if y==4 or edge and not mouth else W)
    return b

def palace_return():
    b=build((5,5,9))
    for z in range(9):
      for x in range(5):
       for y in range(5):
        if y==0:m=('magma_block' if x==1 else 'soul_sand') if z==1 and x in (1,3) else D
        elif x in (0,4) or y==4 and z>2:m=P if y!=4 or x not in (0,4) else L
        elif z==1 and x in (1,3):m='bubble_column'
        else:m=W
        b.put(x,y,z,m,**({'drag':'true' if x==1 else 'false'} if m=='bubble_column' else {}))
    return b

def marker():
    b=build((1,4,1));b.put(0,0,0,D);b.put(0,1,0,P);b.put(0,2,0,'chiseled_stone_bricks');b.put(0,3,0,S);return b

def root_alias(root_id):
    raw=gzip.decompress((R/(root_id+'.nbt')).read_bytes());t=parse_spans(raw)
    pal=t['palette'][1];rows=t['blocks'][1]
    occupied={tuple(map(number,b['pos'][1])):b for b in rows}
    def key(p):return p['Name'][1],tuple(sorted((k,v[1]) for k,v in p.get('Properties',(None,{}))[1].items()))
    keys=[key(p) for p in pal];extra=[];added=[];changes=[];changed=set();new_bes={}
    path={(x,y,z):abyss.state(W) for x in range(14,17) for y in range(36,39) for z in range(14,29)}
    path.update({(x,y,z):abyss.state(W) for x in range(3,17) for y in (36,37) for z in (13,14,15)})
    # Exact existing lift-to-bell and raft shoreline omissions; no old source cell replaced.
    path.update({(x,37,z):abyss.state(W) for x in range(3,6) for z in range(10,13)})
    path.update({(4,48,z):abyss.state(W) for z in range(9,12)})
    # Restored local paired down/up source lane at historical old root (14/16,z21).
    # Only explicit original natural rock at the three-high lower crossover is converted.
    cut={(x,y,z) for x,z in ((16,20),(16,19),(14,19),(14,20)) for y in range(17,20)}
    for q in cut:path[q]=abyss.state(W)
    for x in (14,16):
      path[x,15,21]=abyss.state(D)
      path[x,16,21]=abyss.state('soul_sand' if x==14 else 'magma_block')
      for y in range(17,26):path[x,y,21]=abyss.state('bubble_column',drag='false' if x==14 else 'true')
      for z in (21,22,23):
       for y in (26,27):path[x,y,z]=abyss.state(W)
    for x in (13,17):
      path[x,25,22]=abyss.state(S if x==13 else L)
      q=(x,26,22);path[q]=abyss.state('spruce_sign',rotation='0',waterlogged='true')
      lines=['上浮井 ↑','RISE ↑','沿上升气泡','Soul sand'] if x==13 else ['下潜井 ↓','SINK ↓','侧口可脱离','Side exit']
      text={'messages':abyss.seq(8,*[abyss.msg(line,True) for line in lines]),'color':abyss.strtag('white'),'has_glowing_text':abyss.byte(1)}
      new_bes[q]=abyss.tagmap({'id':abyss.strtag('minecraft:sign'),'front_text':abyss.tagmap(text),'back_text':abyss.tagmap(text),'is_waxed':abyss.byte(1)})
    for q,k in sorted(path.items()):
        if k not in keys:
          keys.append(k);n,props=k;entry={'Name':abyss.strtag(n)}
          if props:entry['Properties']=abyss.tagmap({a:abyss.strtag(b) for a,b in props})
          extra.append(abyss.payload(10,entry))
        if q in occupied:
          old=occupied[q];prior=keys[number(old['state'][1])][0]
          assert q in cut and 'nbt' not in old and prior in {'minecraft:tuff','minecraft:cobbled_deepslate','minecraft:deepslate_tiles'},(root_id,q,prior)
          end=old['state'][3];changes.append((end-4,end,number_to_bytes(keys.index(k))));changed.add(q)
        else:
          entry={'pos':abyss.seq(3,*q),'state':abyss.integer(keys.index(k))}
          if q in new_bes:entry['nbt']=new_bes[q]
          added.append(abyss.payload(10,entry))
    assert changed==cut,(root_id,changed^cut)
    for field,count,values in (('palette',len(pal),extra),('blocks',len(rows),added)):
      at,new=put_state(raw,field,count+len(values));changes.extend(((at,at+4,new),(t[field][3],t[field][3],b''.join(values))))
    out=replace(raw,changes);q=parse_spans(out)
    assert len(q['blocks'][1])==len(rows)+len(added) and q['size'][1]==t['size'][1]
    def span(d,n):return d[min(v[2] for v in n.values()):max(v[3] for v in n.values())+1]
    for field in ('palette','blocks','entities'):
      for a,b in zip(t[field][1],q[field][1]):
       if field=='blocks' and tuple(map(number,a['pos'][1])) in changed:continue
       assert span(raw,a)==span(out,b)
    (R/(root_id+'_route.nbt')).write_bytes(gzip.compress(out,compresslevel=9,mtime=0))
    print(root_id,'original rows kept',len(rows)-len(changed),'exact crossover rock cuts',len(changed),'new rows',len(added))
def number_to_bytes(i):return i.to_bytes(4,'big',signed=True)
if __name__=='__main__':
    for i in range(5):
      b=body(i); write(b,'body_'+NAMES[i])
    for i in range(5):write(full_body(i),'body_'+NAMES[i]+'_full')
    for n in FULL_LENGTHS:write(full_gallery(n),'gallery_'+str(n))
    for f in ('ws','wn','sw','se','es','en','ne','nw'):write(full_turn(f),'turn_'+f+'_full')
    write(full_marker(),'marker_full')
    for up in (True,False):write(shaft(up),'shaft_up' if up else 'shaft_down')
    write(gallery(),'gallery')
    for f in ('ws','wn','sw','se','es','en','ne','nw'):write(turn(f),'turn_'+f)
    write(marker(),'marker');write(palace_return(),'palace_return')
    for k in ('trench_living','thermal_living','trench_living_wreck_pocket'):root_alias(k)
    abyss.SIZE=(31,53,29)
