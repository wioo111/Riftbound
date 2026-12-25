#!/usr/bin/env python3
"""Actual source-only expansion of the old mine into six connected working levels.
All new assets are bounded modules in original mine-local coordinates; original
19×12×23 source variants remain untouched. Runtime integration is separate.
"""
from pathlib import Path
from collections import deque
from itertools import product
from hashlib import sha256
import argparse,gzip,json
from generate_ancient import Build,value,T
from rework_dungeon_spaces import decoded
from generate_far_rift_village_district import DIRS,BARREL,stairs,reward
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata';OUT=D/'structures/reshape/mine'
CONTRACT=R/'docs/world/reshape/mine-network-contract.json'
FLOORS={'deepslate_bricks','deepslate_tiles','cobbled_deepslate','polished_deepslate','dark_oak_planks','spruce_planks','deepslate_brick_stairs','cobblestone','stone_bricks','cut_copper','coarse_dirt','deepslate','tuff','cracked_deepslate_bricks','chiseled_deepslate','deepslate_iron_ore','deepslate_copper_ore','polished_blackstone_bricks','cracked_deepslate_tiles'}
class Module:
 def __init__(self,name):self.name=name;self.cells={};self.actors=[];self.caches={};self.nodes={}
 def put(self,x,y,z,n,p=None,be=None):self.cells[x,y,z]=(n,p or {},be)
 def step(self,x,y,z,n='deepslate_tiles',f=None):
  self.put(x,y,z,n,stairs(f)if f else None);self.put(x,y-1,z,'deepslate_bricks')
  for i in (1,2,3):self.put(x,y+i,z,'air')
 def cache(self,k,x,y,z,table):
  self.put(x,y,z,'barrel',BARREL,{'id':T('minecraft:barrel'),'LootTable':T('riftstrata:chests/wilderness/reshape_mine_'+table)});self.caches[k]=(x,y,z)
 def actor(self,m,x,y,z):
  self.actors.append((m,(x,y,z)))
  if m=='crag_burrower':
   for a,b in product(range(-1,2),range(-1,2)):self.put(x+a,y-1,z+b,'coarse_dirt')
 def node(self,n,x,y,z):self.nodes[n]=(x,y,z)
 def lamp(self,x,y,z):self.put(x,y,z,'lantern',{'hanging':'false','waterlogged':'false'})
 def encode(self):
  coords=list(self.cells);lo=tuple(min(v[i]for v in coords)for i in range(3));hi=tuple(max(v[i]for v in coords)for i in range(3));size=tuple(b-a+1 for a,b in zip(lo,hi))
  b=Build(size)
  for q,(n,p,be)in self.cells.items():b.put(*(v-a for v,a in zip(q,lo)),n,p,be)
  for m,p in self.actors:
   q=tuple(v-a for v,a in zip(p,lo));b.entity('riftstrata:'+m,(q[0]+.5,q[1],q[2]+.5),q)
  raw=gzip.compress(b'\x0a\x00\x00'+value(10,b.to_data()),compresslevel=9,mtime=0)
  return raw,dict(asset='riftstrata:reshape/mine/'+self.name,offset=lo,size=size,rows=len(self.cells),actors=[{'id':'riftstrata:'+m,'feet':p}for m,p in self.actors],caches=self.caches,nodes=self.nodes,sha256=sha256(raw).hexdigest())
def room_body(m,x0,x1,z0,z1,y0,y1,openings,outline=None):
 # Geological retaining envelope; each module below designs unique floors,
 # machinery, thresholds, circulation and sightlines inside its shell.
 points=outline or {(x,z)for x in range(x0,x1+1)for z in range(z0,z1+1)}
 for x,z in points:
  boundary=any((x+a,z+b)not in points for a,b in DIRS)
  for y in range(y0,y1+1):
   if y==y0:m.put(x,y,z,'deepslate_tiles')
   elif y==y1:m.put(x,y,z,'deepslate_bricks')
   elif boundary and (x,y,z)not in openings:m.put(x,y,z,'deepslate_bricks')
   else:m.put(x,y,z,'air')
def gate(x,y,z,dx,dz):
 return {(x-dz*b,y+h,z+dx*b)for b in (-1,0,1)for h in (1,2,3)}
