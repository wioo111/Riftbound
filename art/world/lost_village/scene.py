"""Original lost village: terraced rural settlement and connected refugee works.
Coordinates are X,Y,Z; numpy storage is X,Z,Y. This is editable native voxel art,
not a concept picture. Deterministic material and damage decisions follow use and retreat."""
from pathlib import Path
import math,random,json,gzip,hashlib
import numpy as np

W=D=144;H=64
V=np.zeros((W,D,H),dtype=np.uint16);palette=['air'];ids={'air':0}
routes={};roles={};caches=[];encounters=[];markers={};actors=[];archaeology=[]
rng=random.Random(7331)
def mid(name):
    if name is None:name='air'
    if name not in ids:ids[name]=len(palette);palette.append(name)
    return ids[name]
def cell(x,y,z,m):
    if not(0<=x<W and 0<=y<H and 0<=z<D):raise ValueError((x,y,z,m))
    V[x,z,y]=mid(m)
def box(x0,y0,z0,x1,y1,z1,m):
    if x1<x0 or y1<y0 or z1<z0:return
    if not(0<=x0<=x1<W and 0<=y0<=y1<H and 0<=z0<=z1<D):raise ValueError((x0,y0,z0,x1,y1,z1,m))
    V[x0:x1+1,z0:z1+1,y0:y1+1]=mid(m)
def g(x,y,z):return palette[int(V[x,z,y])]
def post(x,z,y,h,m='stripped_spruce_log'):
    box(x,y,z,x,h,z,m)
def beam_x(x0,x1,y,z,m='spruce_log:axis=x'):box(x0,y,z,x1,y,z,m)
def beam_z(x,y,z0,z1,m='spruce_log:axis=z'):box(x,y,z0,x,y,z1,m)
def stair(mat,face,top=False):return f'{mat}_stairs:facing={face}'+(',half=top'if top else '')
def door(x,y,z,face='north',kind='spruce',open_=False):
    for dy in (0,1):cell(x,y+dy,z,f'{kind}_door:half={"lower"if dy==0 else "upper"},facing={face},open={str(open_).lower()}')
def bed(x,y,z,face='north',color='red'):
    dx,dz={'north':(0,-1),'south':(0,1),'west':(-1,0),'east':(1,0)}[face]
    cell(x,y,z,f'{color}_bed:part=foot,facing={face}');cell(x+dx,y,z+dz,f'{color}_bed:part=head,facing={face}')
def light(x,y,z,hanging=False,soul=False):
    cell(x,y,z,('soul_lantern'if soul else'lantern')+(':hanging=true'if hanging else''))
def stash(key,x,y,z,m='chest:facing=east'):
    assert key not in {c['key']for c in caches};cell(x,y,z,m);caches.append(dict(key=key,block=[x,y,z],table=f'riftstrata:chests/reshape/lost_village/{key}'))
def site(key,kind,x,y,z,area,reason):
    encounters.append(dict(key=key,type='riftstrata:'+kind,feet=[x+.5,y,z+.5],block=[x,y,z],area=area,role=reason))
def role(key,bounds,purpose,history,entry,return_):
    roles[key]=dict(bounds=bounds,purpose=purpose,history=history,entry=entry,return_route=return_)

# Actual local ridge/terraces. Building plots have small graded retaining shoulders,
# not a uniform (or empty) 144-block platform.
X,Z=np.meshgrid(np.arange(W),np.arange(D),indexing='ij')
height=24+(Z<96)*3+(Z<69)*2+(Z<49)*2
height=height.astype(float)
height+= 9*np.exp(-((X-11)/19)**2-((Z-36)/47)**2)+8*np.exp(-((X-137)/23)**2-((Z-77)/37)**2)
height+= 4*np.exp(-((X-19)/22)**2-((Z-117)/25)**2)-3*np.exp(-((X-33)/14)**2-((Z-29)/24)**2)
height+= .7*np.sin(X*.18+Z*.08)+.5*np.cos(Z*.21-X*.09)
def lot(x0,z0,x1,z1,y,blend=5):
    global height
    distance=np.maximum.reduce([x0-X,X-x1,z0-Z,Z-z1,np.zeros_like(X)])
    weight=np.clip(1-distance/blend,0,1);height=height*(1-weight)+y*weight
# Each lot follows actual use: enclosure, animal yard, orchard, high churchyard.
for q in [(29,98,62,128,24),(88,99,130,129,24),(21,55,59,92,27),(62,71,105,95,27),
          (99,56,127,75,29),(99,38,124,55,31),(61,6,106,51,31),(110,20,133,39,31),
          (28,7,43,32,28),(64,136,83,143,24)]:
    lot(*q)
height=np.floor(height+.15).astype(int)
for y in range(42):
    material='stone'if y<11 else ('andesite'if y in (13,17)else 'stone'if y<20 else 'dirt')
    V[:,:,y]=np.where(height>=y,mid(material),0)
for x in range(W):
 for z in range(D):
    y=int(height[x,z])
    cell(x,y,z,'grass_block'if (x*17+z*11)%9 else 'coarse_dirt')

def terrace_wall(x0,z0,x1,z1,y,face='north'):
    # Retainers have grounded visible stone base, wall cap and intermittent repair.
    for x in range(x0,x1+1):
     for z in range(z0,z1+1):
        bottom=min(int(height[x,z]),y)-2
        for h in range(max(0,bottom),y+1):cell(x,h,z,'mossy_cobblestone'if (x+z+h)%5==0 else'cobblestone')

# Explicit orthogonal road paths. Stair direction always follows ascending travel.
DIR={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}
def trace(points):
    out=[]
    for a,b in zip(points,points[1:]):
        x,y,z=a;xx,yy,zz=b
        assert x==xx or z==zz,(a,b)
        length=abs(xx-x)+abs(zz-z);assert length>=abs(yy-y)and length>0,(a,b)
        dx=(xx>x)-(xx<x);dz=(zz>z)-(zz<z)
        for n in range(length):
            h=y+round((yy-y)*n/length);q=(x+dx*n,h,z+dz*n)
            if not out or out[-1]!=q:out.append(q)
    out.append(tuple(points[-1]));return out
