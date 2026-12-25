"""A full shaped underwater wreck, authored on the existing Abyss route scale.
Stock wreck and sea-city templates are never rewritten by this generator.
"""
import json
from collections import deque
from pathlib import Path
import abyss
SIZE=(88,34,33);Z=16
W='water';P='dark_oak_planks';R='stripped_spruce_log';D='spruce_planks';L='sea_lantern';A='shroomlight'
ASSET='large_wreck_hull'
RETURN_X=(36,69)
# deck floor and openings are actual in one hull, not separate decorative room shells.
DECKS=(3,7,12,18)
REFUGES=((43,16,3,7),(18,10,7,12),(55,22,7,12),(27,8,12,17),(53,24,12,17))
REWARDS=((22,8,12,'large_wreck_cargo'),(50,8,21,'large_wreck_cargo'),(73,8,20,'large_wreck_cargo'),
         (26,14,7,'large_wreck_crew'),(53,14,25,'large_wreck_crew'),(62,4,15,'large_wreck_bilge'),
         (72,23,19,'large_wreck_captain'),(79,13,14,'large_wreck_hidden'))
# Finite real source residents; their exact water/bearing/hull cells are checked below.
HERMITS=((22,8,15),(47,8,17),(74,8,15),(17,13,16),(48,13,15),(58,4,16))
def width(x):
    if not 2<=x<=85:return 0
    if x<18:return max(2,(x-1)*15//16)
    if x<=67:return 15
    return max(4,15-(x-67)*11//18)
def keel(x):return max(0,12-x,x-78)
def half(x,y):return min(width(x),max(1,width(x)*(y+3)//16))
def put(b,x,y,z,name,nbt=None,**props):b.put(x,y,z,name,nbt,**props)
def wet_sign(b,x,y,z,lines,rotation='8'):
    b.sign(x,y,z,lines,rotation);_,nbt=b.blocks[x,y,z];b.put(x,y,z,'spruce_sign',nbt,rotation=rotation,waterlogged='true')
def inside(x,y,z,margin=0):return 2<=x<=85 and y>=keel(x) and abs(z-Z)<=half(x,y)-margin

def hull(b):
    for x in range(2,86):
      for y in range(keel(x),19):
       r=half(x,y)
       for z in range(Z-r,Z+r+1):
        edge=abs(z-Z)==r or x in (2,85)
        if y==keel(x) or (y==keel(x)+1 and abs(z-Z)<=1):put(b,x,y,z,R,axis='x')
        elif edge:
         # Continuous load-bearing ribs, belt at working decks and tapered end frames.
         if x%6==2 or x in (2,85):put(b,x,y,z,R,axis='y')
         elif y in (3,7,12,17):put(b,x,y,z,'stripped_dark_oak_log',axis='x')
         else:put(b,x,y,z,P if y<12 else D)
        elif y<=2:put(b,x,y,z,'cobbled_deepslate') # actual ballast below the accessible bilge, no oxygen trap
        else:put(b,x,y,z,W)
    for y in DECKS:
      for x in range(4,84):
       if y<keel(x):continue
       for z in range(Z-half(x,y)+1,Z+half(x,y)):
        open_=y==7 and (15<=x<=18 or 65<=x<=68) and abs(z-Z)<=2 or y==12 and (29<=x<=34 or 59<=x<=64) and abs(z-Z)<=2 or y==18 and (32<=x<=39 or 65<=x<=70) and abs(z-Z)<=2
        put(b,x,y,z,W if open_ else P if y<12 else D)
    # Explicit negative space above the weather deck: native terrain cannot bury the actual walking/swimming route.
    for x in range(8,81):
      for z in range(Z-width(x)+1,Z+width(x)):
       for y in range(19,24):put(b,x,y,z,W)
    # Stern/foredeck rises one level; broad access remains a real wet staircase and hatch.
    for x in tuple(range(7,16))+tuple(range(70,82)):
      for z in range(Z-width(x)+2,Z+width(x)-1):
       if abs(z-Z)>2:put(b,x,19,z,D)
    # Rail posts follow existing curved deck edge. Gaps at impact are intentional.
    for x in range(7,83,4):
      for side in (-1,1):
       z=Z+side*width(x)
       if side==1 and 30<=x<=46:continue
       put(b,x,19,z,R,axis='y');put(b,x,20,z,'dark_oak_fence',waterlogged='true',north='false',east='false',south='false',west='false')
    # Raised bow stem rakes back into the foredeck; its steps are structural, not a facade strip.
    for x,top in ((2,22),(3,22),(4,21),(5,21),(6,20),(7,20)):
      for y in range(19,top+1):
       for z in range(Z-max(0,width(x)//3),Z+max(0,width(x)//3)+1):put(b,x,y,z,R,axis='x')
    for i,x in enumerate(range(8,12)):
      for z in range(15,18):put(b,x,21-i//2,z,'spruce_stairs',facing='west',half='bottom',shape='straight',waterlogged='true')
    # Earlier repaired port-side panel and real crew portholes follow the deck line.
    for x in range(12,19):
      for y in (8,9,10):
       z=Z-half(x,y)
       if b.blocks.get((x,y,z),(('',),None))[0][0] in ('minecraft:dark_oak_planks','minecraft:spruce_planks'):put(b,x,y,z,D)
    for x in (18,24,30,45,52,58,65,72):
      for y in (14,15):
       for side in (-1,1):
        z=Z+side*half(x,y)
        if b.blocks.get((x,y,z),(('',),None))[0][0] in ('minecraft:dark_oak_planks','minecraft:spruce_planks'):put(b,x,y,z,'glass')
    # A single reef strike at starboard midship shears planks/ribs through two decks.
    for x in range(33,44):
      for y in range(8,19):
       if abs(x-38)>2+(y-8)//3:continue
       r=half(x,y)
       for z in range(Z+r-1,Z+r+1):put(b,x,y,z,W)
    for x in range(35,42):
      for z in range(24,Z+width(x)+1):put(b,x,18,z,W)
    # Open three-wide crew passage from the fractured side toward the actual middle aisle.
    for x in range(36,40):
      for z in range(14,32):
       for y in range(13,17):
        if inside(x,y,z):put(b,x,y,z,W)
    # Opposite aft tear: real low escape opening, not a dead decorative hole.
    for x in range(73,81):
      for y in range(8,12):
       r=half(x,y)
       for z in range(Z-r,Z-r+2):put(b,x,y,z,W)
    for x in range(75,79):
      for z in range(8,17):
       for y in range(8,11):
        if inside(x,y,z):put(b,x,y,z,W)
    # Broken timbers and sediment follow the starboard strike direction.
    for x,z,y in ((34,29,6),(38,30,5),(42,31,6),(39,32,4),(33,31,3),(43,29,4)):
      put(b,x,y,z,'cobbled_deepslate');put(b,x,y+1,z,'stripped_dark_oak_log',axis='z')
      if z<32:put(b,x,y,z+1,'dead_brain_coral_block')

def refuge(b,cx,cz,floor,roof):
    # Air lock in the low water vestibule, glass sightline to real dry headroom.
    # Door is deliberately one flooded swimming row; water never enters upper dry chamber horizontally.
    for x in range(cx-3,cx+4):
      for z in range(cz-2,cz+3):
       for y in range(floor,roof+1):
        edge=abs(x-cx)==3 or abs(z-cz)==2
        m=P if edge or y in (floor,roof) else W if y==floor+1 else 'air'
        if edge and floor+2<=y<=roof-1 and (x==cx or z==cz):m='glass'
        put(b,x,y,z,m)
    direction=1 if cz<Z else -1 if cz>Z else 1
    for x in range(cx-1,cx+2):put(b,x,floor+1,cz+direction*2,W)
    # Dry bench platform, side aisle remains free for resurfacing.
    for x in range(cx-2,cx+3):put(b,x,floor+1,cz-direction,P)
    put(b,cx-2,floor+2,cz-direction,A)
    b.sign(cx+1,floor+2,cz-direction,['空气舱','AIR REFUGE','入口在下','Enter below'],'8')

def hold_and_crew(b):
    # Off-route loading bays: cargo restraint rails, barrel stacks and a sheared packing rack.
    for x,z in ((12,12),(23,20),(43,12),(49,22),(66,11),(70,21)):
      for d in (0,1):
       if inside(x+d,8,z,1):put(b,x+d,8,z,'dark_oak_planks')
      if inside(x,9,z,1):put(b,x,9,z,'spruce_trapdoor',facing='east',half='top',open='false',powered='false',waterlogged='true')
    for x in (10,40,57,77):
      for z in range(10,23):
       if abs(z-Z)<=2:continue
       if inside(x,8,z,1):put(b,x,8,z,R,axis='y')
       if inside(x,9,z,1):put(b,x,9,z,'dark_oak_fence',waterlogged='true',north='false',east='false',south='false',west='false')
    # Pump/bilge machinery sits off the keel aisle; the aligned handwheel and chain indicate former purpose.
    for x in (12,30,53,74):
      if inside(x,4,13,1):put(b,x,4,13,'polished_deepslate');put(b,x,5,13,'chain',axis='y',waterlogged='true')
    for x in range(57,61):put(b,x,4,18,'oxidized_cut_copper')
    # Crew cabins: individual bunks, lowered mess benches and fixed galley stove. Keep the central 5-wide aisle.
    for x in (17,22,32,43,49,59):
      for z in (7,25):
       if not inside(x,13,z,1):continue
       put(b,x,13,z,'spruce_planks');put(b,x+1,13,z,'white_wool');put(b,x+2,13,z,'spruce_planks')
       if inside(x,14,z,1):put(b,x,14,z,'spruce_trapdoor',facing='east',half='top',open='false',powered='false',waterlogged='true')
    for x in (15,35,46,67):
      for z in range(6,27):
       if abs(z-Z)<=3 or z%5 in (0,1):continue
       if inside(x,13,z,1):put(b,x,13,z,'spruce_planks')
       if inside(x,14,z,1):put(b,x,14,z,'spruce_planks')
    for x in range(43,47):
      put(b,x,13,11,'dark_oak_planks');put(b,x,14,11,'spruce_slab',type='top',waterlogged='true')
    put(b,48,13,10,'smoker',abyss.tagmap({'id':abyss.strtag('minecraft:smoker')}),facing='south',lit='false')
    for cx,cz,floor,roof in REFUGES:refuge(b,cx,cz,floor,roof)

def captain(b):
    # Broader raised quarterdeck narrows with the actual stern; private chart room is an air bell under a real roof.
    for x in range(64,80):
      r=width(x)-2
      for z in range(Z-r,Z+r+1):
       for y in range(21,27):
        edge=x in (64,79) or abs(z-Z)==r
        m=P if edge or y in (21,26) else W if y==22 else 'air'
        if edge and y in (23,24) and (x%4 in (0,1) or z in (14,16,18)):m='glass'
        put(b,x,y,z,m)
    for x in range(64,69):
      for z in range(14,19):
       put(b,x,21,z,W);put(b,x,22,z,W)
    for x in range(68,78):
      for z in range(19,22):
       if abs(z-Z)<width(x)-2:put(b,x,22,z,D)
    for x in range(66,72):
      for y in (23,24):put(b,x,y,20,'bookshelf')
    put(b,74,23,20,'cartography_table');put(b,75,23,20,'lectern',abyss.tagmap({'id':abyss.strtag('minecraft:lectern')}),facing='west',has_book='false',powered='false')
    put(b,70,23,20,A)
    b.sign(71,23,20,['寻海城','Find sea city','制深渊螺号','Craft conch'],'8')
    b.sign(73,23,20,['潜行+右键','Sneak+use','验证后出航','Verified route'],'8')
    # Stairway from the deck reaches the lower wet hatch; intact aft side has a raised guard.
    for i in range(3):
      for z in range(14,19):put(b,61+i,19+i,z,'spruce_stairs',facing='east',half='bottom',shape='straight',waterlogged='true')

def masts(b):
    for x,h in ((20,30),(49,32),(81,27)):
      for y in range(18,h+1):put(b,x,y,Z,R,axis='y')
      for z in range(Z-7,Z+8):put(b,x,h-2,z,'stripped_dark_oak_log',axis='z')
      for z in range(Z-6,Z+6):
       for drop in range(1,4):
        if (x==49 and z>=Z+2) or (x==81 and z<=Z-4):continue
        put(b,x,h-2-drop,z,'white_wool' if x!=49 else 'light_gray_wool')
    # Mid mast has visibly snapped tilted top and trailing damaged rigging toward impact.
    for k in range(1,8):put(b,49+k//2,32-k//3,Z+k,'stripped_dark_oak_log',axis='z')
    for y in range(20,28):put(b,51,y,21,'chain',axis='y',waterlogged='true' if y<=26 else 'false')

def returns(b):
    for cx in RETURN_X:
      for x in (cx,cx+2):put(b,x,2,16,R,axis="y")
      # Two separate transparent columns; clear middle and side exits at every playable deck.
      for x in range(cx-1,cx+4):
       for z in range(14,19):
        for y in range(3,28):
         rim=x in (cx-1,cx+3) or z in (14,18)
         mouth=y in (4,5,6,8,9,10,11,13,14,15,16,17,19,20,21,23,24,25,26,27) and not (cx==69 and 23<=y<=26)
         if y==3:mat='magma_block' if (x,z)==(cx,16) else 'soul_sand' if (x,z)==(cx+2,16) else P
         elif rim:mat=W if mouth and ((x in (cx-1,cx+3) and z in (15,16,17)) or (z in (14,18) and x in (cx,cx+1,cx+2))) else 'glass'
         elif z==16 and x in (cx,cx+2) and y<27:mat='bubble_column'
         else:mat=W
         put(b,x,y,z,mat,**({'drag':'true' if x==cx else 'false'} if mat=='bubble_column' else {}))
      for x,z,mat in ((cx-1,14,L),(cx+3,18,A)):
       for y in (7,12,18,27):put(b,x,y,z,mat)
      # Adjacent deck signs explain mechanic, not merely colour.
      wet_sign(b,cx-5,19,16,['下潜井 ↓','SINK','侧口可离开','Side exit'],'8')
      wet_sign(b,cx+4,19,16,['上浮井 ↑','RISE','沿气泡上浮','Bubble ascent'],'8')

def exterior(b):
    # The genuine hull tear is not a guarantee that natural sediment outside is open.
    # Own exactly these wet lanes, still within original 88×33 horizontal envelope.
    main={(x,y,z) for x in range(37,40) for y in range(14,28) for z in (31,32)}
    aft={(x,y,z) for x in range(75,79) for y in (9,10) for z in range(4,10)}
    aft|={(x,y,z) for x in (76,77) for y in range(9,28) for z in (3,4,5)}
    for p in sorted(main|aft):
      old=b.blocks.get(p);assert old is None or old[0][0] in ('minecraft:water','minecraft:bubble_column'),(p,old)
      if old is None:b.put(*p,W)

# Structural ribs at stepped hull transitions. The original wet route and source hull cells
# are deliberately not replaced to connect diagonal shell bands. Use only omitted exterior
# corbel cells at the existing real timber ribs, one per actual rib row.
FACE=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def plus(p,d):return tuple(a+b for a,b in zip(p,d))
def components(states):
    solids={p for p,s in states.items() if s not in ('minecraft:air','minecraft:water','minecraft:bubble_column')};out=[]
    while solids:
      start=min(solids);solids.remove(start);got={start};q=deque([start])
      while q:
       p=q.popleft()
       for d in FACE:
        u=plus(p,d)
        if u in solids:solids.remove(u);got.add(u);q.append(u)
      out.append(got)
    return sorted(out,key=lambda c:(-len(c),min(c)))

def structural_ribs(b):
    states={p:v[0][0] for p,v in b.blocks.items()};groups=components(states);ids={p:i for i,c in enumerate(groups) for p in c}
    bands=[i for i,c in enumerate(groups[1:],1) if len(c)>=19 and all(states[p] in ('minecraft:stripped_spruce_log','minecraft:dark_oak_planks','minecraft:spruce_planks') for p in c)]
    allowed={0,*bands};connectors=set();assert len(bands)==11
    for i in bands:
      c=groups[i];xs=sorted({x for x,y,z in c if states[x,y,z]=='minecraft:stripped_spruce_log'})
      for x in xs:
       opts=[]
       for q in c:
        if q[0]!=x or states[q]!='minecraft:stripped_spruce_log':continue
        for d in FACE:
         u=plus(q,d)
         if u in states or u[0]!=x or not all(0<=n<a for n,a in zip(u,SIZE)):continue
         if any(ids.get(plus(u,e),-1) in allowed-{i} for e in FACE):opts.append((d[1]!=-1,abs(u[2]-16),u))
       if opts:connectors.add(min(opts)[2])
    assert len(connectors)==69
    for p in sorted(connectors):b.put(*p,R,axis='z')
    # Actual foredeck stair stringers from existing full deck planks. The six replaced wet cells
    # are only immediately beneath stair corners; all four normal exits and named shaft cells stay.
    for x,y in ((8,21),(10,20)):
      for z in (15,17):
       assert b.blocks[x,y,z][0][0]=='minecraft:spruce_stairs' and b.blocks[x,18,z][0][0]=='minecraft:spruce_planks'
       for h in range(19,y):
        assert b.blocks[x,h,z][0][0]=='minecraft:water';b.put(x,h,z,R,axis='y')
    # The apparently dangling snapped fore rigging actually hangs from the retained broken yard.
    assert b.blocks[51,27,21][0][0]=='minecraft:chain' and b.blocks[51,31,21][0][0]=='minecraft:stripped_dark_oak_log'
    for h in range(28,31):
      assert (51,h,21) not in b.blocks;b.put(51,h,21,'chain',axis='y',waterlogged='false')
    assert (50,30,21) not in b.blocks;b.put(50,30,21,'stripped_dark_oak_log',axis='x')
    rooted=components({p:v[0][0] for p,v in b.blocks.items()})[0]
    assert all(groups[i]<=rooted for i in bands)
    assert all((x,y,z) in rooted for x,y in ((8,21),(9,21),(10,20),(11,20)) for z in (15,16,17))
    assert (51,27,21) in rooted

def loot(b):
    for x,y,z,table in REWARDS:
      state=b.blocks.get((x,y,z));assert state is not None,(x,y,z,'missing source')
      assert state[0][0] in ('minecraft:water','minecraft:air'),(x,y,z,state)
      support=b.blocks.get((x,y-1,z));assert support is not None and support[0][0] not in ('minecraft:water','minecraft:air','minecraft:bubble_column'),(x,y,z,'floor',support)
      if table=='large_wreck_captain' or table=='large_wreck_crew':b.chest(x,y,z,table)
      else:b.put(x,y,z,'barrel',abyss.tagmap({'id':abyss.strtag('minecraft:barrel'),'LootTable':abyss.strtag('riftstrata:chests/abyss/'+table)}),facing='up',open='false')
    # Existing genuine archaeology event/loot route, no invented coordinate clue.
    q=(31,8,11);assert b.blocks[q][0][0]=='minecraft:water' and b.blocks[(31,7,11)][0][0] not in ('minecraft:air','minecraft:water')
    b.put(*q,'suspicious_sand',abyss.tagmap({'id':abyss.strtag('minecraft:brushable_block'),'LootTable':abyss.strtag('riftstrata:archaeology/wreck')}))
    wet_sign(b,30,8,11,['沉积货物','Buried cargo','轻刷寻找线索','Brush gently'],'8')
    for x,y,z in HERMITS:
      assert b.blocks.get((x,y,z),(('',),None))[0][0]=='minecraft:water',(x,y,z,'resident water')
      assert b.blocks.get((x,y-1,z),(('',),None))[0][0] not in ('minecraft:water','minecraft:air','minecraft:bubble_column',''),(x,y,z,'resident footing')
      b.crab(x,y,z)

def generate():
    abyss.SIZE=SIZE;b=abyss.Build(localized_signs=True)
    hull(b);hold_and_crew(b);captain(b);masts(b);returns(b);exterior(b);loot(b);structural_ribs(b);return b

def item(name,lo=1,hi=None):
    hi=lo if hi is None else hi
    d={'type':'minecraft:item','name':name if ':' in name else 'minecraft:'+name}
    if lo!=1 or hi!=1:d['functions']=[{'function':'minecraft:set_count','count':lo if lo==hi else {'type':'minecraft:uniform','min':lo,'max':hi}}]
    return d

def pool(*entries,rolls=1):return {'rolls':rolls,'entries':list(entries)}
def write_loot():
    tables={
      'large_wreck_cargo':[pool(item('iron_ingot',4,7)),pool(item('copper_ingot',5,9),item('gold_ingot',2,4)),pool(item('riftstrata:abyss_fish_soup')),pool(item('riftstrata:rusted_iron_parts',2,4)),pool(item('riftstrata:scrap_copper_parts',3,5))],
      'large_wreck_crew':[pool(item('riftstrata:abyss_fish_soup',2)),pool(item('cooked_cod',3,5),item('dried_kelp',4,8)),pool(item('paper',2,5),item('string',2,4))],
      'large_wreck_bilge':[pool(item('copper_ingot',5,8)),pool(item('nautilus_shell'),item('prismarine_crystals',3,5)),pool(item('riftstrata:abyss_fish_soup'))],
      'large_wreck_captain':[pool(item('riftstrata:record_sunken_ship')),pool(item('prismarine_shard',4)),pool(item('prismarine_crystals',3)),pool(item('ender_pearl')),pool(item('amethyst_shard')),pool(item('nautilus_shell'))],
      'large_wreck_hidden':[pool(item('gold_ingot',3,5)),pool(item('emerald',2,4),item('nautilus_shell')),pool(item('riftstrata:abyss_fish_soup')),pool(item('riftstrata:glowberry_jam',1,2)),pool(item('riftstrata:crab_chowder'))],
    }
    for k,v in tables.items():abyss.json_file('loot_tables/chests/abyss/'+k+'.json',{'type':'minecraft:chest','pools':v})

def write_data():
    abyss.json_file('worldgen/structure/abyss/large_wreck.json',{'type':'riftstrata:large_wreck','biomes':'#riftstrata:has_structure/large_wreck','step':'surface_structures','spawn_overrides':{},'terrain_adaptation':'none'})
    abyss.json_file('worldgen/structure_set/abyss_large_wrecks.json',{'structures':[{'structure':'riftstrata:abyss/large_wreck','weight':1}],'placement':{'type':'minecraft:random_spread','spacing':34,'separation':12,'salt':49827013}})
    abyss.json_file('tags/worldgen/biome/has_structure/large_wreck.json',{'replace':False,'values':['minecraft:ocean','minecraft:deep_ocean','minecraft:cold_ocean','minecraft:deep_cold_ocean','minecraft:lukewarm_ocean','minecraft:deep_lukewarm_ocean','minecraft:warm_ocean']})

if __name__=='__main__':
    b=generate();b.write(ASSET);write_loot();write_data();abyss.SIZE=(31,53,29)