def deck(m,x0,x1,z0,z1,y,material='deepslate_tiles'):
 for x,z in product(range(x0,x1+1),range(z0,z1+1)):m.step(x,y,z,material)
def ramp(m,a,b,ya,yb,width=3):
 ax,az=a;bx,bz=b;assert (ax==bx)!=(az==bz);dx=(bx>ax)-(bx<ax);dz=(bz>az)-(bz<az)
 n=abs(bx-ax)+abs(bz-az)+1;assert n>=abs(yb-ya)
 for i in range(n):
  x=ax+i*dx;z=az+i*dz;dy=(yb>ya)-(yb<ya);y=ya+dy*min(abs(yb-ya),i);f={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[(dx if dy>=0 else -dx,dz if dy>=0 else -dz)]
  for lane in range(-(width//2),width//2+1):m.step(x-dz*lane,y,z+dx*lane,'deepslate_brick_stairs'if i<abs(yb-ya) else'deepslate_tiles',f if i<abs(yb-ya)else None)
def beam(m,x,z,y0,y1):
 for y in range(y0,y1+1):m.put(x,y,z,'stripped_dark_oak_log',{'axis':'y'})
def straight(name,a,b,ya,yb):
 m=Module(name);ax,az=a;bx,bz=b;assert (ax==bx)!=(az==bz);dx=(bx>ax)-(bx<ax);dz=(bz>az)-(bz<az)
 length=abs(bx-ax)+abs(bz-az)+1;assert length>=abs(yb-ya)+1
 for i in range(length):
  x,z=ax+i*dx,az+i*dz;delta=(yb>ya)-(yb<ya);y=ya+delta*min(abs(yb-ya),i);f={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[(dx if delta>=0 else -dx,dz if delta>=0 else -dz)]
  for lane in range(-2,3):
   u,v=x-dz*lane,z+dx*lane
   if abs(lane)==2:
    for h in range(5):m.put(u,y+h,v,'deepslate_bricks')
   else:
    m.step(u,y,v,'deepslate_brick_stairs'if i<abs(yb-ya)else'deepslate_tiles',f if i<abs(yb-ya)else None);m.put(u,y+4,v,'deepslate_bricks')
  if i%8==4:m.lamp(x-dz,y+3,z+dx)
 m.node('entry',ax,ya+1,az);m.node('exit',bx,yb+1,bz);return m

def front(arm):
 # Original three-wide north opening at x8/12. A short widening and bend
 # converges to x10 without touching source z>=0.
 m=Module('front_'+str(arm));x0=8 if arm==0 else 12
 points={(x,z)for z in range(-6,0)for x in range(x0-1,x0+2)}|{(x,z)for z in range(-9,-5)for x in range(min(x0,10)-1,max(x0,10)+2)}|{(x,z)for z in range(-12,-8)for x in (9,10,11)}
 shell={(x+a,z+b)for x,z in points for a,b in DIRS if (x+a,z+b)not in points and -12<=z+b<=-1}
 for x,z in points:m.step(x,0,z);m.put(x,4,z,'deepslate_bricks')
 for x,z in shell:
  for y in range(5):m.put(x,y,z,'deepslate_bricks')
 m.node('old front approach',x0,1,-1);m.node('lift approach',10,1,-12);return m

def lift():
 m=Module('north_lift_head');opens=gate(10,0,-13,0,1)|gate(0,8,-26,-1,0)|gate(20,16,-27,1,0)
 room_body(m,0,20,-38,-13,0,20,opens)
 # Huge open shaft with genuine stairs on opposite walls and overhead
 # hoist, rather than a fake moving platform.
 deck(m,2,18,-36,-31,8);deck(m,2,18,-20,-15,8)
 deck(m,2,8,-36,-15,8);deck(m,12,18,-36,-15,8)
 deck(m,2,18,-36,-31,16);deck(m,2,18,-20,-15,16);deck(m,2,8,-36,-15,16);deck(m,12,18,-36,-15,16)
 # continuous two-flight board stair along center lanes, each 8 levels
 ramp(m,(6,-30),(14,-30),1,8)
 ramp(m,(14,-24),(6,-24),9,16)
 # Landing approaches connect the actual west/east cut mouths.
 for x in range(0,9):
  for z in (-27,-26,-25):m.step(x,8,z)
 for x in range(12,21):
  for z in (-28,-27,-26):m.step(x,16,z)
 # Central ladder: native north backing full, same x/z across visible shaft.
 for y in range(1,17):m.put(10,y,-32,'ladder',{'facing':'south','waterlogged':'false'});m.put(10,y,-33,'deepslate_bricks')
 for x,z in ((3,-35),(17,-35),(3,-16),(17,-16)):beam(m,x,z,1,19)
 for x in range(3,18):m.put(x,19,-26,'stripped_dark_oak_log',{'axis':'x'})
 for y in range(11,19):m.put(10,y,-26,'chain',{'axis':'y','waterlogged':'false'})
 m.cache('shaft tools',16,1,-17,'tools');m.actor('silent_miner',7,1,-19)
 for p in ((10,1,-14),(6,9,-30),(6,17,-24),(1,9,-26),(19,17,-27)):m.node('landing_'+str(p),*p)
 return m

def sorting():
 m=Module('western_sorting_hall');opens=gate(-12,8,-26,1,0)|gate(-35,8,-56,0,-1)|gate(-35,8,-20,0,1)
 # broad tapering gallery on the north edge, not a rectangular prison room
 points={(x,z)for x in range(-56,-11)for z in range(-56,-19)if not(x<-49 and z<-49)and not(x>-18 and z>-25)}
 # restore real corridor gate at right lower lip
 points|={(x,z)for x in range(-15,-11)for z in range(-27,-24)}
 room_body(m,-56,-12,-56,-20,6,15,opens,points)
 for x,z in points:
  if all((x+a,z+b)in points for a,b in DIRS)or (x,z)in {(-12,-26),(-35,-56),(-35,-20)}:m.step(x,8,z)
 # Working ore lanes, rail switch level, open grated mezzanine above.
 for x in range(-48,-19):m.put(x,9,-36,'rail',{'shape':'east_west','waterlogged':'false'})
 for x in (-48,-40,-32,-24):
  for z in (-43,-29):beam(m,x,z,9,14);m.lamp(x,13,z)
 for x,z in ((-43,-32),(-39,-32),(-31,-32),(-27,-32)):m.put(x,9,z,'blast_furnace',{'facing':'south','lit':'false'})
 deck(m,-48,-40,-48,-43,11,'dark_oak_planks');ramp(m,(-51,-45),(-48,-45),9,11)
 # Actual three ore grading bays in the northern hall, low divider
 # walls funnel material to the furnace side while the rail lane remains open.
 for x0,x1 in ((-47,-43),(-39,-35),(-31,-27)):
  for x in range(x0,x1+1):
   m.put(x,9,-45,'cobbled_deepslate');m.put(x,9,-44,'deepslate_iron_ore'if x%2 else'deepslate')
  for x in (x0,x1):
   for z in (-44,-42,-41):
    m.put(x,9,z,'deepslate_bricks')
   m.put(x,10,-44,'stripped_dark_oak_log',{'axis':'y'})
  for x in range(x0,x1+1):
   m.put(x,11,-44,'stripped_dark_oak_log',{'axis':'x'})
 for x,z in ((-46,-40),(-38,-40),(-30,-40)):m.put(x,9,z,'blast_furnace',{'facing':'south','lit':'false'})
 # Real lateral sorting ledge and drop bins behind the raised tool deck.
 for x,z in product(range(-24,-19),range(-48,-42)):m.step(x,10,z,'dark_oak_planks')
 ramp(m,(-24,-41),(-24,-43),8,10)
 m.node('ore grading station',-36,9,-39);m.node('loading ledge',-22,11,-45)
 m.cache('sorted ore',-45,9,-33,'ore');m.cache('mezzanine tools',-42,12,-46,'tools')
 m.actor('iron_mask_prisoner',-22,9,-34);m.node('upper sorting deck',-44,12,-45);m.node('sorting lane',-35,9,-34)
 return m

def railhead():
 m=Module('northeast_rail_platform');opens=gate(30,16,-27,-1,0)|gate(50,16,-56,0,-1)|gate(50,16,-20,0,1)
 room_body(m,30,72,-56,-20,14,24,opens)
 deck(m,31,71,-55,-21,16)
 for z in range(-53,-22):m.put(50,17,z,'rail',{'shape':'north_south','waterlogged':'false'})
 for x in (35,45,55,65):
  for z in (-49,-25):beam(m,x,z,17,23);m.lamp(x,22,z)
 for x,z in product(range(60,69),range(-37,-26)):m.step(x,19,z,'dark_oak_planks')
 ramp(m,(56,-31),(59,-31),17,19)
 for x,z,n in ((37,-40,'anvil'),(40,-40,'smithing_table'),(43,-40,'grindstone'),(37,-37,'crafting_table')):
  props={'facing':'south'}if n=='anvil'else{'face':'floor','facing':'south'}if n=='grindstone'else None;m.put(x,17,z,n,props)
 # Actual loading platform distinct from the sorting/furnace hall:
 # recessed loading rails with a higher plank deck and two stopping bays.
 for z in range(-49,-42):
  for x in range(61,68):m.step(x,18,z,'dark_oak_planks')
 ramp(m,(60,-44),(62,-44),16,18)
 for z in (-48,-44):
  for x in range(62,67):m.put(x,19,z,'stripped_dark_oak_log',{'axis':'x'})
 for x,z in ((61,-49),(67,-49),(61,-43),(67,-43)):
  beam(m,x,z,19,22);m.put(x,23,z,'cut_copper')
 for x in range(61,68):m.put(x,23,-49,'stripped_dark_oak_log',{'axis':'x'})
 for z in range(-43,-40):m.put(50,17,z,'powered_rail',{'shape':'north_south','powered':'false','waterlogged':'false'})
 for x,z in ((53,-48),(53,-44),(53,-40)):m.put(x,17,z,'dark_oak_planks')
 m.node('raised dispatch platform',64,19,-46)
 m.cache('rail dispatch',37,17,-38,'rail');m.cache('upper loading stores',65,20,-33,'ore')
 m.actor('lampless_watchman',43,17,-44);m.node('rail platform',49,17,-35);m.node('load gallery',64,20,-32)
 return m

def east_gallery():
 m=Module('eastern_switchback_gallery');opens=gate(50,16,-8,0,-1)|gate(30,0,15,-1,0)|gate(50,-8,35,0,1)
 room_body(m,30,72,-8,35,-8,20,opens)
 # Long vertical gallery benches descend from railhead to original mine grade
 # then lower crosscut via three real switchback stair flights.
 deck(m,46,54,-7,3,16);deck(m,32,46,-6,12,8);deck(m,46,68,13,25,0);deck(m,44,64,26,34,-8)
 ramp(m,(45,1),(37,1),15,8);ramp(m,(38,11),(46,11),7,0)
 for x in range(46,58):
  for z in (11,12,13):m.step(x,0,z)
 ramp(m,(51,24),(51,32),-1,-8)
 for x in (30,31,32,33,34,35,36,37,38,39,40,41,42,43,44,45,46):
  for z in (14,15,16):m.step(x,0,z)
 for x,z in ((35,0),(42,8),(63,20),(65,30)):beam(m,x,z,-7,19);m.lamp(x,4,z)
 # Distinct extraction galleries built into the tall eastern cliff:
 # low, stepped mineral alcoves and visible quarry buttress above them.
 for x,z in product(range(65,71),range(16,21)):m.step(x,0,z,'polished_deepslate')
 for x in (69,70,71):
  for z in range(16,21):
   for y in range(-7,1):m.put(x,y,z,'deepslate')
   for y in range(1+(71-x),5+(71-x)):
    m.put(x,y,z,'deepslate_iron_ore'if (y+z)%4==0 else'deepslate')
 for z in (16,20):
  for y in range(1,6):m.put(67,y,z,'chiseled_deepslate'if y==5 else'deepslate_bricks')
 for z in range(16,21):m.put(67,5,z,'deepslate_bricks')
 for y in range(1,5):m.put(69,y,18,'deepslate_copper_ore'if y%2 else'deepslate')
 # Lower alternate quarry shelf is an actual stepped walk, with a
 # buttressed ore face rooted to the lower hall slab, not a plain wall.
 for x,z in product(range(64,70),range(27,34)):m.step(x,-5,z,'polished_deepslate')
 ramp(m,(63,30),(66,30),-8,-5,3)
 for x,z in product(range(68,71),range(27,34)):
  for y in range(-7,-5):m.put(x,y,z,'deepslate')
  for y in range(-4+(70-x),2):m.put(x,y,z,'deepslate_iron_ore'if (y+z)%5==0 else'deepslate')
 for x,z in ((64,27),(64,33),(68,27),(68,33)):beam(m,x,z,-4,5)
 for z in range(27,34):m.put(68,5,z,'stripped_dark_oak_log',{'axis':'z'})
 m.node('mid cliff ore face',66,1,18);m.node('lower quarry ledge',66,-4,31)
 m.cache('switchback reserve',64,1,22,'tools');m.cache('bottom stores',60,-7,32,'ore')
 m.actor('acid_beetle',57,1,20);m.actor('corrosion_wing',58,-7,29)
 for p in ((50,17,-7),(38,9,0),(47,1,15),(50,-7,34)):m.node('switch_'+str(p),*p)
 return m

def deep_shaft():
 m=Module('south_deep_shaft');opens=gate(8,0,35,0,-1)|gate(0,-12,44,-1,0)|gate(22,-24,44,1,0)
 room_body(m,0,22,35,54,-24,4,opens)
 deck(m,1,21,36,53,-24)
 # Three landings around the shaft, 12 descending steps then switchback.
 deck(m,3,19,36,39,0);deck(m,3,19,50,53,-12);deck(m,3,19,36,39,-12)
 for i in range(12):
  for z in (40,41,42):m.step(4+i,-1-i,z,'deepslate_brick_stairs','west')
 for x in range(16,20):
  for z in range(40,51):m.step(x,-12,z)
 for x in range(6,19):
  for z in (43,44,45):m.step(x,-12,z)
 for i in range(12):
  for z in (48,49,50):m.step(16-i,-13-i,z,'deepslate_brick_stairs','east')
 for x in range(0,8):
  for z in (43,44,45):m.step(x,-12,z)
 for x in range(17,23):
  for z in (43,44,45):m.step(x,-24,z)
 # Native climb fallback and visible hoist beam.
 for x in (11,12,13):
  for z in range(39,47):m.step(x,0,z)
 for x in range(11,15):m.step(x,-12,46)
 for y in range(-23,0):m.put(10,y,46,'ladder',{'facing':'south','waterlogged':'false'});m.put(10,y,45,'deepslate_bricks')
 for x,z in ((3,37),(19,37),(3,52),(19,52)):beam(m,x,z,-23,3)
 for x in range(3,20):m.put(x,3,45,'stripped_dark_oak_log',{'axis':'x'})
 m.cache('shaft lower spare',18,-23,52,'tools');m.actor('crag_burrower',8,-23,47)
 for p in ((8,1,36),(16,-11,44),(7,-23,51),(1,-11,44),(21,-23,44)):m.node('shaft_'+str(p),*p)
 return m

def ore_hall():
 m=Module('southwest_ore_galleries');opens=gate(-10,-12,44,1,0)|gate(-35,-12,35,0,-1)
 points={(x,z)for x in range(-56,-9)for z in range(35,73)if not(x<-48 and z>65)and not(x>-18 and z>64)}
 room_body(m,-56,-10,35,72,-12,-5,opens,points)
 # Parallel quarry ribs and lateral bypasses create real mineable working faces.
 for x in (-47,-37,-27):
  for z in range(40,68):
   if z in (45,46,53,54,60,61):continue
   for y in (-11,-10,-9):m.put(x,y,z,'deepslate'if z%4 else'deepslate_iron_ore')
   if z%5==0:m.put(x,-10,z,'deepslate_copper_ore')
 for x,z in ((-49,42),(-39,49),(-29,57),(-21,64)):beam(m,x,z,-11,-6);m.lamp(x,-7,z)
 for z in range(40,65):m.put(-34,-11,z,'rail',{'shape':'north_south','waterlogged':'false'})
 # Actual ore extraction cul-de-sacs with stepped exposed mineral
 # faces, short timber-supported headings and an elevated loading bay.
 # Breaks the source's square floor while keeping every lateral bypass.
 for x,z in product(range(-54,-50),range(41,48)):
  if x==-51 and z in (44,45,46):continue
  for y in range(-11,-7+(x+54)):
   m.put(x,y,z,'deepslate_iron_ore'if (y+z+x)%5==0 else'deepslate')
 for z in (42,47):
  for y in range(-11,-6):m.put(-50,y,z,'stripped_dark_oak_log',{'axis':'y'})
 for z in range(42,48):m.put(-50,-6,z,'stripped_dark_oak_log',{'axis':'z'})
 for x,z in product(range(-45,-40),range(63,68)):m.step(x,-10,z,'dark_oak_planks')
 ramp(m,(-43,61),(-43,63),-12,-10)
 for x in (-44,-43,-42):m.cells.pop((x,-13,61),None) # first stair sits on original native floor footprint
 for x,z in ((-45,67),(-41,67),(-45,64),(-41,64)):
  beam(m,x,z,-9,-6);m.put(x,-5,z,'deepslate_bricks')
 for x in range(-45,-40):m.put(x,-5,67,'stripped_dark_oak_log',{'axis':'x'})
 for x,z in ((-44,66),(-42,66)):m.put(x,-9,z,'deepslate_copper_ore')
 for x,z in product(range(-25,-20),range(40,44)):
  for y in range(-11,-8):m.put(x,y,z,'deepslate_copper_ore'if (x+y+z)%4==0 else'deepslate')
 for x in range(-25,-20):m.put(x,-7,44,'stripped_dark_oak_log',{'axis':'x'})
 for x in (-25,-21):beam(m,x,44,-11,-8)
 m.node('western rock-cut ore mouth',-49,-11,45);m.node('raised ore loading bay',-43,-9,64)
 m.cache('ore face reserve',-51,-11,59,'ore');m.cache('rear support stock',-21,-11,60,'tools')
 m.actor('silent_miner',-43,-11,51);m.actor('crag_burrower',-22,-11,48)
 m.node('ore bypass',-34,-11,54);m.node('rear mining face',-24,-11,63)
 return m

def deepest():
 m=Module('southeast_deep_chamber');opens=gate(30,-24,44,-1,0)|gate(50,-8,42,0,-1)
 points={(x,z)for x in range(30,73)for z in range(42,73)if not(x>65 and z>65)}
 room_body(m,30,72,42,72,-24,-4,opens,points)
 deck(m,46,54,43,48,-8);deck(m,33,48,49,55,-16)
 ramp(m,(45,46),(37,46),-9,-16)
 for x,z in product(range(35,40),range(47,50)):m.step(x,-16,z)
 ramp(m,(37,55),(45,55),-17,-24)
 for x,z in ((40,62),(50,60),(58,48),(64,64)):
  for y in range(-23,-7):m.put(x,y,z,'deepslate_bricks'if y%4 else'chiseled_deepslate')
 for x in range(49,65):
  if x in (52,53,59,60):continue
  for y in (-23,-22,-21):m.put(x,y,62,'deepslate_bricks')
 m.cache('deep relic cache',63,-23,66,'deep');m.cache('collapse salvage',43,-15,52,'ore')
 m.actor('shriek_wraith',55,-23,56);m.actor('crag_burrower',48,-23,65)
 m.node('upper collapse landing',50,-7,44);m.node('deep lower court',61,-23,64);m.node('side bypass',57,-23,61);m.node('western hidden gap',52,-23,62);m.node('eastern hidden gap',59,-23,62)
 return m

def crosscut():
 m=Module('west_crosscut');opens=gate(-35,0,-8,0,-1)|gate(-35,-4,23,0,1)
 room_body(m,-48,-24,-8,23,-4,5,opens)
 # Middle transfer station with visible route above the lower ore branch.
 deck(m,-47,-25,-7,4,0);deck(m,-47,-25,12,22,-4)
 ramp(m,(-35,4),(-35,8),-1,-4)
 for x,z in product(range(-38,-32),range(9,13)):m.step(x,-4,z)
 for x,z in ((-46,-5),(-26,-5),(-46,20),(-26,20)):beam(m,x,z,-3,4);m.lamp(x,3,z)
 for x,z in ((-43,-4),(-41,-4),(-29,18)):
  m.put(x,1 if z<0 else -3,z,'furnace',{'facing':'south','lit':'false'})
 m.cache('crosscut transfer stores',-44,1,0,'tools');m.actor('bone_stitcher',-28,-3,18)
 m.node('transfer upper',-35,1,0);m.node('transfer lower',-35,-3,18)
 return m

TABLES={'tools':reward([('minecraft:iron_ingot',2,4),('minecraft:torch',6,10),('minecraft:coal',2,4)]),
 'ore':reward([('minecraft:raw_iron',4,7),('minecraft:raw_copper',3,5),('minecraft:redstone',2,4)]),
 'rail':reward([('minecraft:rail',8,12),('minecraft:powered_rail',2,4),('minecraft:iron_ingot',2,4)]),
 'deep':reward([('minecraft:diamond',1,1),('riftstrata:fallen_star',3,3),('minecraft:amethyst_shard',2,3),('minecraft:lapis_lazuli',1,1)])}
def finish_architecture(m):
 # Only already-authored solid geology is refinished; never turn a route,
 # resident anchor, container, stair, ladder or rail into a wall.
 roles={
  'north_lift_head':('polished_deepslate','chiseled_deepslate','cut_copper',7,5),
  'western_sorting_hall':('cobbled_deepslate','cracked_deepslate_bricks','deepslate_iron_ore',8,7),
  'northeast_rail_platform':('polished_deepslate','deepslate_tiles','cut_copper',9,5),
  'eastern_switchback_gallery':('deepslate','tuff','cracked_deepslate_tiles',11,4),
  'south_deep_shaft':('cobbled_deepslate','polished_blackstone_bricks','chiseled_deepslate',7,6),
  'southwest_ore_galleries':('deepslate','tuff','deepslate_copper_ore',5,7),
  'southeast_deep_chamber':('polished_blackstone_bricks','cracked_deepslate_bricks','chiseled_deepslate',9,8),
  'west_crosscut':('cobbled_deepslate','cracked_deepslate_bricks','deepslate',6,5)}
 if m.name not in roles:return m
 rough,trim,accent,spacing,band=roles[m.name]
 for (x,y,z),(name,props,be) in list(m.cells.items()):
  if name not in ('deepslate_bricks','deepslate_tiles')or be or props:continue
  if z in (-56,-55) and (abs(x+35)<=1 or abs(x-50)<=1):continue # exact outer handoff stones
  around=[m.cells.get((x+dx,y,z+dz),('outside',))[0]for dx,dz in DIRS]
  above=m.cells.get((x,y+1,z),('outside',))[0]
  if name=='deepslate_tiles'and above in ('air','rail','powered_rail'):
   # Functional floor strips register actual workshop lanes/approaches.
   if x%spacing==0 or z%spacing==0:m.put(x,y,z,trim)
   elif (x*5+z*3)%37<2:m.put(x,y,z,rough)
  elif name=='deepslate_bricks'and 'outside'in around:
   # Geological shell follows coherent strata rather than uniform masonry.
   wave=(y+((x*3+z*2)//8))%band
   if wave in (0,1):m.put(x,y,z,rough)
   elif (x%spacing==0 or z%spacing==0):m.put(x,y,z,trim)
   elif wave==2 and (x*11+z*7+y*3)%29 in (0,1):m.put(x,y,z,accent)
 return m

def modules(arm):
 common=[lift(),sorting(),railhead(),east_gallery(),deep_shaft(),ore_hall(),deepest(),crosscut(),
  straight('lift_sorting',(-1,-26),(-11,-26),8,8),
  straight('lift_rail',(21,-27),(29,-27),16,16),
  straight('rail_gallery',(50,-19),(50,-9),16,16),
  straight('old_rear',(8,23),(8,34),0,0),
  straight('shaft_ore',(-1,44),(-9,44),-12,-12),
  straight('shaft_deep',(23,44),(29,44),-24,-24),
  straight('gallery_deep',(50,36),(50,41),-8,-8),
  straight('sorting_crosscut',(-35,-19),(-35,-9),8,0),
  straight('crosscut_ore',(-35,24),(-35,34),-4,-12)]
 if arm==0:common.append(straight('old_side',(19,15),(29,15),0,0))
 return [front(arm),*(finish_architecture(m)for m in common)]
def validate(arm,mods):
 old=D/'structures/ancient'/f'expansion_mine_{arm}.nbt';_,_,rows,_,_=decoded(old.read_bytes());rows=dict(rows)
 if arm==0:
  for z in (14,15):
   for y in (1,2):assert rows[(18,y,z)]=='deepslate_bricks';rows[(18,y,z)]='air'
 for m in mods:
  for p,(n,props,be)in m.cells.items():
   if p in rows:raise AssertionError(('mine source overlap',m.name,p))
   rows[p]=n
 def free(p):return rows.get(p)in ('air','rail','powered_rail','ladder')
 def stand(p):
  x,y,z=p;return rows.get((x,y-1,z))in FLOORS and free(p)and free((x,y+1,z))and free((x,y+2,z))
 start=(8 if arm==0 else 12,1,-1);assert stand(start)
 def walk(blocked=frozenset()):
  seen={start};q=deque(seen)
  while q:
   x,y,z=q.popleft()
   for dx,dz in DIRS:
    for dy in (0,1,-1):
     p=x+dx,y+dy,z+dz
     if p not in seen and p not in blocked and stand(p):seen.add(p);q.append(p)
  return seen
 seen=walk()
 # Real two independent loops: block one transfer tunnel in the source
 # graph and the corresponding working hall must still be reachable from
 # original core through the opposite branch.
 for bridge,target in [('lift_sorting',(-35,9,-34)),('lift_rail',(49,17,-35))]:
  blocked=frozenset(next(m.cells for m in mods if m.name==bridge));assert target in walk(blocked),(bridge,target)
 # Both approved side gaps lead to the same lower relic cache.
 for gap in (52,59):
  blocked={(x,y,62)for x in (gap,gap+1)for y in range(-23,-20)}
  reached=walk(blocked);assert any((63+a,-23,66+b)in reached for a,b in DIRS)
 # Both physical backed vanilla ladder fallbacks, in addition to stairs.
 lift=next(m for m in mods if m.name=='north_lift_head')
 shaft=next(m for m in mods if m.name=='south_deep_shaft')
 for module,x,z,y0,y1 in [(lift,10,-32,1,16),(shaft,10,46,-23,-1)]:
  for y in range(y0,y1+1):assert module.cells[x,y,z][0]=='ladder' and module.cells[x,y,z-1][0]=='deepslate_bricks'
 for m in mods:
  for name,p in m.nodes.items():assert p in seen,(m.name,name,p)
  for name,p in m.caches.items():
   x,y,z=p;assert any((x+a,y,z+b)in seen for a,b in DIRS),(m.name,name,p)
  for name,p in m.actors:
   assert p in seen,(m.name,name,p)
   if name=='crag_burrower':
    x,y,z=p;assert all(rows[(x+a,y-1,z+b)]=='coarse_dirt'for a,b in product(range(-1,2),range(-1,2)))
 solid=[p for p,n in rows.items()if n!='air'];bounds=[[min(p[i]for p in solid),max(p[i]for p in solid)]for i in range(3)]
 assert bounds[0][1]-bounds[0][0]+1>=120 and bounds[2][1]-bounds[2][0]+1>=120
 return dict(rows=len(rows),occupiedBounds=bounds,standing=len(seen),sourceCaches=sum(len(m.caches)for m in mods)+2,sourceActors=sum(len(m.actors)for m in mods)+1)
def main():
 p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');a=p.parse_args();output={};contracts={}
 for arm in (0,1):
  mods=modules(arm);stats=validate(arm,mods);print(arm,stats);assets=[]
  for m in mods:
   raw,d=m.encode();assets.append(d);path=OUT/(m.name+'.nbt')
   if path in output:assert output[path]==raw
   output[path]=raw
  contracts[str(arm)]=dict(stats=stats,modules=assets)
 for k,t in TABLES.items():output[D/'loot_tables/chests/wilderness'/f'reshape_mine_{k}.json']=(json.dumps(t,indent=2)+'\n').encode()
 output[CONTRACT]=(json.dumps(dict(scope='actual source-only; native integration pending',variants=contracts,outerPorts=[[-35,8,-57],[50,16,-57]]),indent=2)+'\n').encode()
 for path,raw in output.items():
  if a.write:path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(raw)
  else:assert path.read_bytes()==raw,path
if __name__=='__main__':main()