def way(key,points,mat='coarse_dirt',width=3,stone='cobblestone',terrain=True):
    track=trace(points);routes[key]=track
    for i,(x,y,z)in enumerate(track):
        prev=track[max(i-1,0)];nxt=track[min(i+1,len(track)-1)]
        dx=(nxt[0]-x)or(x-prev[0]);dz=(nxt[2]-z)or(z-prev[2])
        if dx and dz:dx=0
        dx=(dx>0)-(dx<0);dz=(dz>0)-(dz<0)
        facing=DIR.get((dx,dz),'north')
        if y>prev[1]:s=stair(stone,DIR[(x-prev[0],z-prev[2])])
        elif y>nxt[1]:s=stair(stone,DIR[(x-nxt[0],z-nxt[2])])
        else:s=mat
        # Cross-sections width three (one where interior ladder). At turns create
        # a 3x3 landing instead of an isolated diagonal corner.
        if (i>0 and i<len(track)-1 and (x-prev[0],z-prev[2])!=(nxt[0]-x,nxt[2]-z)and prev[1]==y==nxt[1]):
            offsets=[(a,b)for a in range(-width//2+1,width//2+1)for b in range(-width//2+1,width//2+1)]
        else:offsets=[(-dz*d,dx*d)for d in range(-(width//2),width//2+1)]
        for a,b in offsets:
            xx,zz=x+a,z+b
            if not(0<=xx<W and 0<=zz<D):continue
            if terrain:
                old=int(height[xx,zz])
                if old<y:box(xx,max(0,old),zz,xx,y-1,zz,'stone')
                elif old>y:box(xx,y+1,zz,xx,min(H-1,old+3),zz,None)
            material=s if s!=mat else ('packed_mud'if mat=='coarse_dirt'and (xx+zz)%5==0 else mat)
            cell(xx,y,zz,material)
            box(xx,y+1,zz,xx,y+3,zz,None)
    return track

def lowwall(points,y,missing=()):
    line=trace([(x,y,z)for x,z in points])
    for i,(x,_,z)in enumerate(line):
        if i in missing:continue
        cell(x,y,z,'cobblestone');cell(x,y+1,z,'mossy_cobblestone_wall'if i%4!=0 else'cobblestone')
def tree(x,z,base,h,lean=1,dead=True):
    for y in range(base+1,base+h):
        a=x+lean*((y-base)//5);cell(a,y,z,'dark_oak_log')
        if a!=x:cell(a-lean,y,z,'dark_oak_log:axis=x')
    for i,(dx,dz)in enumerate(((-1,0),(1,0),(0,-1),(0,1))):
        b=base+h-2-i%3;a=x+lean*((b-base)//5)
        for j in range(1,4-i%2):
            cell(a+dx*j,b+j//2,z+dz*j,'dark_oak_log:axis=x'if dx else'dark_oak_log:axis=z')
        if not dead:
            box(a+dx*2-1,b+1,z+dz*2-1,a+dx*2+1,b+3,z+dz*2+1,'oak_leaves:persistent=true')
def crate(x,y,z):
    cell(x,y,z,'barrel:facing=up')
def bench(x0,x1,y,z,face='north'):
    for x in range(x0,x1+1):cell(x,y,z,stair('spruce',face))
def plank_wall(x0,z0,x1,z1,y,top):
    # Local framing operation, not a generic building envelope.
    for x in range(x0,x1+1):
     for z in range(z0,z1+1):
        if x in (x0,x1)or z in(z0,z1):
            for h in range(y+1,top+1):cell(x,h,z,'light_gray_terracotta'if (x+z+h)%7 else'white_terracotta')
    for x,z in ((x0,z0),(x1,z0),(x0,z1),(x1,z1)):post(x,z,y+1,top)
def window(x,y,z,axis='x',board=False):
    # Two adjacent cells, actual 2-high framed opening or deliberate boardwork.
    dx,dz=(1,0)if axis=='x'else(0,1)
    for a in (0,1):
      for b in (0,1):cell(x+dx*a,y+b,z+dz*a,'spruce_planks'if board else'glass_pane')
    if axis=='x':beam_x(x-1,x+2,y-1,z);beam_x(x-1,x+2,y+2,z)
    else:beam_z(x,y-1,z-1,z+2);beam_z(x,y+2,z-1,z+2)
def gable_x(x0,x1,z0,z1,eave,mat='spruce',broken=None):
    # Distinct roof sections deliberately chosen by each building below.
    for x in range(x0-1,x1+2):
        h=eave+min(x-x0+1,x1+1-x)
        for z in range(z0-1,z1+2):
            if broken and broken(x,h,z):continue
            face='east'if x<(x0+x1)/2 else'west'
            cell(x,h,z,stair(mat,face))
            if x==(x0+x1)//2:cell(x,h+1,z,mat+'_slab')
        for z in (z0,z1):
            if x0<=x<=x1:
                for y in range(eave,h):
                    if g(x,y,z)=='air':cell(x,y,z,'spruce_planks')
    # Visible ties land on both eave beams; no floating decorative rafters.
    for z in (z0+1,z1-1,(z0+z1)//2):beam_x(x0,x1,eave-1,z)
def gable_z(x0,x1,z0,z1,eave,mat='dark_oak'):
    for z in range(z0-1,z1+2):
        h=eave+min(z-z0+1,z1+1-z)
        for x in range(x0-1,x1+2):
            cell(x,h,z,stair(mat,'south'if z<(z0+z1)/2 else'north'))
            if z==(z0+z1)//2:cell(x,h+1,z,mat+'_slab')
        for x in(x0,x1):
            if z0<=z<=z1:
                for y in range(eave,h):
                    if g(x,y,z)=='air':cell(x,y,z,'spruce_planks')

# Shared village route is intentionally curved and terraced. Side routes serve
# working yards and retreat, not decorative loops.
way('arrival',[(72,24,143),(72,24,128),(65,24,128),(65,24,111),(70,24,111),(70,24,101),(70,27,92),(74,27,92),(74,27,72),(81,27,72),(81,29,60),(81,29,55),(84,29,55),(84,31,48)])
way('house_lane',[(65,24,114),(59,24,114)])
way('barn_haul',[(70,24,111),(88,24,111),(88,24,114),(91,24,114)])
way('orchard_lane',[(74,27,77),(56,27,77),(56,27,81),(39,27,81)])
way('well_turn',[(74,27,79),(90,27,79)])
way('forge_haul',[(81,27,72),(97,27,72),(97,29,65),(103,29,65)])
way('grain_delivery',[(97,29,65),(97,31,55),(97,31,50),(104,31,50)])
way('ruined_cottage_lane',[(97,31,50),(97,31,39),(126,31,39),(126,31,38)])
way('graveyard_path',[(84,31,22),(84,31,10),(100,31,10),(100,31,19)])
way('east_return',[(97,31,50),(103,31,50),(103,31,20),(100,31,20)])
way('old_escape',[(56,27,77),(56,27,59),(43,27,59),(43,27,40),(43,28,31),(33,28,31),(33,28,17),(33,28,0)])
# Low wall and broken lane flank, not a circular perimeter fence.
lowwall([(44,137),(44,129),(51,129),(51,125)],24,(2,3,6))
lowwall([(77,135),(87,135),(87,125)],24,(4,5,6))
lowwall([(27,100),(27,124),(38,124)],24,(8,9))
lowwall([(129,101),(129,129),(105,129)],24,(18,19,20))
for x,z in [(60,136),(82,132),(52,126),(97,95),(109,93)]:
    tree(x,z,int(height[x,z]),6 if z>120 else 8,1,dead=True)
# Broken evacuation wagon. Wheels/axle sit at road edge, usable supply chest.
box(78,25,130,83,25,134,'spruce_planks');beam_z(79,25,129,135);beam_z(82,25,129,135)
for x in (77,84):
 for z in (130,133):cell(x,25,z,'dark_oak_log:axis=x')
for x in (78,83):post(x,130,26,28);post(x,134,26,27)
beam_x(78,83,28,130);beam_x(78,81,27,134)
for x,z in [(83,135),(84,135),(86,134)]:crate(x,25,z)
stash('road_supply',82,26,132)
# The fallen tree originally pressed two full logs directly over this chest,
# preventing the native chest lid from moving. Retain the same chest/table and
# lean the old trunk onto the adjacent wagon side; the shifted load bridges the
# two-clear-block lid gap, with both old branch ends still attached.
for q,old,new in [((82,27,132),'dark_oak_log','air'),((82,28,132),'dark_oak_log','air'),
                  ((83,26,132),'air','dark_oak_log'),((83,28,132),'air','dark_oak_log'),
                  ((81,29,132),'air','dark_oak_log')]:
    assert g(*q)==old
    cell(*q,new)
role('arrival',[44,24,124,90,34,143],'荒道、旧车与返程方向','瓦解的车轮与未装完货，撤队沿北路离开',[72,25,143],[72,25,136])

# HOME: family farmhouse, real two-wing plan, sleeping loft, pantry escape.
box(42,24,105,59,24,123,'spruce_planks');box(39,24,109,45,24,119,'spruce_planks')
box(42,24,105,59,25,105,'cobblestone');box(42,24,123,59,25,123,'cobblestone')
plank_wall(42,105,59,123,24,30);plank_wall(39,109,45,119,24,28)
box(43,25,106,58,30,122,None);box(40,25,110,44,28,118,None);box(42,25,112,43,28,116,None)
box(59,25,113,59,28,115,None);door(59,25,114,'east',open_=True)
box(39,25,114,39,27,115,None);door(39,25,114,'west',open_=True)
# Offset living wing and real private sleeping loft with a stair opening.
box(44,29,106,56,29,112,'spruce_planks');box(44,29,106,56,30,106,'spruce_fence')
box(44,29,113,46,29,118,'spruce_planks')
for z in range(118,112,-1):
    y=24+(118-z)
    for x in (47,48):
        cell(x,y,z,stair('spruce','north'));box(x,y+1,z,x,y+3,z,None)
box(47,29,106,53,29,112,'spruce_planks');box(47,30,106,53,30,107,'spruce_fence')
bed(51,30,108,'north','red');bed(54,30,108,'north','white')
cell(55,30,108,'barrel');cell(50,30,109,'bookshelf');cell(52,30,108,'spruce_planks');light(52,31,108)
box(52,25,108,54,25,109,'spruce_planks');bench(51,54,25,107)
cell(56,25,119,'furnace:facing=west');cell(56,26,119,'smoker:facing=west');cell(55,25,120,'crafting_table')
post(57,120,25,36,'cobblestone');post(58,120,25,36,'cobblestone')
for x,z in [(40,111),(40,117),(44,110)]:crate(x,25,z)
stash('home_luggage',44,25,108);stash('loft_belongings',55,30,110)
window(46,27,105,board=True);window(53,27,105);window(59,27,117,axis='z');window(46,27,123,board=True);window(39,26,110,axis='z')
gable_x(42,59,105,123,31,'spruce',broken=lambda x,y,z:x<=44 and z>=121)
# Header transfers the one existing beam across the real staircase opening.
box(47,30,114,48,30,114,None);beam_z(46,30,113,115);beam_z(49,30,113,115);beam_x(46,49,32,114)
# kitchen projection has different roof cross-section, a low shed, not a repeat gable.
for x in range(38,46):
 for z in range(108,121):cell(x,29+(x-38)//3,z,stair('dark_oak','east'))
beam_z(39,28,109,119)
for x,z in [(41,123),(42,124),(44,124)]:cell(x,25,z,'spruce_log:axis=x')
role('farmhouse',[38,24,104,60,42,124],'居住两翼、真实阁楼卧房、后厨储藏','撤离时卧房行李未取，朝后门搬运；湿檐后角由梁腐朽局部坍漏',[59,25,114],[39,25,114])
routes['home_loft']=[(47,24+(118-z),z)for z in range(118,112,-1)]+[(47,29,112)]
site('home_ghost','red_clad_ghost',52,25,115,'farmhouse','从被遗弃桌椅间绕出，玩家可退回前门或后厨')

# BARN: load-through work building, open cattle stalls, high loft and protected hay ladder.
box(91,24,105,120,24,123,'packed_mud');box(91,25,105,120,25,105,'cobblestone')
for x in (91,98,106,113,120):
 for z in (105,123):post(x,z,25,34);cell(x,24,z,'cobblestone');beam_z(x,31,105,123);beam_z(x,34,105,123)
for z in (105,123):
    beam_x(91,120,30,z)
    for x in range(91,121):
      if (x<98 or x>112)and x not in(91,98,106,113,120):
       box(x,26,z,x,29,z,'spruce_planks')
for x in (98,106,113):
    beam_x(x-4,x+3,33,107);beam_x(x-4,x+3,33,121)
# Broad cargo route and lower livestock bays; different transparent/open silhouette.
box(91,25,112,91,29,116,None);box(120,25,112,120,29,116,None)
for x in range(97,116,6):
 for z in (106,117):
    box(x,25,z,x,25,z+4,'spruce_fence');cell(x+1,25,z+1,'hay_block')
    cell(x+2,25,z+2,'cauldron')
box(94,30,106,119,30,110,'spruce_planks');box(94,30,118,119,30,122,'spruce_planks')
for x in range(94,120):
    if x not in (101,102):cell(x,31,111,'spruce_fence')
    cell(x,31,117,'spruce_fence')
# Loading loft reached by low-slope actual staircase; reserve upper landing.
for z in range(117,110,-1):
    y=24+117-z
    for x in (101,102):
        cell(x,y,z,stair('spruce','north'));box(x,y+1,z,x,y+3,z,None)
box(101,30,109,102,30,110,'spruce_planks');box(101,31,109,102,33,110,None)
for x,z in [(95,108),(96,108),(115,121),(116,121),(117,120)]:box(x,31,z,x,32,z,'hay_block')
beam_z(108,34,108,119);post(108,111,31,33,'chain');cell(108,30,111,'grindstone')
stash('barn_tools',94,25,108,'barrel:facing=up');stash('hayloft',118,31,109,'barrel:facing=up')
gable_z(91,120,105,123,35,'spruce')
# East low lean-to shelter remains open for hay loading (roof not another barn).
for x in (121,128):
 for z in (107,120):post(x,z,25,29);cell(x,24,z,'cobblestone')
for x in range(120,130):
 for z in range(106,122):cell(x,31-(x-120)//4,z,stair('dark_oak','west'))
beam_z(128,28,107,120)
role('barn',[90,24,104,130,47,124],'贯通装卸通道、真实谷仓阁楼和畜栏','草料拖向出口，东侧皮带断，北面围栏断口',[91,25,114],[120,25,114])
routes['barn_loft']=[(101,24+117-z,z)for z in range(117,110,-1)]+[(101,30,110)]
site('barn_dog','corpse_dog',110,25,114,'barn','装卸直线冲刺，侧栏掩护和东西双门撤退')

# Orchard: terraced communal planting, irrigation trench and roofless fence corner.
lowwall([(22,57),(22,90),(36,90)],27,(17,18,19))
lowwall([(22,57),(57,57),(57,66)],27,(19,20,21,22))
for x,z in [(28,63),(38,63),(48,63),(28,72),(42,72),(51,69),(44,87),(30,92)]:
    tree(x,z,27,5,1,dead=(x+z)%3==0)
for z in range(60,74):
    box(53,26,z,54,27,z,None);cell(53,25,z,'coarse_dirt');cell(54,25,z,'dirt')
# Broken picking shed, not a duplicate house: soil floor, posts, low one-sided roof.
box(26,27,77,39,27,89,'packed_mud')
for x in (26,39):
 for z in(77,89):post(x,z,28,31)
beam_z(26,31,77,89);beam_z(39,31,77,89)
for x in range(25,41):
 for z in range(76,91):
    if x<29 and z<81:continue
    cell(x,max(31,32-(x-25)//5),z,stair('spruce','west'))
beam_x(26,39,30,89)
for x,z in[(27,78),(28,78),(29,79),(36,86)]:crate(x,28,z)
stash('orchard_tools',28,28,86,'barrel:facing=up')
role('orchard',[21,24,54,59,38,93],'果园、采摘棚与排水沟；通向背村撤离','果篮集中在棚边，枯树根侵入排水沟，靠外墙撞开',[39,28,81],[43,28,59])
site('orchard_wendigo','wendigo',46,28,61,'orchard','高体型生物在树冠间出现，避难可沿矮墙或村巷撤退')

# Common WELL: dry masonry shaft and windlass, a real hidden second refuge exit.
# Deck follows the old square; access opening faces the abandoned granary lane.
box(80,14,83,85,27,89,'cobblestone')
box(82,15,84,84,27,88,None)
for x in range(80,86):
 for z in range(83,90):
    if x in (80,85)or z in(83,89):
        if (x,z)!=(84,89):cell(x,28,z,'mossy_cobblestone_wall')
for y in range(15,29):
    cell(85,y,86,'cobblestone');cell(84,y,86,'ladder:facing=west')
box(84,27,89,84,27,90,'cobblestone');box(84,28,89,84,30,90,None)
for x in (80,85):post(x,85,28,33)
beam_x(80,85,33,85)
beam_x(81,84,32,86);cell(82,31,86,'chain');cell(82,30,86,'chain')
for x in (79,86):
    cell(x,28,84,stair('spruce','north'))
stash('well_cache',79,28,84,'barrel:facing=up')
role('well',[78,14,82,86,34,90],'枯井、木轴与真正地下返程梯','担水桶留在石井圈，井底干涸；避难者后来修出贴壁梯',[84,28,89],[84,15,86])
# Well-side paths deliberately avoid the open shaft.
way('well_approach',[(74,27,90),(78,27,90),(84,27,90),(84,27,89)],'coarse_dirt',1)
# Storehouse forecourt branches around, rather than through, well.
way('scribe_lane',[(70,27,92),(66,27,92),(66,27,94),(62,27,94)],'coarse_dirt',3)

# SCRIBE COTTAGE: public map room and low private rear alcove, not another farmhouse loft.
box(48,27,86,62,27,100,'spruce_planks')
for x,z in ((48,86),(62,86),(48,100),(62,100),(54,86),(54,100)):
    post(x,z,28,32);cell(x,27,z,'cobblestone')
for x in range(49,62):
 for z in(86,100):
    box(x,28,z,x,31,z,'light_gray_terracotta')
for z in range(87,100):
 for x in(48,62):box(x,28,z,x,31,z,'white_terracotta')
box(62,28,93,62,30,95,None);door(62,28,94,'east',open_=True)
# Wall recess and desk behind screen, rear household alcove with lower lean-to roof.
box(48,27,90,52,27,98,'spruce_planks');box(48,28,91,48,30,97,None)
for z in (90,98):box(44,28,z,49,30,z,'spruce_planks')
post(44,90,28,31);post(44,98,28,31);box(44,28,91,44,30,97,'light_gray_terracotta')
box(44,27,90,49,27,98,'spruce_planks')
for x in range(43,50):
 for z in range(89,100):cell(x,31+(x-43)//3,z,stair('dark_oak','east'))
bed(46,28,94,'north','white');cell(45,28,92,'barrel');cell(47,28,97,'bookshelf')
for x in range(50,54):cell(x,28,88,'bookshelf')
cell(56,28,88,'cartography_table');cell(55,28,89,'lectern:facing=south')
box(55,28,91,56,28,91,'spruce_planks');cell(55,29,91,'flower_pot')
window(53,29,100,board=True);window(62,29,88,axis='z');window(57,29,86)
cell(58,29,86,'spruce_planks');actors.append(dict(type='minecraft:item_frame',block=[58,29,87],facing='south',item=None,role='old cartographer neutral display frame'))
stash('cartographer_cache',58,28,89)
gable_z(48,62,86,100,33,'spruce')
cell(57,28,92,'spruce_planks');light(57,29,92);cell(61,30,94,'spruce_wall_sign:facing=west')
markers.update(entry=[72,25,142],sign=[61,30,94],lectern=[55,28,89],frame=[58,29,87],cartographer_cache=[58,28,89],west_pier=[65,24,128],east_pier=[78,24,136])
role('cartographer',[43,27,85,63,42,101],'实地图桌、公用书架和独立居住寝位','书桌迁移方向指向村北，生活床铺仍留，门板打开',[62,28,94],[70,27,94])

# SMITHY: work pit, fireproof hearth, long open lean-to and actual smoke shaft.
box(103,29,57,124,29,74,'stone')
for x in(103,111,124):
 for z in(57,74):cell(x,29,z,'cobblestone');post(x,z,30,35)
beam_z(103,35,57,74);beam_z(124,34,57,74)
box(103,30,57,124,33,57,'cobblestone');box(124,30,58,124,33,74,'cobblestone')
# Open frontage for horses/tools, forge furnace and chimney physically positioned at rear.
box(103,30,63,103,33,68,None)
box(117,30,59,122,32,64,'stone_bricks')
cell(119,31,64,'blast_furnace:facing=south');cell(120,31,64,'furnace:facing=south')
box(118,33,59,121,39,61,'stone_bricks');box(119,39,60,120,39,60,None)
for x in range(116,123):cell(x,29,65,'polished_andesite')
cell(115,30,65,'anvil');cell(115,30,68,'smithing_table');cell(116,30,69,'cauldron')
box(108,30,60,111,30,60,'spruce_planks');cell(108,31,60,'grindstone');cell(110,31,60,'flower_pot')
for x in range(105,114):cell(x,30,72,'spruce_planks')
stash('forge_cache',110,31,72,'barrel:facing=up')
for x in range(102,126):
 for z in range(56,76):
    y=36-(x-102)//7
    if 118<=x<=121 and 59<=z<=61:continue
    cell(x,y,z,stair('dark_oak','west'))
for z in(59,72):beam_x(103,124,34,z)
role('smithy',[102,29,56,125,40,75],'铁工修补、钳具、真实炉口和炉烟出口','炉前灰渣仍在，撤离时丢下修理台和未完成的工具',[103,30,65],[97,30,65])
site('forge_hag','night_hag',113,30,66,'smithy','在长工台和炉旁施术，门口可以侧退')

# GRAIN STORE: raised dry floor, loading porch and distinct cross-gable loft.
box(104,31,40,120,31,54,'cobblestone')
box(105,32,41,119,32,53,'spruce_planks')
for x in(104,120):
 for z in(40,54):post(x,z,32,37)
for z in(40,54):
 box(104,32,z,120,36,z,'spruce_planks')
for x in(104,120):box(x,32,40,x,36,54,'spruce_planks')
for z in (49,50,51):
    box(104,32,z,105,35,z,None);cell(103,31,z,stair('spruce','east'))
box(106,33,41,119,36,53,None)
for x,z in[(108,42),(111,42),(114,42),(117,42),(117,53)]:
    box(x,33,z,x,34,z,'hay_block')
for x in(106,107,108):cell(x,33,53,'barrel')
stash('grain_supplies',118,33,51,'barrel:facing=up')
beam_x(104,120,37,47)
gable_x(104,120,40,54,38,'dark_oak')
for x in(104,105):
 for z in (46,53):post(x,z,32,35)
for z in (46,53):beam_x(102,105,35,z)
beam_z(102,35,46,53);box(102,36,45,104,36,54,'spruce_slab')
role('grain_store',[102,31,39,121,48,55],'抬升干燥粮仓、装货台和分仓货物','散落麦秸与未搬粮垛沿装货门，仓背板封堵',[103,32,50],[97,32,50])
site('grain_mimic','mimic',111,33,49,'grain_store','站在粮箱背后，宽卸货口提供后退空间')

# SHELTER HOUSE: low communal pantry built into the slope. Internal stair throat
# follows a genuine two-way descending stair beneath the village.
box(91,27,77,106,27,94,'mossy_cobblestone')
for x in(91,106):
 for z in(77,94):post(x,z,28,33)
for z in(77,94):box(91,28,z,106,32,z,'mossy_cobblestone')
for x in(91,106):box(x,28,77,x,32,94,'mossy_cobblestone')
box(92,28,78,105,32,93,None);box(91,28,78,91,31,80,None);door(91,28,79,'west',open_=True)
for z in (82,88):box(91,30,z,91,31,z+1,'spruce_planks')
for x in range(91,107):
 for z in range(76,96):cell(x,34+min(3,(x-91)//4),z,stair('spruce','east'))
beam_z(91,33,77,94);beam_z(106,36,77,94)
for x,z in[(92,78),(92,82),(92,86),(92,89),(103,79),(104,81)]:crate(x,28,z)
stash('shelter_supplies',92,28,92)
# Dragged luggage on one flank leaves the actual 3-wide stair throat visible.
for x,z in[(102,87),(103,88),(104,88)]:cell(x,28,z,'barrel')
cell(102,28,91,'white_carpet');cell(104,28,92,'red_carpet')
post(96,93,28,31);post(100,92,28,31);beam_z(96,31,92,93)
beam_x(96,100,31,92)
light(96,30,92,True)
way('shelter_inside',[(91,27,79),(94,27,79),(94,27,92),(98,27,92)],'mossy_cobblestone',1,terrain=False)
# Stairs descend north (the higher orientation is south).
st=[]
for z in range(92,78,-1):
    y=27-(92-z);st.append((98,y,z))
    for x in (97,98,99):
        cell(x,y,z,stair('stone_brick','south')if z<92 else'mossy_cobblestone')
        box(x,y+1,z,x,y+3,z,None)
    for x in(96,100):
        if z<92 or x==100:box(x,y,z,x,y+3,z,'stone_bricks')
    if y<=22:box(96,y+4,z,100,y+4,z,'stone_bricks')
routes['shelter_descent']=st
door(91,28,79,'west',open_=True)
role('shelter_house',[91,14,77,107,38,95],'公共物资棚、避难地窖主梯','搬运路线集中于地窖口，纸箱和行李堆在扶手外',[91,28,79],[98,15,79])

# REFUGE: irregular joined rooms, wet-wall history and true alternate exits.
# Full stone skin, then carve the exact inhabited L plan. Ceiling remains beneath
# native surface; explicit AIR prevents an omitted cavern from becoming terrain.
box(82,13,67,103,19,81,'stone_bricks')
box(82,13,57,95,19,72,'stone_bricks')
box(92,13,58,104,19,69,'stone_bricks')
box(83,15,68,102,18,80,None)
box(83,15,58,94,18,71,None)
box(93,15,59,103,18,68,None)
# Clear actual main stair throat after shell. Other partitions leave circulation.
box(97,15,79,99,18,81,None)
for x,z in [(84,68),(84,74),(84,79),(94,68),(102,67),(102,79),(94,59)]:
    for y in(15,16):cell(x,y,z,'mossy_stone_bricks')
# Two aligned beam bays support the roof and delimit sleeping/rations, not a plain dark box.
for z in(70,76):
    post(85,z,15,18);post(100,z,15,18);beam_x(85,100,18,z)
for x,z in [(87,69),(96,65),(87,77),(100,76)]:
    cell(x,18,z,'spruce_log');light(x,17,z,True,soul=(z==77))
bed(85,15,69,'north','red');bed(87,15,69,'north','white');bed(86,15,75,'north','brown')
cell(84,15,71,'spruce_planks');cell(84,16,71,'flower_pot')
box(100,15,70,101,15,73,'spruce_planks');cell(101,16,71,'flower_pot')
for x,z in[(101,60),(102,60),(101,63),(101,64),(93,59)]:crate(x,15,z)
stash('refuge_rations',101,15,66);stash('refuge_keepsake',84,15,60)
# A damaged barricade faces the church tunnel: avoid central 3-wide evacuation line.
for x in(83,84,85,89,90):cell(x,15,59,'spruce_fence')
for x in(83,84):cell(x,16,59,'spruce_planks')
way('refuge_main',[(98,14,79),(98,14,73),(92,14,73),(92,14,60),(92,14,58)],'stone_bricks',1,terrain=False)
# The stone-shell south lintel retains the real final three lower stair steps.
for z in (79,80,81):
    y=27-(92-z)
    for x in(97,98,99):
        cell(x,y,z,stair('stone_brick','south'));box(x,y+1,z,x,y+3,z,None)
    if z>79:
        for x in(96,100):box(x,y,z,x,y+3,z,'stone_bricks')
# Optional branch to the shaft beneath the dry well. Lined passages preserve the air pocket.
box(83,13,78,86,18,86,'stone_bricks');box(84,15,79,85,17,86,None)
box(83,15,78,86,17,80,None)
way('well_tunnel',[(84,14,78),(84,14,86)],'stone_bricks',1,terrain=False)
# Reset actual ladder/backing through the intentional well mouth.
for y in range(15,29):cell(85,y,86,'cobblestone');cell(84,y,86,'ladder:facing=west')
routes['well_escape']=[(84,y,86)for y in range(14,27)]+[(84,27,87),(84,27,88),(84,27,89)]
for z in(87,88,89):
    cell(84,27,z,'cobblestone');box(84,28,z,84,30,z,None)
# Church connection: low continuous roof and supported floor, not an inexplicable teleporter.
box(90,13,44,94,18,59,'stone_bricks');box(91,15,45,93,17,58,None)
box(91,15,58,93,17,59,None)
way('refuge_to_crypt',[(92,14,58),(92,14,44)],'stone_bricks',3,terrain=False)
for z in(47,53):light(90,16,z,soul=True)
site('refuge_hag','night_hag',99,15,68,'refuge','狭小仓角有预警与遮挡，主走廊可撤退')
site('refuge_watch','lampless_watchman',89,15,63,'refuge','曾经的避难值守区，玩家可退回棚内')
role('refuge',[82,13,44,104,19,86],'避难长室、睡铺配给和两条独立返程','地下急救、拆箱和临时挡门有一致撤离方向；井路后凿',[98,15,79],[92,15,44])

# CRYPT AND EAST RETURN: optional real iron gate, never blocks main route.
box(86,13,35,101,19,45,'stone_bricks');box(87,15,36,100,18,44,None);box(91,15,45,93,17,45,None)
box(81,13,36,86,19,42,'mossy_stone_bricks');box(82,15,37,85,18,41,None)
box(86,15,39,86,16,39,None);door(86,15,39,'east','iron',False)
markers['grave_gate']=[86,15,39]
stash('crypt_relic',83,15,38);cell(84,18,40,'spruce_log');light(84,17,40,True,True)
for x,z in[(88,37),(90,37),(94,37),(96,37)]:
    box(x,15,z,x,15,z+2,'stone_bricks');cell(x,16,z,'stone_brick_slab')
way('crypt_main',[(92,14,44),(99,14,44),(99,14,43)],'stone_bricks',1,terrain=False)
# East of the nave, the 3-wide ascending route has a real exterior landing.
ret=[]
for z in range(43,25,-1):
    y=14+(43-z);ret.append((99,y,z))
    for x in(98,99,100):
        cell(x,y,z,stair('stone_brick','north')if z<43 else'stone_bricks')
        box(x,y+1,z,x,y+3,z,None)
    for x in(97,101):box(x,y,z,x,y+2,z,'mossy_stone_bricks')
    if y<=25:box(97,y+4,z,101,y+4,z,'stone_bricks')
routes['east_crypt_return']=ret
for x in(97,101):post(x,26,32,35,'stone_bricks')
beam_x(97,101,35,26,'stone_bricks')
way('crypt_exit_yard',[(99,31,26),(99,31,20),(100,31,20)],'mossy_cobblestone',1)
site('crypt_coffin','lampless_watchman',95,15,41,'crypt','侧面墓室护卫，直路可从地窖撤回')
role('crypt',[81,13,26,101,35,45],'石砌墓室，选配关键铁门与地面返程','封闭小墓龛与坍坏棺盖，外侧返程沿旧砌石修梯',[92,15,44],[99,32,26])

# CHURCH: high narrow nave, structural buttresses and separately offset, leaning
# bell tower. Ground route crosses nave; tower upper floor is truly accessible.
box(72,31,22,95,31,48,'stone_bricks')
for x in(72,95):box(x,32,22,x,38,48,'mossy_cobblestone')
for z in(22,48):box(72,32,z,95,38,z,'stone_bricks')
box(73,32,23,94,38,47,None)
box(83,32,48,85,36,48,None);door(84,32,48,'south',open_=True)
box(83,32,22,85,35,22,None);door(84,32,22,'north',open_=True)
for z in(27,34,41,46):
    for x in(71,96):
        box(x,31,z,x,35,z,'mossy_stone_bricks')
        cell(x,36,z,stair('stone_brick','east'if x==71 else'west'))
for z in(29,38,44):
 for x in(72,95):
    for y in(35,36):box(x,y,z,x,y,z+1,'white_stained_glass_pane')
    cell(x,37,z,'stone_brick_stairs:facing=north,half=top');cell(x,37,z+1,'stone_brick_stairs:facing=south,half=top')
# Interior two banks of real pews, broad central aisle; several benches pulled to exit.
for z in(29,33,37,41):
    bench(76,81,32,z,'north');bench(87,92,32,z,'north')
# Worn altar platform and distinct lit end, no blocked rear access.
box(77,32,24,81,32,26,'polished_andesite');box(88,32,24,92,32,26,'polished_andesite')
cell(79,33,25,'lectern:facing=south');cell(90,33,25,'candle:candles=3,lit=true')
for x in(76,91):light(x,34,27);cell(x,33,27,'chiseled_stone_bricks')
# Steep church roof gable, broader ridge with structural tie beams and readable eaves.
gable_x(72,95,22,48,39,'spruce',broken=lambda x,y,z:x>=92 and 39<=z<=41)
for z in(25,33,43):
    beam_x(72,95,38,z)
    for x in(74,93):post(x,z,32,38)
for z in (31,39):
    beam_x(72,95,38,z)
    for x in (78,89):box(x,36,z,x,37,z,'chain');light(x,35,z,True)
way('nave_route',[(84,31,48),(84,31,42),(84,31,32),(84,31,23),(84,31,22)],'stone_bricks',1,terrain=False)
door(84,32,48,'south',open_=True);door(84,32,22,'north',open_=True)
# Tower lower stone block, upper 1m shift on timber corbels (lean reads in silhouette).
box(65,31,33,72,42,42,'stone_bricks');box(66,32,34,71,41,41,None)
box(72,32,36,72,35,38,None);box(71,32,36,71,35,38,None)
box(67,42,34,73,42,41,'spruce_planks');box(68,43,35,72,47,40,None)
for x in(66,73):
 for z in(33,42):post(x,z,43,47);cell(x,42,z,'spruce_planks')
for x in(66,73):
 for z in range(34,42):cell(x,43,z,'spruce_fence')
for z in(33,42):
 for x in range(67,73):cell(x,43,z,'spruce_fence')
for z in(34,37,40):beam_x(65,73,41,z);beam_x(66,73,47,z)
# One shifted support corbel on east side, stone footing remains original lower.
for z in(34,37,40):cell(73,42,z,stair('stone_brick','west',True));cell(66,41,z,'spruce_log:axis=x')
# True backed ladder; explicit clear shaft through the upper deck, real arrival.
for y in range(32,44):
    cell(67,y,37,'stone_bricks');cell(68,y,37,'ladder:facing=east')
box(68,42,37,68,43,37,None);cell(68,42,37,'ladder:facing=east');cell(68,43,37,'ladder:facing=east')
cell(67,43,37,'stone_bricks')
for q in ((68,42,38),(69,42,38),(70,42,38)):cell(*q,'spruce_planks')
box(68,43,38,70,45,38,None)
# Bell hangs directly below beam; source accessible on the platform.
beam_x(66,73,46,39);cell(70,45,39,'bell:attachment=ceiling,facing=south')
markers['bell']=[70,45,39]
# Narrow roof cap stepped upward with offset eastern ridge.
for r in range(4):
    x0=66+r;x1=73-r;z0=33+r;z1=42-r;y=48+r
    if x0>x1 or z0>z1:break
    for x in range(x0,x1+1):
        cell(x,y,z0,'dark_oak_planks');cell(x,y,z1,'dark_oak_planks')
    for z in range(z0,z1+1):
        cell(x0,y,z,'dark_oak_planks');cell(x1,y,z,'dark_oak_planks')
cell(69,52,37,'spruce_fence');cell(69,53,37,'chain')
# Interior tower connection from nave side: controlled threshold and ground landing.
way('tower_entry',[(76,31,37),(72,31,37),(69,31,37),(68,31,37)],'stone_bricks',1,terrain=False)
for y in range(32,44):cell(68,y,37,'ladder:facing=east')
routes['bell_climb']=[(68,y,37)for y in range(31,43)]+[(68,42,38),(69,42,38),(70,42,38)]
role('church',[65,31,21,96,54,49],'狭高石中殿、偏置倾斜钟楼与真实钟层','破窗、挪动长椅形成避难方向；偏移上塔由旧梁托住',[84,32,48],[84,32,22])
site('chapel_wraith','shriek_wraith',88,32,32,'church','修道院纵向声道与侧排长椅提供预警和掩护')
site('bell_keeper','bell_keeper',70,43,38,'church','实体钟层守卫，梯口可退，不强制坠落')

# CEMETERY: differentiated headstones in plots, not a grid of identical graves.
lowwall([(60,21),(60,7),(101,7),(106,7),(106,12),(106,20)],31,(8,9,20,21,32,33,41))
for x,z,y,style in [(66,12,31,0),(70,15,31,1),(75,9,31,2),(80,16,31,0),(90,13,31,1),(95,15,31,2),(98,9,31,0),(63,18,31,2)]:
    box(x,y,z,x+1,y,z+2,'coarse_dirt')
    if style==0:cell(x,y+1,z,'mossy_cobblestone_wall');cell(x+1,y+1,z,'cobblestone_slab')
    elif style==1:cell(x,y+1,z,'chiseled_stone_bricks');cell(x,y+2,z,'stone_brick_slab')
    else:cell(x,y+1,z,'cobblestone_wall');cell(x,y+2,z,'cobblestone_wall');cell(x,y+3,z,'stone_brick_slab')
for x,z in[(61,8),(104,10),(94,20)]:tree(x,z,31,7,-1,True)
stash('cemetery_ward',95,32,17,'barrel:facing=up')
site('grave_coffin','shriek_wraith',93,32,12,'cemetery','老墓碑遮挡与东北缺墙提供绕开路线')
role('cemetery',[59,31,6,107,42,22],'顺坡墓碑、家族墓区及真实后门道路','不同年代墓碑由苔石和旧石砖区分，边墙破口指向撤离',[84,32,22],[100,32,10])

# RUINED COTTAGE: breach faces retreat direction, fallen rafters connect wall and ground.
box(113,31,22,131,31,38,'spruce_planks')
for x,z in((113,22),(131,22),(113,38),(131,38)):post(x,z,32,36)
for x in range(113,132):
    box(x,32,22,x,35,22,'light_gray_terracotta')
    if x<124:box(x,32,38,x,35,38,'white_terracotta')
for z in range(23,38):
    box(113,32,z,113,35,z,'spruce_planks')
    if z<32:box(131,32,z,131,35,z,'light_gray_terracotta')
box(125,32,38,127,34,38,None)
for x in range(125,130):
    cell(x,32,36,'spruce_planks');cell(x,33,37,'spruce_stairs:facing=north')
# Ridge surviving west section; failed southeast joints and supported fallen ends.
gable_z(113,131,22,38,37,'spruce')
box(125,36,32,132,46,39,None)
beam_z(123,35,32,38);beam_x(123,128,34,36)
for x,z,y in [(124,36,33),(125,36,32),(127,35,33),(128,35,32)]:
    cell(x,y,z,'spruce_log:axis=x')
bed(116,32,24,'north','white');cell(118,32,25,'barrel');cell(119,32,34,'crafting_table')
stash('evacuation_luggage',122,32,33);cell(121,32,34,'red_carpet')
window(115,34,22,board=True);window(113,34,29,axis='z')
role('ruined_cottage',[112,31,21,132,47,39],'住宅与东侧开放撤离破口','屋角外倒，墙脚掉落梁与窗板，搬家行李仍散落在出口边',[126,32,38],[126,32,38])
site('ruin_werewolf','werewolf',129,32,30,'ruined_cottage','破墙可进入也能撤退，保留围猎空间')

# North-west retreat / abandoned field: low stone partitions and original
# trail continue to boundary, no giant empty decorative lot.
for x,z in[(29,16),(39,19),(30,37),(38,8),(55,27)]:
    tree(x,z,int(height[x,z]),7,-1,True)
lowwall([(27,32),(27,10),(40,10)],28,(6,7,8,20,21,27,28,29))
for x,z in[(29,12),(36,16),(32,18)]:
    cell(x,29,z,'barrel:facing=up')
role('evacuation_path',[24,24,0,59,38,60],'顺旧果园和外墙的备用返程','本地村民从低院墙离开，家用桶沿离村方向散落',[43,28,59],[33,29,0])
markers['return_side']=[33,29,0];markers['refuge_main']=[98,28,92];markers['refuge_exit']=[99,32,26];markers['well_exit']=[84,28,89]

# The approach junctions retain the actual final ascending tread instead of a
# crossing lane flattening it. The well's top handoff is deliberately a ladder.
for x,y,z,face in ((70,27,93,'north'),(97,29,66,'north'),(98,27,92,'south'),(99,31,26,'north')):
    cell(x,y,z,stair('cobblestone',face))
# The existing native grave-key interaction authenticates the chiseled sill,
# exact two iron-door halves and west direction. The main return stays separate.
cell(86,14,39,'chiseled_stone_bricks')
door(86,15,39,'west','iron',False)

# Exact original interaction anchors, with a real sturdy wall behind the notice.
cell(61,30,94,None);cell(61,30,92,'spruce_wall_sign:facing=west')
markers['sign']=[61,30,92]
# Optional native one-shot cage in the smithy's open work bay. The complete
# 6×6 floor is physically supported, three clear head cells and an open approach.
box(105,29,63,110,29,68,'mossy_cobblestone')
cell(108,30,66,'spawner')
markers.update(forge_cage=[108,30,66],forge_anvil=[115,30,65],forge_room_min=[105,30,63],forge_room_max=[110,30,68])

# Independent source-eye review: the south-facing nave read as a large blank
# gray shell. Put the load path into the actual facade: a grounded projecting
# plinth interrupted by the doorway, paired narrow recessed windows and
# supported stone hoods. The repair on the left window faces the old evacuation
# lane; the central source entry and all three lane cells remain untouched.
for x0,x1 in ((73,80),(88,94)):
    box(x0,31,49,x1,32,49,'mossy_stone_bricks')
for x in (75,80,88,93):
    box(x,31,49,x,36,49,'stone_bricks')
    cell(x,37,49,stair('stone_brick','north'))
for x in (77,90):
    box(x,34,48,x+1,36,48,'white_stained_glass_pane')
    box(x-1,33,49,x+2,33,49,'chiseled_stone_bricks')
    box(x-1,37,49,x+2,37,49,'stone_bricks')
    cell(x,38,49,stair('stone_brick','north'))
    cell(x+1,38,49,stair('stone_brick','north'))
# Broken west aperture was boarded from the inside, visible original glass
# survives above and the church-door central approach is entirely clear.
cell(77,34,48,'spruce_planks');cell(77,35,48,'spruce_planks')
cell(78,34,48,'air')
# East and west nave walls gain deeper weathered sill/jamb reveals, preserving
# actual tower approach and exterior pedestrian lane.
for x,side in ((72,-1),(95,1)):
    ox=x+side
    for z in (29,44):
        if side==-1 and z==44:continue # lower bell-tower junction and route
        for zz in (z-1,z+2):
            box(ox,31,zz,ox,36,zz,'mossy_stone_bricks')
        box(ox,33,z,ox,33,z+1,'stone_bricks')
        box(ox,37,z,ox,37,z+1,'stone_bricks')
        cell(ox,38,z,stair('stone_brick','east' if side==-1 else 'west'))
        cell(ox,38,z+1,stair('stone_brick','east' if side==-1 else 'west'))
# Retreat traces: a dropped stretcher-like bedding pair and moved bench
# fragments lie beside, never across, the real centered nave route.
cell(81,32,46,'white_wool');cell(81,32,45,'white_wool')
cell(80,32,46,'spruce_slab');cell(89,32,46,'spruce_stairs:facing=west')
cell(90,32,46,'spruce_slab');cell(89,32,45,'brown_carpet')

# Refuge room closer eye: three distinct real living functions. West rear
# sleeping alcove receives paired actual beds and low separation, not more
# treasure. East stores existing empty ration containers and a sturdy shelf.
bed(88,15,77,'north','white')
bed(90,15,77,'north','brown')
for z in (76,77,78):cell(91,15,z,'spruce_fence')
cell(87,15,79,'barrel:facing=up');cell(89,15,79,'spruce_planks')
cell(89,16,79,'flower_pot');cell(88,15,78,'red_carpet')
for z in (74,77,78):
    cell(101,15,z,'barrel:facing=up')
    cell(101,16,z,'spruce_planks')
cell(102,15,77,'hay_block');cell(102,15,78,'hay_block')
cell(100,15,72,'crafting_table')
# Actual injured evacuation corner: existing clear transit still approaches
# the crypt tunnel and both ladders; only non-route side room is occupied.
cell(86,15,66,'spruce_planks');cell(86,16,66,'flower_pot')
cell(86,15,65,'barrel:facing=up')
cell(87,15,65,'white_carpet');cell(87,15,66,'white_carpet')

# East stair: old continuous stone sides now record three different repair
# events. No floor/head cell within the full three-wide lane is touched.
# At lower cave shell a genuine oak cross-header bears on both side posts.
for z in (41,36):
    floor=14+43-z
    for x in (97,101):
        cell(x,floor,z,'cobblestone')
        post(x,z,floor+1,floor+3,'stripped_spruce_log')
    beam_x(97,101,floor+4,z,'spruce_log:axis=x')
# Mid-slope failed wall face was refaced in rough stone, and the outer
# staircase portal is strengthened by an asymmetric backed masonry cheek.
for z in (38,39,40):
    y=14+43-z
    cell(97,y,z,'cobblestone');cell(97,y+1,z,'mossy_cobblestone');cell(97,y+2,z,'cobblestone')
    cell(101,y,z,'stone_bricks');cell(101,y+1,z,'chiseled_stone_bricks')
for z in (29,30,31):
    y=14+43-z
    cell(97,y,z,'cobblestone');cell(97,y+1,z,'mossy_cobblestone')
    cell(97,y+2,z,'cobblestone'if z!=30 else'spruce_log:axis=z')
    cell(101,y,z,'stone_bricks');cell(101,y+1,z,'stone_bricks');cell(101,y+2,z,'chiseled_stone_bricks')
# Collapsed upper shoulder lies outside the entire stair and the east return
# lane. It sits on actual solid authored ground and never guards the exit.
for x,z in ((96,28),(96,29)):
    y=14+43-z
    if g(x,y,z)!='air':cell(x,y+1,z,'mossy_cobblestone')

# Append these two native material IDs after the pre-existing scene palette;
# unrelated historical part byte arrays remain exact.
# The two original village archaeology opportunities survived the old village
# NBT. Preserve the same brushable block/table in two real grave-foot deposits,
# with the original mossy bearing and ordinary gravel spoil as visible clues.
for x,z in ((70,17),(98,11)):
    assert g(x,31,z)=='coarse_dirt' and g(x,32,z)==g(x+1,32,z)=='air'
    cell(x,31,z,'mossy_cobblestone');cell(x,32,z,'suspicious_gravel')
    cell(x+1,32,z,'gravel')
    archaeology.append(dict(block=[x,32,z],table='riftstrata:archaeology/village'))
