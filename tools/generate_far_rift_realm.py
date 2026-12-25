#!/usr/bin/env python3
"""Large connected Far Rift realm: original expanded village + eight authored satellite islands.

Every island/bridge exports its own bounded native source asset. Layout cells use
one root-local coordinate frame; each module's exact offset is written in the
contract. No world edits, procedural room shell, new currency, or extra portal.
"""
from pathlib import Path
from collections import deque
from itertools import product
from hashlib import sha256
import argparse,gzip,json
from generate_ancient import Build,value,T,B,L,C
from rework_dungeon_spaces import decoded
from generate_far_rift_village_district import BASE,DIRS,FENCE,BARREL,stairs,reward
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
OUT=D/'structures/far_rift/realm';CONTRACT=R/'docs/world/reshape/far-rift-realm-contract.json'
FLOORS={'end_stone','end_stone_bricks','cobbled_deepslate','polished_blackstone_bricks','chiseled_deepslate','dark_oak_planks','spruce_planks','cut_copper','deepslate_brick_stairs','dark_oak_stairs','dark_oak_slab','blackstone','smooth_basalt','cobblestone'}
class Canvas:
 def __init__(self,name):self.name=name;self.cells={};self.residents=[];self.caches={};self.nodes={}
 def put(self,x,y,z,n,p=None,be=None):self.cells[x,y,z]=(n,p or {},be)
 def path(self,x,y,z,n='dark_oak_planks',f=None,base='cobbled_deepslate'):
  self.put(x,y,z,n,stairs(f)if f else None);self.put(x,y-1,z,base)
  for h in (1,2,3):self.put(x,y+h,z,'air')
 def rail(self,x,y,z):self.put(x,y,z,'dark_oak_fence',FENCE)
 def lamp(self,x,y,z,soul=False):self.put(x,y,z,'soul_lantern'if soul else'lantern',{'hanging':'false','waterlogged':'false'})
 def cache(self,name,x,y,z,table):
  self.put(x,y,z,'barrel',BARREL,{'id':T('minecraft:barrel'),'LootTable':T('riftstrata:chests/wilderness/far_rift_realm_'+table)})
  self.caches[name]=[x,y,z]
 def actor(self,m,x,y,z):self.residents.append((m,(x,y,z)))
 def node(self,name,x,y,z):self.nodes[name]=[x,y,z]
 def encode(self):
  p=list(self.cells);lo=tuple(min(v[i]for v in p)for i in range(3));hi=tuple(max(v[i]for v in p)for i in range(3));size=tuple(b-a+1 for a,b in zip(lo,hi))
  b=Build(size)
  for q,(n,props,be)in self.cells.items():b.put(*(a-k for a,k in zip(q,lo)),n,props,be)
  for mob,pos in self.residents:
   q=tuple(a-k for a,k in zip(pos,lo));b.entity('riftstrata:'+mob,(q[0]+.5,q[1],q[2]+.5),q)
  raw=gzip.compress(b'\x0a\x00\x00'+value(10,b.to_data()),compresslevel=9,mtime=0)
  return raw,{'asset':'riftstrata:far_rift/realm/'+self.name,'offset':lo,'size':size,'rows':len(self.cells),'residents':[{'id':'riftstrata:'+m,'feet':q}for m,q in self.residents],'caches':self.caches,'nodes':self.nodes,'sha256':sha256(raw).hexdigest(),'rawSha256':sha256(gzip.decompress(raw)).hexdigest()}
def polygon(vertices):
 # Integer source raster of a hand-authored outline; no building shell reuse.
 def inside(x,z):
  yes=False
  for (a,b),(c,d) in zip(vertices,vertices[1:]+vertices[:1]):
   if (b>z)!=(d>z) and x<(c-a)*(z-b)/(d-b)+a:yes=not yes
  return yes
 return {(x,z)for x in range(min(x for x,z in vertices),max(x for x,z in vertices)+1)for z in range(min(z for x,z in vertices),max(z for x,z in vertices)+1)if inside(x+.5,z+.5)}
def island(name,verts,y,depth,rock,gates,top='end_stone'):
 c=Canvas(name);points=polygon(verts)
 # Site-specific cliffs and coves read differently from the ring. These
 # remove only outer substrate away from all declared bridge gates.
 cut={
  'north_harbor':lambda x,z:(x<18 and z<-50)or(20<=x<=27 and z<-55),
  'northeast_observatory':lambda x,z:x>118 and z>-25,
  'east_broken_court':lambda x,z:x>118 and z<31,
  'southeast_foundry':lambda x,z:x>118 and z>115,
  'south_waypoint':lambda x,z:x<10 and z>114,
  'southwest_refuge':lambda x,z:x<-54 and z<92,
  'west_crystal_garden':lambda x,z:x<-54 and z>54,
  'northwest_watch':lambda x,z:x<-53 and z<-49,
 }[name]
 points={p for p in points if not cut(*p)}
 # Each declared edge opening has exact five-wide source floor/head and
 # joins a real adjacent bridge, never an authored dead lip.
 for x,z,dx,dz in gates:
  for along in range(3):
   for lane in range(-2,3):points.add((x-dx*along-dz*lane,z-dz*along+dx*lane))
 for x,z in points:c.path(x,y,z,top,base=rock)
 inner=set(points)
 for h in range(2,depth+1):
  if h%2==0:inner={p for p in inner if all((p[0]+a,p[1]+b)in inner for a,b in DIRS)}
  for x,z in inner:c.put(x,y-h,z,'end_stone'if h%3==0 else rock)
 protected={(x-dx*a-dz*b,z-dz*a+dx*b)for x,z,dx,dz in gates for a in range(3)for b in range(-2,3)}
 for x,z in points:
  if (x,z)not in protected and (x+z)%4==0 and any((x+a,z+b)not in points for a,b in DIRS):c.rail(x,y+1,z)
 for x,z,dx,dz in gates:c.node(f'gate_{x}_{z}',x,y+1,z)
 return c
