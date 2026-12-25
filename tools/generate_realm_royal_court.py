#!/usr/bin/env python3
"""Full native royal precinct source wings, preserving all 16 exact old Jigsaw combinations.
No registry/writer change here. Native survival and rendering must be independently measured.
"""
from pathlib import Path
from itertools import product
from collections import deque
from hashlib import sha256
import argparse,gzip,json
from generate_ancient import Build,value,T
from rework_dungeon_spaces import decoded
from generate_far_rift_village_district import DIRS,BARREL,stairs,reward
from generate_realm_mining_network import Module as MineModule
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata';OUT=D/'structures/reshape/royal_court'
CONTRACT=R/'docs/world/reshape/royal-court-contract.json'
FLOORS={'stone_bricks','mossy_stone_bricks','cracked_stone_bricks','chiseled_stone_bricks','polished_andesite','andesite','deepslate_bricks','deepslate_tiles','polished_deepslate','calcite','smooth_sandstone','cut_sandstone','smooth_red_sandstone','polished_blackstone_bricks','chiseled_polished_blackstone','blackstone','dark_oak_planks','spruce_planks','stone_brick_stairs','deepslate_brick_stairs','dark_oak_stairs','smooth_sandstone_stairs','quartz_block','quartz_pillar','cut_copper','oxidized_cut_copper','gold_block','cobbled_deepslate','cracked_deepslate_bricks','smooth_stone','cobblestone','packed_mud','mud_bricks'}
class Module(MineModule):
 def cache(self,k,x,y,z,table):
  self.put(x,y,z,'barrel',BARREL,{'id':T('minecraft:barrel'),'LootTable':T('riftstrata:chests/wilderness/reshape_court_'+table)});self.caches[k]=(x,y,z)
 def step(self,x,y,z,n='stone_bricks',f=None):
  self.put(x,y,z,n,stairs(f)if f else None);self.put(x,y-1,z,'stone_bricks')
  for i in (1,2,3,4):self.put(x,y+i,z,'air')
 def encode(self):
  coords=list(self.cells);lo=tuple(min(v[i]for v in coords)for i in range(3));hi=tuple(max(v[i]for v in coords)for i in range(3));size=tuple(b-a+1 for a,b in zip(lo,hi));b=Build(size)
  for q,(n,p,be)in self.cells.items():b.put(*(v-a for v,a in zip(q,lo)),n,p,be)
  for m,p in self.actors:
   q=tuple(v-a for v,a in zip(p,lo));b.entity('riftstrata:'+m,(q[0]+.5,q[1],q[2]+.5),q)
  raw=gzip.compress(b'\x0a\x00\x00'+value(10,b.to_data()),compresslevel=9,mtime=0)
  return raw,dict(asset='riftstrata:reshape/royal_court/'+self.name,offset=lo,size=size,rows=len(self.cells),actors=[{'id':'riftstrata:'+m,'feet':p}for m,p in self.actors],caches=self.caches,nodes=self.nodes,sha256=sha256(raw).hexdigest(),rawSha256=sha256(gzip.decompress(raw)).hexdigest())
