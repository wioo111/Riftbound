"""Original lost village: terraced rural settlement and connected refugee works.
Coordinates are X,Y,Z; numpy storage is X,Z,Y. This is editable native voxel art,
not a concept picture. Deterministic material and damage decisions follow use and retreat."""
from pathlib import Path
import math,random,json,gzip,hashlib
import numpy as np

W=D=144;H=64
V=np.zeros((W,D,H),dtype=np.uint16);palette=['air'];ids={'air':0}
routes={};roles={};caches=[];encounters=[];markers={};actors=[]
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
way('ruined_cottage_lane',[(112,31,50),(126,31,50),(126,31,38)])
way('graveyard_path',[(84,31,22),(84,31,10),(100,31,10),(100,31,19)])
way('east_return',[(97,31,50),(100,31,50),(100,31,20)])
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
cell(55,30,108,'barrel');cell(50,30,109,'bookshelf');light(52,31,108)
box(52,25,108,54,25,109,'spruce_planks');bench(51,54,25,107)
cell(56,25,119,'furnace:facing=west');cell(56,26,119,'smoker:facing=west');cell(55,25,120,'crafting_table')
post(57,120,25,36,'cobblestone');post(58,120,25,36,'cobblestone')
for x,z in [(40,111),(40,117),(44,110)]:crate(x,25,z)
stash('home_luggage',44,25,108);stash('loft_belongings',55,30,110)
window(46,27,105,board=True);window(53,27,105);window(59,27,117,axis='z');window(46,27,123,board=True);window(39,26,110,axis='z')
gable_x(42,59,105,123,31,'spruce',broken=lambda x,y,z:x<=44 and z>=121)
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
lowwall([(22,57),(57,57),(57,66)],27,(19,20))
for x,z in [(28,63),(38,63),(48,63),(28,72),(42,72),(51,69),(48,84),(30,92)]:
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
    cell(x,32-(x-25)//5,z,stair('spruce','west'))
beam_x(26,39,30,89)
for x,z in[(27,78),(28,78),(29,79),(36,86)]:crate(x,28,z)
stash('orchard_tools',28,28,86,'barrel:facing=up')
role('orchard',[21,24,54,59,38,93],'果园、采摘棚与排水沟；通向背村撤离','果篮集中在棚边，枯树根侵入排水沟，靠外墙撞开',[39,28,81],[43,28,59])
site('orchard_wendigo','wendigo',46,28,61,'orchard','高体型生物在树冠间出现，避难可沿矮墙或村巷撤退')