def span(c,x0,x1,z0,z1,y,material='dark_oak_planks'):
 for x,z in product(range(x0,x1+1),range(z0,z1+1)):c.path(x,y,z,material)
def post(c,x,z,y0,y1,material='stripped_dark_oak_log'):
 for y in range(y0,y1+1):c.put(x,y,z,material,{'axis':'y'}if material.endswith('_log')else None)
def harbor():
 c=island('north_harbor',[(7,-45),(14,-58),(29,-60),(43,-57),(54,-48),(56,-35),(49,-25),(35,-20),(18,-24),(7,-34)],12,9,'smooth_basalt',[(31,-21,0,1),(55,-35,1,0),(7,-40,-1,0),(31,-60,0,-1)])
 # Open dock hall with parallel working rails and overhanging crane track.
 span(c,18,44,-47,-29,12,'spruce_planks')
 for x,z in ((18,-47),(18,-29),(44,-47),(44,-29),(31,-47),(31,-29)):post(c,x,z,13,19)
 for x in range(18,45):
  for z in (-47,-29):c.put(x,19,z,'stripped_dark_oak_log',{'axis':'x'})
 for x in (18,31,44):
  for z in range(-47,-28):c.put(x,19,z,'stripped_dark_oak_log',{'axis':'z'})
 for z in range(-47,-40):
  for x in range(18,45):c.put(x,20+(1 if z==-45 else 0),z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 for x in (22,28,35,41):
  for y in (15,16,17,18):c.put(x,y,-38,'chain',{'axis':'y','waterlogged':'false'})
  c.put(x,14,-38,'cut_copper');c.put(x,13,-38,'dark_oak_planks')
 for x,z in ((20,-33),(24,-34),(38,-33),(42,-35)):c.put(x,13,z,'crafting_table')
 # Harbor's loading crane and partial sail awning form a tall recognisable
 # industrial silhouette while the dock remains open to the sky.
 for y in range(13,24):c.put(17,y,-38,'stripped_dark_oak_log',{'axis':'y'})
 for x in range(17,29):c.put(x,23,-38,'stripped_dark_oak_log',{'axis':'x'})
 for h in range(19,23):c.put(27,h,-38,'chain',{'axis':'y','waterlogged':'false'})
 c.put(27,18,-38,'cut_copper')
 for x,z in product(range(20,24),range(-43,-39)):
  if (x+z)%4!=0:c.put(x,21,z,'white_wool')
 for x,z in ((19,-31),(21,-31),(41,-31),(43,-31),(43,-45)):
  c.put(x,13,z,'dark_oak_planks');c.put(x,14,z,'cut_copper')
 # Bent wharf at lower platform, visible side access rather than a sealed room.
 for x,z in product(range(37,49),range(-54,-49)):c.path(x,9,z,'dark_oak_planks')
 for i,z in enumerate(range(-48,-51,-1)):
  for x in (42,43,44):c.path(x,11-i,z,'deepslate_brick_stairs','south')
 # The cut lower cargo floor moved down three blocks: replace the two
 # inherited orphan upper fences with actual lower-edge guards.
 for x,z in ((46,-54),(48,-52)):
  assert c.cells[(x,9,z)][0]=='dark_oak_planks';c.put(x,13,z,'air');c.rail(x,10,z)
 # Actual articulated moored cargo vessel: pointed ends, curved full
 # timber hull, open raised deck, gangplank, central mast and backed rail.
 # It occupies the harbor's existing north working footprint, no new island.
 hull={(x,z)for x in range(19,43)for z in range(-50,-43)
       if min(x-19,42-x)>=abs(z+47)//2}
 for x,z in hull:
  if abs(z+47)<=1:c.put(x,13,z,'stripped_dark_oak_log',{'axis':'x'})
  c.put(x,14,z,'dark_oak_planks')
  c.path(x,15,z,'spruce_planks')
  if any((x+a,z+b)not in hull for a,b in DIRS):
   c.put(x,16,z,'dark_oak_planks')
   if x not in (29,30,31,32,33):c.rail(x,17,z)
 for i,z in enumerate(range(-42,-46,-1)):
  for x in (30,31,32):c.path(x,12+i,z,'dark_oak_stairs','north')
 for x in (30,31,32):c.path(x,15,-45,'spruce_planks')
 # Bowsprit and compact standing mast above the native elevated deck.
 for x in range(19,23):c.put(x,16,-47,'stripped_dark_oak_log',{'axis':'x'})
 for y in range(16,23):c.put(35,y,-47,'stripped_dark_oak_log',{'axis':'y'})
 for x in range(31,40):c.put(x,22,-47,'stripped_dark_oak_log',{'axis':'x'})
 for x,y in ((33,21),(34,21),(36,21),(37,21),(34,20),(36,20),(34,19),(36,19)):
  c.put(x,y,-47,'white_wool')
 c.node('moored cargo deck',32,16,-47)
 c.cache('dock stores',24,13,-32,'harbor');c.cache('lower cargo',47,10,-52,'salvage')
 c.actor('rift_hound',27,13,-35);c.actor('lost_sentinel',38,13,-43)
 c.node('lower cargo walk',45,10,-52);c.node('dock hall',31,13,-35)
 for x,z in ((18,-45),(42,-45),(32,-27),(49,-35)):c.lamp(x,13,z)
 return c
def observatory():
 c=island('northeast_observatory',[(72,-44),(78,-56),(91,-60),(107,-57),(121,-48),(125,-35),(120,-22),(108,-11),(89,-10),(75,-23)],17,12,'blackstone',[(72,-35,-1,0),(96,-10,0,1)])
 # Octagonal base rises as accessible outer stair ring around an open broken
 # observatory shaft; the roof level is an actual viewing deck.
 for x,z in product(range(88,109),range(-46,-25)):
  if abs(x-98)+abs(z+36)<=16:c.path(x,17,z,'polished_blackstone_bricks')
 for x,z in ((91,-45),(105,-45),(109,-39),(109,-30),(103,-26),(92,-26),(88,-33),(88,-41)):
  post(c,x,z,18,30,'polished_blackstone_bricks');c.put(x,31,z,'chiseled_deepslate')
 for x in range(92,106):c.put(x,30,-45,'polished_blackstone_bricks')
 for z in range(-39,-29):c.put(109,30,z,'polished_blackstone_bricks')
 for x in range(92,104):c.put(x,30,-26,'polished_blackstone_bricks')
 # Two asymmetric fallen skyline ribs: higher broken crescent to the north
 # and one intact viewing pier to the east. Open centre/side sightline remains.
 for x,y in ((91,32),(92,33),(93,34),(94,35),(95,35),(96,36),(97,36),(98,35),(99,35),(100,34),(101,33),(102,32)):
  c.put(x,y,-45,'polished_blackstone_bricks')
  if x in (91,102):
   for yy in range(31,y):c.put(x,yy,-45,'polished_blackstone_bricks')
 for y in range(31,35):c.put(109,y,-30,'chiseled_deepslate'if y==34 else'polished_blackstone_bricks')
 for x,z in ((90,-43),(106,-43),(107,-28),(90,-28)):
  for y in range(18,23):c.put(x,y,z,'chiseled_deepslate'if y==22 else'polished_blackstone_bricks')
 # Stair flight wraps from lower entrance up two changes of direction.
 for i,x in enumerate(range(88,95)):
  for z in (-35,-34,-33):c.path(x,18+i,z,'deepslate_brick_stairs','east')
 for x,z in product(range(95,101),range(-35,-30)):c.path(x,24,z,'polished_blackstone_bricks')
 for i,z in enumerate(range(-30,-25)):
  for x in (98,99,100):c.path(x,25+i,z,'deepslate_brick_stairs','south')
 for x,z in product(range(96,106),range(-25,-21)):c.path(x,29,z,'polished_blackstone_bricks')
 for x in range(96,106):c.rail(x,30,-22)
 for z in range(-25,-21):c.rail(105,30,z)
 # The existing high stair now reaches a real annular platform and
 # unmistakable copper meridian instrument, not an isolated bar frame.
 for x,z in product(range(95,109),range(-32,-21)):
  if not(12<=((x-101)**2+(z+27)**2)<=65):continue
  if 97<=x<=101 and -32<=z<=-26:continue # original climbing aperture
  c.path(x,29,z,'polished_blackstone_bricks')
 for x,z in product(range(102,108),range(-30,-24)):c.path(x,29,z,'polished_blackstone_bricks')
 for x,z in product(range(96,106),range(-25,-22)):c.path(x,29,z,'polished_blackstone_bricks')
 for x,z in ((96,-22),(106,-22)):
  for y in range(30,34):c.put(x,y,z,'cut_copper')
  c.put(x,34,z,'chiseled_deepslate')
 for x,y in ((97,34),(98,35),(99,36),(100,36),(101,36),(102,36),(103,35),(104,34),(105,34)):
  c.put(x,y,-22,'cut_copper')
 for x in (98,104):c.put(x,34,-22,'cut_copper')
 for x,y in ((99,35),(103,36),(104,35)):c.put(x,y,-22,'cut_copper')
 c.put(101,35,-22,'amethyst_block')
 # Real observation floor and rail flank around the original cache; no
 # solid central object blocks the optical sightline or stair.
 for z in range(-30,-23):c.rail(108,30,z)
 for x in range(96,106):c.path(x,29,-21,'polished_blackstone_bricks');c.rail(x,30,-21)
 for z in range(-25,-21):
  if z!=-24:c.path(95,29,z,'polished_blackstone_bricks');c.rail(95,30,z)
 c.node('meridian sightline',104,30,-28)
 c.cache('upper chart stand',103,30,-24,'observatory');c.cache('repair chest',93,18,-44,'salvage')
 c.actor('lost_sentinel',84,18,-31);c.actor('rift_hound',113,18,-35)
 c.node('roof observation',101,30,-24);c.node('middle stair landing',97,25,-33)
 for x,z in ((91,-42),(105,-42),(92,-27),(108,-32)):c.lamp(x,18,z,True)
 return c
def court():
 c=island('east_broken_court',[(75,28),(83,19),(96,18),(110,21),(123,30),(125,43),(118,56),(104,68),(89,67),(76,54),(72,41)],14,10,'blackstone',[(96,18,0,-1),(96,68,0,1)])
 # Layered processional court: outer arcades offer cover, central gate frames
 # a raised open hall, two side walks give independent engagement routes.
 for x0,x1,z0,z1 in ((83,88,26,57),(109,114,26,57),(94,102,26,57),(89,108,30,33),(89,108,47,50)):
  span(c,x0,x1,z0,z1,14,'polished_blackstone_bricks')
 for x in (83,114):
  for z in (27,34,41,48,55):
   post(c,x,z,15,21,'polished_blackstone_bricks');c.put(x,22,z,'chiseled_deepslate')
  for z in range(27,56):c.put(x,22,z,'polished_blackstone_bricks')
 # Two non-enclosed defensive side alcoves and processional arch. They
 # create alternative cover lines without copying the observatory shape.
 for x in (88,109):
  for z in range(29,42):
   if z in (33,34,38,39):continue
   for y in (15,16,17,18):c.put(x,y,z,'polished_blackstone_bricks')
  for z in range(29,42):c.put(x,19,z,'chiseled_deepslate'if z%4==1 else'polished_blackstone_bricks')
 for x in (91,105):
  for y in range(15,23):c.put(x,y,38,'polished_blackstone_bricks')
 for x in (92,104):c.put(x,21,38,'polished_blackstone_bricks');c.put(x,22,38,'polished_blackstone_bricks')
 for x in range(93,104):c.put(x,23,38,'polished_blackstone_bricks')
 for x,z in product(range(91,106),range(43,56)):c.path(x,19,z,'polished_blackstone_bricks')
 for x in (91,105):
  for z in (43,49,55):
   post(c,x,z,15,26,'polished_blackstone_bricks');c.put(x,27,z,'chiseled_deepslate')
 for x in range(91,106):c.put(x,26,55,'polished_blackstone_bricks')
 for i,z in enumerate(range(38,43)):
  for x in (97,98,99):c.path(x,15+i,z,'deepslate_brick_stairs','south')
 # Lower side stair allows retreat if central guard holds main gate.
 for i,z in enumerate(range(42,47)):
  for x in (88,89,90):c.path(x,15+i,z,'deepslate_brick_stairs','south')
 for x,z in product(range(88,94),range(47,50)):c.path(x,19,z,'polished_blackstone_bricks')
 for x in range(91,106):c.rail(x,20,55)
 c.cache('upper court cache',103,20,52,'court');c.cache('outer guard stores',85,15,37,'salvage')
 c.actor('court_guard',98,15,34);c.actor('lost_sentinel',109,15,50)
 c.node('upper court',98,20,51);c.node('alternate western stair',90,20,48)
 for x,z in ((86,31),(111,31),(86,54),(110,54)):c.lamp(x,15,z,True)
 return c
def foundry():
 c=island('southeast_foundry',[(74,92),(83,84),(96,83),(111,85),(124,97),(125,109),(116,120),(103,124),(89,123),(75,113),(71,102)],8,7,'basalt',[(96,83,0,-1),(71,102,-1,0)])
 # Long open transport line, actual native rails and vertical feed platform.
 for x0,x1,z0,z1 in ((82,116,99,103),(84,100,94,98),(104,116,94,99),(85,113,106,112)):
  span(c,x0,x1,z0,z1,8,'cobbled_deepslate')
 for x in range(83,116):c.put(x,9,101,'rail',{'shape':'east_west','waterlogged':'false'})
 for x,z in ((84,95),(84,108),(111,95),(111,108)):post(c,x,z,9,16,'stripped_dark_oak_log')
 for x in range(84,112):
  for z in (95,108):c.put(x,16,z,'stripped_dark_oak_log',{'axis':'x'})
 for z in range(95,109):
  for x in (84,111):c.put(x,16,z,'stripped_dark_oak_log',{'axis':'z'})
 # Two masonry flues and actual upper feed chute distinguish the smelting
 # works from the timber harbor. The low rail lane stays continuously clear.
 for x,z in ((86,105),(114,96)):
  for dx,dz in ((0,0),(0,1),(1,0),(1,1)):
   for y in range(9,20):c.put(x+dx,y,z+dz,'blackstone'if y%4 else'cut_copper')
  for dx,dz in ((0,0),(0,1),(1,0),(1,1)):c.put(x+dx,20,z+dz,'chiseled_deepslate')
 for x in range(106,113):c.put(x,16,97,'cut_copper')
 for x,z in product(range(101,112),range(95,99)):c.path(x,13,z,'dark_oak_planks')
 for i,x in enumerate(range(96,101)):
  for z in (96,97,98):c.path(x,9+i,z,'deepslate_brick_stairs','east')
 for x in range(101,112):c.rail(x,14,95)
 for x,z,n in ((88,96,'blast_furnace'),(90,96,'smithing_table'),(92,96,'anvil'),(94,96,'grindstone')):
  props={'facing':'south','lit':'false'}if n=='blast_furnace'else {'facing':'south'}if n=='anvil'else {'face':'floor','facing':'south'}if n=='grindstone' else None
  c.put(x,9,z,n,props)
 c.cache('forge stock',87,9,109,'foundry');c.cache('loading platform',109,14,97,'salvage')
 c.actor('rift_hound',92,9,108);c.actor('lost_sentinel',106,9,105)
 c.node('upper loading platform',106,14,97);c.node('rail crossing',99,9,100)
 for x,z in ((84,96),(111,96),(85,107),(113,108)):c.lamp(x,9,z)
 return c
def waypoint():
 c=island('south_waypoint',[(4,95),(12,86),(28,85),(44,87),(56,97),(57,110),(47,120),(33,124),(16,121),(5,112),(3,102)],12,9,'smooth_basalt',[(31,85,0,-1),(56,102,1,0),(3,102,-1,0),(31,124,0,1)])
 # Market court, low separate shelter bays and visible central supply marker.
 for x0,x1,z0,z1 in ((15,25,94,104),(34,44,94,104),(26,35,94,113),(18,42,108,112)):
  span(c,x0,x1,z0,z1,12,'end_stone_bricks')
 for x,z in ((16,95),(23,95),(16,100),(23,100),(36,95),(43,95),(36,100),(43,100)):
  post(c,x,z,13,16)
 for x,z in product(range(16,24),range(95,101)):c.put(x,17,z,'spruce_slab',{'type':'bottom','waterlogged':'false'})
 for x,z in product(range(36,44),range(95,101)):c.put(x,17,z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 # Irregular shelter extensions follow the two market bays, leaving a
 # continuous central public crossing and an actual roofed rest pocket.
 for x,z in ((14,98),(14,104),(26,104),(34,104),(45,98),(45,104)):
  post(c,x,z,13,16)
 for x,z in product(range(14,23),range(101,105)):c.put(x,16,z,'spruce_slab',{'type':'bottom','waterlogged':'false'})
 for x,z in product(range(38,46),range(101,105)):c.put(x,16,z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 for x,z,n in ((18,96,'crafting_table'),(20,96,'cartography_table'),(39,96,'furnace'),(41,96,'grindstone')):
  props={'facing':'south','lit':'false'}if n=='furnace'else {'face':'floor','facing':'south'}if n=='grindstone'else None
  c.put(x,13,z,n,props)
 for x,z in ((28,108),(34,108)):
  post(c,x,z,13,19,'polished_blackstone_bricks');c.put(x,20,z,'chiseled_deepslate')
 for x in range(28,35):c.put(x,19,108,'polished_blackstone_bricks')
 c.cache('return provisions',31,13,107,'return');c.cache('traveler stores',19,13,98,'waypoint')
 c.actor('rift_hound',25,13,110);c.node('market center',31,13,103);c.node('return cache approach',30,13,107)
 for x,z in ((15,94),(44,94),(15,113),(44,113)):c.lamp(x,13,z)
 return c
def refuge():
 c=island('southwest_refuge',[(-60,97),(-54,86),(-40,83),(-25,85),(-14,94),(-12,108),(-23,121),(-39,124),(-54,118),(-60,108)],8,7,'basalt',[(-14,102,1,0),(-35,83,0,-1)])
 # Low shelter grows along a fractured ridge instead of a square room.
 span(c,-52,-23,92,113,8,'end_stone_bricks')
 for x,z in ((-52,94),(-44,92),(-35,94),(-26,92),(-50,111),(-40,113),(-29,111)):
  post(c,x,z,9,15,'cobbled_deepslate')
 for x in range(-52,-25):
  for z in (94,95,96,110,111):c.put(x,15+(1 if z in (95,110)else 0),z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 for x in range(-50,-27):
  if x not in (-45,-44,-34,-33):c.put(x,9,110,'cobbled_deepslate')
 # Protected rock shoulder and partial shelter facade, open above the
 # two exact lower stair approaches. The refuge feels lower and more enclosed.
 for x,z in ((-52,93),(-50,92),(-29,92),(-27,94)):
  for h in range(9,17):c.put(x,h,z,'cobbled_deepslate'if h<15 else'basalt',{'axis':'y'}if h>=15 else None)
 for x in range(-50,-30):
  if x not in (-46,-45,-38,-37):
   for h in (9,10,11):c.put(x,h,92,'cobbled_deepslate')
 # Raised sheltered ledge reached from western stairs; multiple exits stay open.
 for x,z in product(range(-48,-36),range(101,106)):c.path(x,12,z,'dark_oak_planks')
 for i,x in enumerate(range(-52,-48)):
  for z in (102,103,104):c.path(x,9+i,z,'deepslate_brick_stairs','east')
 for x in range(-48,-36):c.rail(x,13,105)
 for x,z in ((-48,96),(-39,96),(-30,96)):c.put(x,9,z,'crafting_table')
 # A low concealed refuge reserve cut through an actual rocky rib. Two
 # independent stair mouths reconnect with the lower public shelter court.
 # Retaining shell follows the irregular alcove, not a generic room module.
 chamber={(x,z)for x in range(-47,-36)for z in range(105,111)}|{(x,z)for x in range(-45,-39)for z in (111,112)}
 for x,z in chamber:
  c.put(x,4,z,'cobbled_deepslate')
  for h in (5,6,7):c.put(x,h,z,'air')
  for a,b in DIRS:
   q=(x+a,z+b)
   if q not in chamber and not (q[0] in (-48,-36)and q[1] in (106,107,108)):
    for h in (4,5,6,7):c.put(q[0],h,q[1],'cobbled_deepslate')
 for i,x in enumerate(range(-51,-47)):
  for z in (106,107,108):c.path(x,7-i,z,'deepslate_brick_stairs','west')
 for i,x in enumerate(range(-36,-32)):
  for z in (106,107,108):c.path(x,5+i,z,'deepslate_brick_stairs','east')
 for z in (105,106,107):
  for h in (5,6):c.put(-43,h,z,'cobbled_deepslate')
 c.lamp(-46,5,110,True);c.lamp(-38,5,109,True)
 c.cache('concealed lower reserve',-44,5,111,'return')
 c.node('west concealed stair lower',-47,5,107);c.node('east concealed stair lower',-37,5,107)
 c.node('concealed chamber return',-41,5,109)
 c.cache('shelter provisions',-30,9,109,'refuge');c.cache('upper reserve',-38,13,103,'return')
 c.actor('rift_hound',-34,9,99);c.node('sheltered upper ledge',-41,13,102);c.node('lower refuge',-39,9,99)
 for x,z in ((-50,97),(-29,97),(-49,109),(-28,109)):c.lamp(x,9,z)
 return c
def garden():
 c=island('west_crystal_garden',[(-60,31),(-52,20),(-38,18),(-24,21),(-14,31),(-12,45),(-20,58),(-35,65),(-49,61),(-60,49)],16,12,'smooth_basalt',[(-35,18,0,-1),(-35,65,0,1)])
 # Curved raised crystal terraces with an inner quiet lane and outward cover.
 for x0,x1,z0,z1 in ((-48,-39,30,38),(-39,-31,35,45),(-33,-24,30,38),(-43,-29,44,48)):
  span(c,x0,x1,z0,z1,16,'end_stone_bricks')
 for x,z in ((-46,33),(-44,43),(-35,30),(-32,46),(-25,36),(-28,50)):
  for a,b in ((0,0),(1,0),(-1,0),(0,1),(0,-1)):c.put(x+a,17,z+b,'smooth_basalt')
  for h in (18,19,20):c.put(x,h,z,'amethyst_block'if h==20 else'basalt',{'axis':'y'}if h!=20 else None)
 # Uneven crystalline ridge and open garden lane; spires are native
 # terrain-like blocks with small actual crystal tips, not a decorative room.
 for x,z,h in ((-50,39,5),(-47,46,7),(-42,29,6),(-26,30,8),(-22,47,5)):
  for y in range(17,17+h):c.put(x,y,z,'basalt',{'axis':'y'})
  c.put(x,17+h,z,'amethyst_block')
  for a,b in ((1,0),(-1,0),(0,1),(0,-1)):c.put(x+a,17,z+b,'smooth_basalt')
 for x,z in product(range(-43,-29),range(44,48)):c.path(x,19,z,'end_stone_bricks')
 for i,z in enumerate(range(41,44)):
  for x in (-36,-35,-34):c.path(x,17+i,z,'deepslate_brick_stairs','south')
 for x in range(-43,-29):c.rail(x,20,47)
 for x,z in ((-48,37),(-23,43),(-43,27),(-27,55)):
  c.put(x,16,z,'end_stone');c.put(x,17,z,'chorus_flower',{'age':'0'})
 c.cache('crystal station',-31,20,45,'garden');c.cache('garden stores',-40,17,34,'waypoint')
 c.actor('lost_sentinel',-38,17,38);c.actor('rift_hound',-30,17,53)
 c.actor('star_deer',-40,17,37);c.actor('crystal_butterfly',-33,17,34)
 c.node('crystal terrace',-35,20,45);c.node('quiet garden lane',-35,17,35)
 for x,z in ((-47,31),(-25,32),(-46,50),(-24,50)):c.lamp(x,17,z,True)
 return c
def watch():
 c=island('northwest_watch',[(-60,-43),(-53,-55),(-39,-59),(-24,-56),(-13,-46),(-12,-31),(-24,-20),(-36,-12),(-50,-18),(-60,-31)],16,11,'blackstone',[(-35,-12,0,1),(-13,-40,1,0)])
 # Broken tall watchtower has offset interior stair and open lookout, unlike
 # the broad court/observatory. One patrol can be seen from the bridge.
 span(c,-47,-25,-45,-26,16,'polished_blackstone_bricks')
 for x,z in ((-45,-43),(-29,-43),(-45,-29),(-29,-29)):
  post(c,x,z,17,29,'polished_blackstone_bricks');c.put(x,30,z,'chiseled_deepslate')
 for x in range(-45,-28):c.put(x,28,-43,'polished_blackstone_bricks')
 for z in range(-43,-28):c.put(-45,28,z,'polished_blackstone_bricks')
 # Vertical watch buttresses and narrow arrow slit faces make this a
 # fortification rather than the open observatory arcade. Main stairs remain open.
 for z in range(-43,-28):
  if z in (-37,-36,-35):continue
  for y in range(17,28):
   if z in (-41,-33,-30)and y in (22,23,24):continue
   c.put(-45,y,z,'polished_blackstone_bricks')
 for x in range(-45,-28):
  if x in (-39,-38,-37):continue
  for y in range(17,28):
   if x in (-43,-35,-31)and y in (21,22,23):continue
   c.put(x,y,-43,'polished_blackstone_bricks')
 for x,z,h in ((-46,-42,29),(-46,-30,27),(-30,-44,29)):
  for y in range(17,h):c.put(x,y,z,'chiseled_deepslate'if y%5==1 else'polished_blackstone_bricks')
  c.put(x,h,z,'chiseled_deepslate')
 # Two stepped flights and an actual turning balcony.
 for i,x in enumerate(range(-44,-36)):
  for z in (-37,-36,-35):c.path(x,17+i,z,'deepslate_brick_stairs','east')
 for x,z in product(range(-36,-30),range(-37,-32)):c.path(x,24,z,'polished_blackstone_bricks')
 for i,z in enumerate(range(-32,-27)):
  for x in (-34,-33,-32):c.path(x,25+i,z,'deepslate_brick_stairs','south')
 for x,z in product(range(-37,-28),range(-27,-23)):c.path(x,29,z,'polished_blackstone_bricks')
 for x in range(-37,-28):c.rail(x,30,-24)
 # Lower guardroom real enclosure with a single actual inner doorway
 # and arrow slit faces. Existing patrol chest stays reachable.
 for x,z in product(range(-45,-38),range(-43,-37)):
  if x not in (-45,-39)and z not in (-43,-38):continue
  if x==-39 and z in (-41,-40):continue
  for y in range(17,24):
   if y in (20,21)and (x==-45 or z==-43)and (x+z)%3==0:continue
   c.put(x,y,z,'polished_blackstone_bricks')
 for x,z in product(range(-45,-38),range(-43,-37)):c.put(x,24,z,'chiseled_deepslate')
 # Real upper covered defensive lookout volume, offset stairwell open;
 # four narrow sight openings and stone crenellations.
 for x,z in product(range(-40,-25),range(-31,-23)):
  if -35<=x<=-31 and z<=-28:continue
  c.path(x,29,z,'polished_blackstone_bricks')
 for x,z in product(range(-40,-25),range(-31,-23)):
  if x not in (-40,-26)and z not in (-31,-24):continue
  if z==-31 and -35<=x<=-31:continue
  for y in range(30,35):
   if y in (32,33)and ((x in (-40,-26)and z in (-29,-26))or(z==-24 and x in (-37,-33,-29))):
    continue
   c.put(x,y,z,'chiseled_deepslate'if y in (30,34)else'polished_blackstone_bricks')
 for x,z in product(range(-40,-25),range(-31,-23)):
  if -35<=x<=-31 and z<=-28:continue
  c.put(x,35,z,'polished_blackstone_bricks')
 for x in range(-40,-25,3):
  for z in (-31,-24):
   if c.cells.get((x,35,z),('air',))[0]=='polished_blackstone_bricks':c.put(x,36,z,'chiseled_deepslate')
 for z in range(-30,-23,3):
  for x in (-40,-26):c.put(x,36,z,'chiseled_deepslate')
 # Four masonry pylons and stepped external buttresses reach the
 # island's actual floor under the covered upper lookout; it is a defensible
 # tower on a floating island, not a second floating room.
 for x,z in ((-39,-30),(-27,-30),(-39,-25),(-27,-25)):
  c.path(x,16,z,'polished_blackstone_bricks')
  for y in range(17,29):c.put(x,y,z,'polished_blackstone_bricks'if y%4!=0 else'chiseled_deepslate')
  out=-1 if x==-39 else 1
  for y in range(17,24):c.put(x+out,y,z,'polished_blackstone_bricks')
  for y in range(17,20):c.put(x+2*out,y,z,'chiseled_deepslate')
 # Accessible east and west lookout ends behind the protected slit.
 c.node('covered west lookout',-38,30,-26);c.node('covered east lookout',-28,30,-26)
 c.cache('upper sentinel cache',-30,30,-26,'watch');c.cache('patrol stores',-43,17,-41,'salvage')
 c.actor('lost_sentinel',-41,17,-32);c.actor('rift_hound',-26,17,-39)
 c.node('upper lookout',-33,30,-26);c.node('turning balcony',-33,25,-35)
 for x,z in ((-44,-42),(-30,-42),(-44,-30),(-30,-30)):c.lamp(x,17,z,True)
 return c

def bridge(name,a,b,ya,yb):
 c=Canvas(name);ax,az=a;bx,bz=b;assert (ax==bx)!=(az==bz)
 dx=(bx>ax)-(bx<ax);dz=(bz>az)-(bz<az);length=abs(bx-ax)+abs(bz-az)+1
 assert length>=abs(yb-ya)+2
 for i in range(length):
  x=ax+i*dx;z=az+i*dz
  # Begin and end at each exact island floor grade.
  y=ya+((yb>ya)-(yb<ya))*min(abs(yb-ya),max(0,i-1));step=i>=2 and i<=abs(yb-ya)+1
  facing={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[(dx if yb>=ya else -dx,dz if yb>=ya else -dz)]
  for lane in range(-2,3):
   u=x-dz*lane;v=z+dx*lane;c.path(u,y,v,'deepslate_brick_stairs'if step else'dark_oak_planks',facing if step else None)
   if abs(lane)==2:c.rail(u,y+1,v)
  if i%7==3:
   for lane in (-2,2):u=x-dz*lane;v=z+dx*lane;c.put(u,y+2,v,'dark_oak_fence',FENCE);c.lamp(u,y+3,v)
  if length>=20 and i in (length//2-1,length//2,length//2+1):
   for lane in (-3,3):u=x-dz*lane;v=z+dx*lane;c.path(u,y,v,'polished_blackstone_bricks');c.rail(u,y+1,v)
 c.node('bridge_a',ax,ya+1,az);c.node('bridge_b',bx,yb+1,bz)
 return c

def guard_arrivals(c):
 gate_dir={
  'north_harbor':[(31,-21,0,1),(55,-35,1,0),(7,-40,-1,0),(31,-60,0,-1)],
  'northeast_observatory':[(72,-35,-1,0),(96,-10,0,1)],
  'east_broken_court':[(96,18,0,-1),(96,68,0,1)],
  'southeast_foundry':[(96,83,0,-1),(71,102,-1,0)],
  'south_waypoint':[(31,85,0,-1),(56,102,1,0),(3,102,-1,0),(31,124,0,1)],
  'southwest_refuge':[(-14,102,1,0),(-35,83,0,-1)],
  'west_crystal_garden':[(-35,18,0,-1),(-35,65,0,1)],
  'northwest_watch':[(-35,-12,0,1),(-13,-40,1,0)]}
 for x,z,dx,dz in gate_dir[c.name]:
  y=c.nodes[f'gate_{x}_{z}'][1]-1
  for step,lane in product(range(3),(-2,2)):
   u=x-dx*step-dz*lane;v=z-dz*step+dx*lane
   assert c.cells[(u,y,v)][0]in FLOORS,(c.name,'gate flank support',u,y,v)
   c.rail(u,y+1,v)
 return c
def all_modules():
 return [*(guard_arrivals(c)for c in (harbor(),observatory(),court(),foundry(),waypoint(),refuge(),garden(),watch())),
  bridge('central_north',(31,-1),(31,-20),12,12),
  bridge('harbor_observatory',(56,-35),(71,-35),12,17),
  bridge('observatory_court',(96,-9),(96,17),17,14),
  bridge('court_foundry',(96,69),(96,82),14,8),
  bridge('foundry_waypoint',(70,102),(57,102),8,12),
  bridge('central_south',(31,65),(31,84),12,12),
  bridge('waypoint_refuge',(2,102),(-13,102),12,8),
  bridge('refuge_garden',(-35,82),(-35,66),8,16),
  bridge('garden_watch',(-35,17),(-35,-11),16,16),
  bridge('watch_harbor',(-12,-40),(6,-40),16,12)]
TABLES={
 'harbor':reward([('minecraft:iron_ingot',3,5),('minecraft:ender_pearl',1,1),('minecraft:bread',2,4)]),
 'salvage':reward([('minecraft:iron_ingot',2,4),('minecraft:coal',2,4)]),
 'observatory':reward([('minecraft:spyglass',1,1),('riftstrata:fallen_star',1,2),('minecraft:amethyst_shard',2,3)]),
 'court':reward([('minecraft:gold_ingot',3,5),('minecraft:diamond',1,1),('riftstrata:fallen_star',1,2)]),
 'foundry':reward([('minecraft:iron_ingot',5,7),('minecraft:coal',4,6),('minecraft:redstone',3,5)]),
 'return':reward([('minecraft:amethyst_shard',2,4),('minecraft:bread',2,4),('minecraft:torch',4,6)]),
 'waypoint':reward([('minecraft:bread',3,5),('minecraft:torch',4,6),('minecraft:ender_pearl',1,1)]),
 'refuge':reward([('minecraft:baked_potato',4,6),('minecraft:amethyst_shard',1,2)]),
 'garden':reward([('minecraft:amethyst_shard',3,5),('riftstrata:fallen_star',1,1),('riftstrata:star_apple',1,1)]),
 'watch':reward([('minecraft:arrow',8,12),('minecraft:iron_ingot',3,4),('minecraft:ender_pearl',1,2)])}

def validate(modules,central_name):
 # Exact source union; no module may overwrite original district or sibling.
 _,_,central,_,_=decoded((BASE/f'{central_name}.nbt').read_bytes());rows=dict(central)
 for c in modules:
  for p,(n,props,be)in c.cells.items():
   if p in rows:raise AssertionError(('source module overlap',c.name,p))
   rows[p]=n
 def free(p):return rows.get(p)=='air'
 def standing(p):
  x,y,z=p;return rows.get((x,y-1,z))in FLOORS and all(free((x,y+i,z))for i in range(3))
 s=(31,13,0);seen={s};q=deque(seen);assert standing(s)
 while q:
  x,y,z=q.popleft()
  for dx,dz in DIRS:
   for dy in (0,1,-1):
    p=x+dx,y+dy,z+dz
    if p not in seen and standing(p):seen.add(p);q.append(p)
 assert (31,13,64)in seen
 for c in modules:
  for name,p in c.nodes.items():assert tuple(p)in seen,(c.name,name,p)
  for name,p in c.caches.items():
   x,y,z=p;assert any((x+dx,y,z+dz)in seen for dx,dz in DIRS),(c.name,name,p)
  for m,p in c.residents:
   x,y,z=p;assert p in seen and standing(p),(c.name,m,p)
   if m in ('rift_hound','court_guard'):
    h=3 if m=='court_guard'else 1
    assert all(free((x+dx,y+i,z+dz))for dx in(-1,0,1)for dz in(-1,0,1)for i in range(h)),(c.name,m,p)
 solid=[p for p,n in rows.items()if n!='air'];bounds=[[min(p[i]for p in solid),max(p[i]for p in solid)]for i in range(3)]
 assert bounds[0][1]-bounds[0][0]+1>=180 and bounds[2][1]-bounds[2][0]+1>=180
 return {'rows':len(rows),'solidBounds':bounds,'reachableExplicitStandingCells':len(seen),'satelliteIslands':8,'bridges':10,'sourceCaches':sum(len(c.caches)for c in modules)+5,'nativeResidents':sum(len(c.residents)for c in modules)+4}
def main():
 p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');a=p.parse_args();modules=all_modules();stats={n:validate(modules,n)for n in ('deck_district','deck_courtyard_district')};print(stats)
 assets=[]
 for c in modules:
  raw,d=c.encode();assets.append(d);out=OUT/(c.name+'.nbt')
  if a.write:out.parent.mkdir(parents=True,exist_ok=True);out.write_bytes(raw)
  else:assert out.read_bytes()==raw,c.name
 for k,t in TABLES.items():
  raw=(json.dumps(t,indent=2)+'\n').encode();out=D/'loot_tables/chests/wilderness'/f'far_rift_realm_{k}.json'
  if a.write:out.write_bytes(raw)
  else:assert out.read_bytes()==raw
 contract=dict(scope='actual source-only modular realm, no native acceptance',stats=stats,modules=assets,outerPorts=[{'floor':[31,12,-61],'direction':'north'},{'floor':[31,12,125],'direction':'south'}])
 raw=(json.dumps(contract,ensure_ascii=False,indent=2)+'\n').encode()
 if a.write:CONTRACT.parent.mkdir(parents=True,exist_ok=True);CONTRACT.write_bytes(raw)
 else:assert CONTRACT.read_bytes()==raw
if __name__=='__main__':main()