def gate(x,y,z,dx,dz,width=5):
 return {(x-dz*b,y+h,z+dx*b)for b in range(-width//2+1,width//2+1)for h in (1,2,3,4)}
def chamfer(x0,x1,z0,z1,r=5):
 return {(x,z)for x in range(x0,x1+1)for z in range(z0,z1+1)if min(x-x0,x1-x)+min(z-z0,z1-z)>=r}
def shell(m,pts,bottom,roof,opens,wall,base,trim,curve=False):
 edge={p for p in pts if any((p[0]+dx,p[1]+dz)not in pts for dx,dz in DIRS)}
 depths={p:0 for p in edge};q=deque(edge)
 while q:
  p=q.popleft()
  for dx,dz in DIRS:
   n=p[0]+dx,p[1]+dz
   if n in pts and n not in depths:depths[n]=depths[p]+1;q.append(n)
 heights={p:roof-max(0,5-depths[p]//2) if curve else roof for p in pts}
 for x,z in pts:
  boundary=(x,z)in edge;h=heights[x,z]
  # Real stepped stone vault: every higher roof shoulder closes down to
  # adjacent lower roof, so ordinary natural water cannot enter by gaps.
  shoulder=min([h,*[heights[(x+dx,z+dz)] for dx,dz in DIRS if (x+dx,z+dz)in heights]])
  for y in range(bottom,h+1):
   if y==bottom:n=base
   elif y>=shoulder:n=trim
   elif boundary and (x,y,z)not in opens:n=trim if y in (bottom+1,h-1)or (x+z)%9==0 else wall
   else:n='air'
   m.put(x,y,z,n)
def slab(m,pts,y,mat='stone_bricks'):
 for x,z in pts:m.step(x,y,z,mat)
def deck(m,x0,x1,z0,z1,y,mat='stone_bricks'):
 slab(m,product(range(x0,x1+1),range(z0,z1+1)),y,mat)
def ramp(m,a,b,ya,yb,width=5,mat='stone_brick_stairs'):
 ax,az=a;bx,bz=b;assert (ax==bx)!=(az==bz);dx=(bx>ax)-(bx<ax);dz=(bz>az)-(bz<az);n=abs(bx-ax)+abs(bz-az)+1;assert n>=abs(yb-ya)+1
 d=(yb>ya)-(yb<ya);f={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[(dx if d>=0 else -dx,dz if d>=0 else -dz)]
 for i in range(n):
  for lane in range(-(width//2),width//2+1):
   x=ax+i*dx-dz*lane;z=az+i*dz+dx*lane;y=ya+d*min(i,abs(yb-ya));m.step(x,y,z,mat if i<abs(yb-ya)else'stone_bricks',f if i<abs(yb-ya)else None)
def passage(name,a,b,y0,y1,width=5,roof=True):
 m=Module(name);ramp(m,a,b,y0,y1,width);dx=(b[0]>a[0])-(b[0]<a[0]);dz=(b[1]>a[1])-(b[1]<a[1]);d=(y1>y0)-(y1<y0)
 n=abs(b[0]-a[0])+abs(b[1]-a[1])+1
 for i in range(n):
  x,z=a[0]+i*dx,a[1]+i*dz;y=y0+d*min(i,abs(y1-y0))
  if width==3 and not roof:continue
  for l in (-width//2-1,width//2+1):
   if width%2:l=(-width//2 if l<0 else width//2+1)
   u,v=x-dz*l,z+dx*l
   for h in range(5):m.put(u,y+h,v,'stone_bricks'if i%7 else'chiseled_stone_bricks')
  if roof:
   for l in range(-width//2+1,width//2+1):m.put(x-dz*l,y+5,z+dx*l,'stone_bricks')
 m.node('entry',a[0],y0+1,a[1]);m.node('exit',b[0],y1+1,b[1]);return m
def pillar(m,x,z,y0,y1,base,shaft,cap,size=1):
 for dx,dz in product(range(-size,size+1),repeat=2):
  if abs(dx)+abs(dz)>size+1:continue
  m.put(x+dx,y0,z+dz,base);m.put(x+dx,y1,z+dz,cap)
 for y in range(y0+1,y1):
  for dx,dz in product(range(-size+1,size),repeat=2):m.put(x+dx,y,z+dz,shaft)
def trim_floor(m,pts,y,mat,accent,center,spacing):
 for x,z in pts:
  if (x-center[0])%spacing==0 or (z-center[1])%spacing==0:m.put(x,y,z,accent)
  else:m.put(x,y,z,mat)
def native(m,name,x,y,z):
 m.actor(name,x,y,z)
 # Court Guards really need 1.45×3m; assert clear 3×3 footprint and four head
 # cells later rather than inventing humanoid standard geometry.
 m.node('resident_'+name+str((x,z)),x,y,z)
def rotunda():
 m=Module('processional_rotunda');pts=chamfer(-18,42,-52,-19,11)
 opens=gate(12,31,-52,0,-1)|gate(12,31,-19,0,1)|gate(-18,31,-35,-1,0)|gate(42,31,-35,1,0)
 shell(m,pts,29,44,opens,'stone_bricks','polished_andesite','chiseled_stone_bricks',True)
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,31,'polished_andesite')
 for x,z in ((12,-52),(12,-19),(-18,-35),(42,-35)):
  dx,dz=(1,0) if x in (12,) else (0,1)
  for a in range(-2,3):m.step(x+dx*a,31,z+dz*a,'stone_bricks')
 # radial ceremonial aisle, annular colonnade, recessed center mosaic.
 for x,z in inner:
  r=(x-12)**2+(z+35)**2
  if 65<=r<=125:m.put(x,31,z,'smooth_sandstone')
  elif r<65:m.put(x,31,z,'polished_deepslate'if (x+z)%2 else'calcite')
  elif abs(x-12)<=2 or abs(z+35)<=2:m.put(x,31,z,'cut_copper')
 for x,z in ((-4,-44),(28,-44),(-4,-26),(28,-26),(1,-47),(23,-47),(1,-23),(23,-23)):
  pillar(m,x,z,32,41,'chiseled_stone_bricks','quartz_pillar','stone_bricks');m.lamp(x+2,32,z)
 for x,z in ((-12,-42),(36,-42),(-12,-28),(36,-28)):
  m.put(x,32,z,'lectern',{'facing':'south','has_book':'false','powered':'false'})
 # Narrow, low stone vestibule followed by the tall central vault.
 # Both outside threshold and entire central five-wide passage remain real.
 for z in (-50,-49,-48,-47):
  for x in range(7,18):
   for y in range(32,39):
    if x<=10 or x>=14 or y>=36:
     m.put(x,y,z,'chiseled_stone_bricks'if y in (32,36,38)or x in (10,14)else'polished_andesite')
  for x in (10,14):m.put(x,35,z,'cut_sandstone')
  m.put(11,36,z,'cut_sandstone');m.put(12,36,z,'chiseled_stone_bricks');m.put(13,36,z,'cut_sandstone')
 # Four converging real ribs cut through the inner upper ceiling material,
 # a suspended central lamp and two tall broken historical pillars.
 for x,z in inner:
  if abs(abs(x-12)-abs(z+35))<=1 or abs(x-12)<=1 or abs(z+35)<=1:
   solids=[y for y in range(39,45)if m.cells.get((x,y,z),('air',))[0]!='air']
   if solids:m.put(x,min(solids),z,'chiseled_stone_bricks')
 for y in range(39,44):m.put(12,y,-35,'chain',{'axis':'y','waterlogged':'false'})
 m.put(12,38,-35,'lantern',{'hanging':'true','waterlogged':'false'})
 for x,z in ((-10,-45),(34,-25)):
  for y in range(32,35):m.put(x,y,z,'cracked_stone_bricks')
  m.put(x+1,32,z,'cobblestone');m.put(x,32,z+1,'mossy_stone_bricks')
 m.cache('processional offering reserve',-9,32,-37,'supplies');m.cache('ritual archive chest',33,32,-37,'archive')
 native(m,'court_guard',12,32,-35);native(m,'lost_sentinel',3,32,-29)
 m.node('north stair mouth',12,32,-52);m.node('south old tower',12,32,-19);m.node('west barracks',-18,32,-35);m.node('east archivum',42,32,-35)
 return m
def barracks():
 m=Module('western_guard_quarters');pts=chamfer(-72,-29,-57,-7,6);pts={p for p in pts if not(p[0]<=-67 and -35<=p[1]<=-29)and not(p[0]>=-34 and -51<=p[1]<=-44)}
 opens=gate(-29,31,-35,1,0)|gate(-50,31,-7,0,1)|gate(-50,31,-57,0,-1)
 shell(m,pts,29,39,opens,'mossy_stone_bricks','stone_bricks','cracked_stone_bricks')
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)};slab(m,inner,31,'stone_bricks');trim_floor(m,inner,31,'stone_bricks','polished_andesite',(-50,-35),8)
 for x,z in ((-29,-35),(-50,-7),(-50,-57)):
  for a in range(-2,3):m.step(x+(a if x==-50 else 0),31,z+(0 if x==-50 else a))
 # Parallel chambers open sideways onto true central drill lane; side
 # obstacle alternatives, actual repaired cots/storage and smithy.
 for x in (-65,-36):
  for z in (-48,-39,-25,-16):
   for xx in range(x-3,x+4):
    for y in range(32,36):
     if xx!=x:m.put(xx,y,z,'cracked_stone_bricks')
   m.put(x,32,z-2,'crafting_table');m.put(x+2,32,z-2,'dark_oak_planks')
 for x,z in ((-54,-43),(-46,-43),(-54,-23),(-46,-23)):
  pillar(m,x,z,32,37,'chiseled_stone_bricks','polished_andesite','stone_bricks');m.lamp(x+2,32,z)
 for x,z in ((-41,-30),(-38,-30),(-41,-27)):m.put(x,32,z,'smithing_table')
 # Enclosed actual side barracks on each side of the main drill lane,
 # individual doors face it. Each alcove has a two-block wooden bunk
 # and a wall-mounted weapon rack; no decorative empty containers.
 for x0,x1,doorX in ((-66,-58,-58),(-42,-34,-42)):
  for z0,z1 in ((-48,-41),(-39,-33),(-25,-18)):
   mid=(z0+z1)//2
   for x in range(x0,x1+1):
    for z in range(z0,z1+1):
     if x not in (x0,x1)and z not in (z0,z1):continue
     if x==doorX and abs(z-mid)<=1:continue
     for y in range(32,36):m.put(x,y,z,'cracked_stone_bricks'if (z+y)%5 else'mossy_stone_bricks')
   for x in range(x0+1,x1):
    if x in (doorX-1,doorX+1):continue
    if x==(x0+x1)//2:
     m.put(x,32,z0+1,'dark_oak_planks');m.put(x,32,z0+2,'dark_oak_planks')
     m.put(x,33,z0+1,'dark_oak_stairs',stairs('south'))
     m.put(x,33,z0+2,'dark_oak_stairs',stairs('north'))
   rackX=x0+1 if doorX==x1 else x1-1
   for z in (z1-2,z1-1):
    m.put(rackX,32,z,'dark_oak_planks');m.put(rackX,33,z,'iron_bars',{'north':'false','south':'false','east':'false','west':'false','waterlogged':'false'})
   # real low iron-clad rack for shields, separate guaranteed armory loot.
   m.put(rackX,34,z1-1,'cut_copper')
 # Gate watch booths have a visible center choke and protected side
 # inspection alcoves; 3-wide player corridor preserved all the way.
 for x0,x1 in ((-57,-53),(-47,-43)):
  for x,z in product(range(x0,x1+1),range(-55,-50)):
   if x not in (x0,x1)and z not in (-55,-51):continue
   if z==-51 and x==(x0+x1)//2:continue
   for y in range(32,37):m.put(x,y,z,'mossy_stone_bricks'if y==32 else'polished_andesite')
 m.cache('barrack stores',-63,32,-31,'supplies');m.cache('weapon repair stores',-37,32,-21,'armory')
 native(m,'court_guard',-50,32,-31);native(m,'iron_mask_prisoner',-61,32,-24)
 m.node('outer watch road',-50,32,-57);m.node('drill lane',-50,32,-7);m.node('central court',-29,32,-35)
 return m
def archive():
 m=Module('eastern_archivum');pts=chamfer(53,92,-58,-5,9);pts={p for p in pts if not(p[0]<=57 and -23<=p[1]<=-13)and not(p[0]>=88 and -50<=p[1]<=-42)}
 opens=gate(53,31,-35,-1,0)|gate(72,31,-5,0,1)|gate(72,31,-58,0,-1)
 shell(m,pts,28,43,opens,'stone_bricks','smooth_sandstone','cut_sandstone',True)
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,31,'smooth_sandstone')
 for x,z in ((53,-35),(72,-5),(72,-58)):
  for a in range(-2,3):m.step(x+(a if x==72 else 0),31,z+(0 if x==72 else a),'smooth_sandstone')
 # Radial archive stacks and elevated reading balcony.
 for x in (61,65,79,83):
  for z in range(-49,-12):
   if -38<=z<=-32 or z in (-44,-24,-17):continue
   for y in (32,33,34):m.put(x,y,z,'bookshelf')
 deck(m,68,76,-48,-39,36,'dark_oak_planks');ramp(m,(69,-38),(69,-44),31,36,3,'dark_oak_stairs')
 for x,z in ((70,-46),(74,-46),(76,-42),(74,-42)):m.put(x,37,z,'lectern',{'facing':'south','has_book':'false','powered':'false'})
 for x,z in ((58,-36),(87,-36),(72,-20),(72,-51)):m.lamp(x,32,z)
 m.cache('chart store',60,32,-35,'archive');m.cache('upper royal records',72,37,-46,'archive')
 native(m,'lost_sentinel',72,32,-30);native(m,'lampless_watchman',76,32,-13)
 m.node('outer library landing',72,32,-58);m.node('archive balcony',72,37,-42);m.node('west procession',53,32,-35);m.node('tribunal route',72,32,-5)
 return m
def forge():
 m=Module('western_foundry_aqueduct');pts=chamfer(-72,-30,5,42,5);pts={p for p in pts if not(p[0]<=-67 and 24<=p[1]<=29)and not(p[0]>=-34 and 6<=p[1]<=12)}
 opens=gate(-50,24,5,0,-1)|gate(-50,16,42,0,1)
 shell(m,pts,14,31,opens,'deepslate_bricks','polished_deepslate','chiseled_stone_bricks')
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,16,'deepslate_tiles');deck(m,-56,-45,6,14,24,'polished_andesite')
 ramp(m,(-50,14),(-50,22),24,16)
 for a in range(-2,3):m.step(-50+a,24,5);m.step(-50+a,16,42)
 # A broad sunken furnace channel split by two real bridges. Raised brick
 # retaining walls, furnace stacks, ore supports, water remains optional
 # decoration; dry bridges and bypasses remain fully walkable.
 for x in range(-64,-38):
  for z in range(23,28):
   if x in range(-55,-49) or x in range(-44,-40):continue
   m.put(x,16,z,'air');m.put(x,15,z,'water',{'level':'0'});m.put(x,14,z,'stone_bricks')
 for x in (-65,-60,-39,-35):
  for z in (18,32):
   pillar(m,x,z,17,28,'polished_deepslate','deepslate_bricks','chiseled_stone_bricks')
 for x,z in ((-62,17),(-59,17),(-62,34),(-59,34)):m.put(x,17,z,'blast_furnace',{'facing':'east','lit':'false'});m.lamp(x+1,17,z)
 for x,z in ((-42,18),(-42,32)):m.put(x,17,z,'anvil',{'facing':'south'})
 m.cache('foundry alloys',-61,17,20,'armory');m.cache('aqueduct service cache',-38,17,35,'supplies')
 native(m,'iron_mask_prisoner',-57,17,35);native(m,'court_guard',-46,17,32)
 m.node('upper barracks landing',-50,25,5);m.node('bridge one',-52,17,25);m.node('bridge two',-43,17,25);m.node('lower necropolis',-50,17,42)
 return m

def tribunal():
 m=Module('eastern_tribunal');pts=chamfer(53,92,4,46,9);opens=gate(72,24,4,0,-1)|gate(72,16,46,0,1)
 shell(m,pts,14,32,opens,'smooth_sandstone','polished_deepslate','chiseled_stone_bricks',True)
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,16,'smooth_sandstone');deck(m,65,79,5,11,24,'polished_andesite')
 ramp(m,(72,11),(72,19),24,16)
 for a in range(-2,3):m.step(72+a,24,4);m.step(72+a,16,46)
 # Stepped lateral tribunal benches flanking the open ceremonial floor.
 for x0,x1 in ((57,64),(80,88)):
  for i in range(3):
   for x,z in product(range(x0+i,x1-i+1),range(20+i,37-i)):
    m.step(x,17+i,z,'cut_sandstone')
 ramp(m,(63,19),(63,22),16,19,3,'smooth_sandstone_stairs');ramp(m,(83,19),(83,22),16,19,3,'smooth_sandstone_stairs')
 for x,z in ((58,13),(87,13),(58,39),(87,39)):
  pillar(m,x,z,17,29,'chiseled_stone_bricks','quartz_pillar','stone_bricks')
 for x in range(68,77):
  for z in range(39,42):m.step(x,18,z,'polished_deepslate');m.put(x,17,z,'polished_deepslate')
 ramp(m,(72,36),(72,38),16,18,3)
 m.put(72,19,40,'chiseled_polished_blackstone')
 m.cache('tribunal treasury',77,17,43,'archive');m.cache('tribunal vigil',62,17,17,'armory')
 native(m,'court_guard',72,17,28);native(m,'lost_sentinel',67,17,34)
 m.node('archive upper',72,25,4);m.node('tribunal floor',72,17,29);m.node('raised bench left',61,20,24);m.node('southern crypt',72,17,46)
 return m

def sanctum():
 m=Module('southern_crowned_sanctum');pts=chamfer(-18,35,45,91,10)
 opens=gate(12,26,45,0,-1)|gate(12,16,91,0,1)|gate(-18,16,70,-1,0)|gate(35,16,70,1,0)
 shell(m,pts,14,38,opens,'polished_blackstone_bricks','polished_deepslate','chiseled_polished_blackstone',True)
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,16,'polished_deepslate')
 deck(m,5,19,46,54,26,'cut_sandstone');ramp(m,(12,54),(12,64),26,16)
 for x,y,z in ((12,26,45),(12,16,91),(-18,16,70),(35,16,70)):
  for a in range(-2,3):m.step(x+(a if x==12 else 0),y,z+(0 if x==12 else a),'polished_deepslate')
 # Long aisle of black/cream floor inlays, flanked by four tall paired
 # colonnades, with a raised apse rather than an anonymous empty cube.
 for x,z in inner:
  if 8<=z-64<=18 and abs(x-12)<=2:m.put(x,16,z,'calcite')
  elif abs(z-70)<=2 or abs(x-12)<=2:
   if not (11<=x<=13 and 54<=z<=64):m.put(x,16,z,'cut_sandstone')
 for x in (-5,2,22,30):
  for z in (60,74,84):
   pillar(m,x,z,17,34,'chiseled_polished_blackstone','quartz_pillar','polished_blackstone_bricks');m.lamp(x+2,17,z)
 deck(m,6,18,84,88,19,'chiseled_stone_bricks');ramp(m,(12,80),(12,83),16,19,3)
 # Crown dais remains a visible reward locus; side aisles remain open.
 for x in range(9,16):
  m.put(x,20,87,'polished_blackstone_bricks')
 for y in (21,22,23):m.put(12,y,87,'chiseled_polished_blackstone')
 m.put(12,24,87,'cut_copper')
 m.cache('crown sanctuary reserve',16,20,86,'relic');m.cache('sanctum side offering',25,17,80,'supplies')
 native(m,'court_guard',12,17,75);native(m,'court_guard',1,17,81)
 m.node('old courtyard stair',12,27,45);m.node('west catacomb',-18,17,70);m.node('east crypt',35,17,70);m.node('southern exit',12,17,91);m.node('throne approach',12,20,84)
 return m

def crypt(name,x0,x1,z0,z1,west):
 m=Module(name);pts=chamfer(x0,x1,z0,z1,6);cx=(x0+x1)//2;edge=x1 if west else x0
 opens=gate(cx,16,z0,0,-1)|gate(edge,16,70,1 if west else -1,0)
 shell(m,pts,-8,26,opens,'deepslate_bricks'if west else'polished_blackstone_bricks','cobbled_deepslate','chiseled_stone_bricks')
 inner={(x,z)for x,z in pts if all((x+a,z+b)in pts for a,b in DIRS)}
 slab(m,inner,0,'deepslate_tiles')
 # Upper gallery loop around the crypt shaft: side aisles and transverse
 # stair landings, two independently usable stair flights to lower floor.
 deck(m,cx-5,cx+5,z0+1,z0+6,16,'polished_deepslate')
 if west:deck(m,cx+3,x1-1,z0+4,72,16,'polished_deepslate')
 else:deck(m,x0+1,cx-3,z0+4,72,16,'polished_deepslate')
 for a in range(-2,3):m.step(cx+a,16,z0);m.step(edge,16,70+a)
 deck(m,cx-9,cx+9,z0+10,z0+13,8,'polished_deepslate')
 for x,z in product(range(cx-8,cx-3),range(z0+5,z0+14)):m.step(x,16,z,'polished_deepslate')
 for x,z in product(range(cx-8,cx-3),range(z0+13,z0+23)):m.step(x,0,z,'deepslate_tiles')
 ramp(m,(cx-6,z0+6),(cx-6,z0+14),16,8,3,'deepslate_brick_stairs')
 ramp(m,(cx-6,z0+14),(cx+2,z0+14),8,0,3,'deepslate_brick_stairs')
 # Deep burial pocket at −6; two separated ramps and real memorial bays.
 for x,z in product(range(cx-5,cx+6),range(z1-15,z1-4)):
  m.step(x,-6,z,'polished_deepslate');m.put(x,-1,z,'air');m.put(x,0,z,'air')
 for x in (cx-4,cx+4):ramp(m,(x,z1-22),(x,z1-16),0,-6,3,'deepslate_brick_stairs')
 for x in (cx-11,cx+11):
  for z in (z0+10,z0+20,z0+29):
   if z>z1-3:continue
   pillar(m,x,z,1,23,'chiseled_stone_bricks','deepslate_bricks','polished_deepslate');m.put(x+2,1,z,'chiseled_deepslate')
 for x,z in ((cx-3,z1-8),(cx+3,z1-8)):
  m.put(x,-5,z,'chiseled_polished_blackstone');m.put(x,-4,z,'cut_copper')
 if west:
  # Three family memorial bays, actual separated recesses beside open
  # processional bypass. Each uses upright memorial and plain stone plinth.
  for z in (z0+11,z0+19,z0+27):
   for x in (x0+5,x0+6,x0+7):
    m.put(x,1,z,'chiseled_stone_bricks');m.put(x,1,z+1,'stone_bricks')
   m.put(x0+6,2,z,'polished_deepslate')
 else:
  # Royal eastern chamber has a real four-pier ceremonial canopy and
  # paired side paths; retain the complete clear lower entrance.
  for x,z in ((cx-8,z1-16),(cx+8,z1-16),(cx-8,z1-6),(cx+8,z1-6)):
   pillar(m,x,z,1,10,'chiseled_polished_blackstone','quartz_pillar','polished_blackstone_bricks')
  for x in range(cx-8,cx+9):
   m.put(x,10,z1-16,'polished_blackstone_bricks');m.put(x,10,z1-6,'polished_blackstone_bricks')
  for z in range(z1-15,z1-6):
   m.put(cx-8,10,z,'polished_blackstone_bricks');m.put(cx+8,10,z,'polished_blackstone_bricks')
  # The royal burial chamber opens an asymmetric east side-gallery from
  # the lower return pocket. Opposite memorial bay stays intact.
  for x,z in product(range(cx+5,cx+10),range(z1-9,z1-4)):
   m.step(x,-6,z,'polished_deepslate');m.put(x,-1,z,'air');m.put(x,0,z,'air')
  for x,z in product(range(cx+2,cx+5),range(z1-13,z1-9)):
   m.put(x,-5,z,'chiseled_polished_blackstone')
   m.put(x,-4,z,'polished_blackstone_bricks'if z not in (z1-13,z1-10)else'cut_sandstone')
  for x,z in product(range(cx+7,cx+9),range(z1-8,z1-5)):
   m.put(x,-5,z,'chiseled_stone_bricks')
  m.put(cx+8,-4,z1-7,'cut_copper');m.lamp(cx+8,-3,z1-7)
  # Broken western canopy pier, historical fallen cap and rubble lie
  # outside both route stairs and actual guarded anchor footprint.
  for y in range(4,10):m.put(cx-8,y,z1-6,'air')
  for x,z in ((cx-9,z1-7),(cx-7,z1-7),(cx-8,z1-8)):
   m.put(x,1,z,'cracked_deepslate_bricks')
  m.node('east royal side chapel',cx+7,-5,z1-9)

 m.cache('upper burial offerings',cx-4,17,z0+3,'supplies')
 m.cache('lower royal burial',cx,-5,z1-7,'relic')
 native(m,'court_guard',cx+8,1,z1-12);native(m,'lost_sentinel',cx,1,z0+20)
 m.node('upper hall',cx,17,z0);m.node('side royal sanctum',edge,17,70);m.node('lower memorial floor',cx+2,1,z0+14);m.node('lower hidden pocket',cx,-5,z1-10)
 return m
def modules():
 # Source clip bodies are disjoint in actual voxel ownership; passages at
 # the original two old source mouths deliberately stay above all 16
 # native weighted child combinations, preserving every original block.
 return [rotunda(),barracks(),archive(),forge(),tribunal(),sanctum(),crypt('western_memorial_catacombs',-72,-30,52,91,True),crypt('eastern_royal_crypt',44,92,55,91,False),
  passage('old_north_procession',(12,-1),(12,-18),31,31,3,False),
  passage('old_south_court',(12,15),(12,44),26,26,3,False),
  passage('rotunda_barracks',(-19,-35),(-28,-35),31,31),
  passage('rotunda_archive',(43,-35),(52,-35),31,31),
  passage('barracks_foundry',(-50,-6),(-50,4),31,24),
  passage('archive_tribunal',(72,-4),(72,3),31,24),
  passage('foundry_memorial',(-50,43),(-50,51),16,16),
  passage('tribunal_royal_crypt',(72,47),(72,54),16,16),
  passage('memorial_sanctum',(-29,70),(-19,70),16,16),
  passage('sanctum_royal_crypt',(36,70),(43,70),16,16)]
TABLES={'supplies':reward([('minecraft:bread',3,5),('minecraft:torch',5,8),('minecraft:iron_ingot',2,3)]),
 'archive':reward([('minecraft:book',2,4),('minecraft:lapis_lazuli',4,7),('minecraft:paper',4,6),('minecraft:redstone',2,4)]),
 'armory':reward([('minecraft:iron_ingot',4,6),('minecraft:arrow',8,12),('minecraft:copper_ingot',3,5),('minecraft:shield',1,1),('riftstrata:armor_piercing_arrow',2,2)]),
 'relic':reward([('minecraft:diamond',1,1),('riftstrata:fallen_star',2,3),('minecraft:gold_ingot',2,4)])}
def validate(mods):
 # Old source intact in memory and original file; exact original Jigsaw
 # connector final_state air is applied only for reference graph.
 works=('rail_station','mechanical_forge','cells','facility_warehouse_works')
 city=('library','tomb','lower_court_cache','library_reading_nook')
 _,_,base,_,_=decoded((D/'structures/ancient/waystation_living_railway.nbt').read_bytes());base=dict(base)
 authored={}
 for m in mods:
  for p,(n,props,be) in m.cells.items():
   assert p not in authored,('source overlap',m.name,p);authored[p]=n
 for w,c in product(works,city):
  old=dict(base)
  for name,offset in [('living_power',(2,1,-9)),('living_storage',(9,1,-9)),('living_quarters',(16,1,-9)),(w,(-1,10,-11)),(c,(17,10,15)),('mechanical_yard',(6,25,15))]:
   _,_,rows,_,_=decoded((D/'structures/ancient'/f'{name}.nbt').read_bytes())
   for p,n in rows.items():
    q=tuple(a+b for a,b in zip(p,offset));assert q not in old;old[q]=n
  assert not set(old)&set(authored),('original source overlap',w,c,next(iter(set(old)&set(authored)),None))
 # Whole new precinct is internally continuous in the actual source,
 # excluding source original traversal (already tested separately) but
 # both old source mouths must touch supported new passage endpoint.
 rows=authored|base;start=(12,32,-1)
 def free(p):return rows.get(p)in ('air','jigsaw')
 def stand(p):
  x,y,z=p;return rows.get((x,y-1,z)) in FLOORS and free(p)and free((x,y+1,z))and free((x,y+2,z))
 assert stand(start)
 def walk(blocked=frozenset()):
  seen={start};todo=deque(seen)
  while todo:
   x,y,z=todo.popleft()
   for dx,dz in DIRS:
    for dy in (0,1,-1):
     q=x+dx,y+dy,z+dz
     if q not in seen and q not in blocked and stand(q):seen.add(q);todo.append(q)
  return seen
 seen=walk()
 for m in mods:
  for label,p in m.nodes.items():assert p in seen,(m.name,label,p)
  for label,p in m.caches.items():
   x,y,z=p;assert any((x+a,y,z+b)in seen for a,b in DIRS),(m.name,label,p)
  for name,p in m.actors:
   x,y,z=p;assert p in seen
   if name=='court_guard':
    for dx,dz,h in product(range(-1,2),range(-1,2),range(3)):assert free((x+dx,y+h,z+dz)),('guard AABB',m.name,p,(dx,dz,h))
    assert all(rows.get((x+dx,y-1,z+dz)) in FLOORS for dx,dz in product(range(-1,2),repeat=2)),('guard bearing',m.name,p)
 for bridge,target in [('rotunda_barracks',(-50,32,-35)),('rotunda_archive',(72,32,-35))]:
  assert target in walk(frozenset(next(m.cells for m in mods if m.name==bridge))),(bridge,target)
 bounds=[[min(p[i]for p in authored),max(p[i]for p in authored)]for i in range(3)]
 return dict(typedRows=len(authored),occupiedBounds=bounds,standing=len(seen),newCaches=sum(len(m.caches)for m in mods),newNativeResidents=sum(len(m.actors)for m in mods),oldWeightedCombinations=16)
def main():
 p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');a=p.parse_args();mods=modules();stats=validate(mods);print(stats);output={};assets=[]
 for m in mods:
  raw,c=m.encode();output[OUT/(m.name+'.nbt')]=raw;assets.append(c)
 for k,t in TABLES.items():output[D/'loot_tables/chests/wilderness'/f'reshape_court_{k}.json']=(json.dumps(t,indent=2)+'\n').encode()
 output[CONTRACT]=(json.dumps(dict(scope='source-only court precinct; native integration and survival pending',stats=stats,modules=assets,outerPorts=[[12,31,-53],[-50,31,-58],[72,31,-59],[12,16,92]]),indent=2)+'\n').encode()
 for path,raw in output.items():
  if a.write:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(raw)
  else:assert path.read_bytes()==raw,path
if __name__=='__main__':main()
