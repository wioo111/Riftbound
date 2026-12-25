#!/usr/bin/env python3
"""Three connected floating islands around the exact original suspended-village deck.

Original two native source variants are copied without changing any block or BE
payload. Only new district asset IDs and three purpose-specific supply tables.
No world edits, runtime registry changes or generic room shell generator.
"""
from pathlib import Path
from collections import deque
from itertools import product
from copy import deepcopy
import argparse,gzip,json,struct
from crafts_stonework_veins import read_nbt,write_nbt,int_value
from rework_dungeon_spaces import state,actor,decoded
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
BASE=D/'structures/far_rift/sites/village_split'
SIZE=(65,27,65);OFFSET=(23,12,23)
RESIDENTS=(('lost_sentinel',(25,13,20)),('rift_hound',(8,9,39)),('rift_hound',(56,17,36)),('lost_sentinel',(57,17,39)))
CACHES={'workshop':(6,9,33),'archive':(56,21,31),'return':(35,13,43)}
DIRS=((1,0),(-1,0),(0,1),(0,-1))
FENCE={d:'false' for d in ('north','south','east','west')}|{'waterlogged':'false'}
BARREL={'facing':'up','open':'false'}
def stairs(f):return {'facing':f,'half':'bottom','shape':'straight','waterlogged':'false'}
def spanning(rows):return {(x,z)for z,a,b in rows for x in range(a,b+1)}
def coast(z0,spans):return spanning((z0+i,*s)for i,s in enumerate(spans))
CENTRAL=coast(17,[(29,34),(26,38),(24,40),(22,42),(21,43),(21,44),(20,44),(20,44),(20,44),(21,43),(21,43),(22,43),(22,43),(22,43),(22,44),(21,44),(21,43),(20,43),(20,42),(20,42),(20,42),(20,43),(20,43),(21,43),(21,44),(22,44),(22,44),(23,43),(25,41),(28,37),(29,34)])
WEST=coast(24,[(7,12),(5,14),(4,15),(3,16),(3,17),(2,17),(2,17),(2,17),(2,17),(3,17),(3,17),(3,17),(3,16),(2,16),(2,16),(3,17),(4,17),(4,17),(5,15),(7,13),(9,11)])
EAST=coast(22,[(52,56),(49,59),(48,60),(47,61),(47,62),(47,62),(46,62),(46,63),(47,63),(47,63),(48,63),(48,63),(48,63),(47,62),(47,62),(47,61),(48,61),(48,61),(49,60),(50,59),(51,58),(53,57)])
def erosion(points):
 return {p for p in points if all((p[0]+dx,p[1]+dz)in points for dx,dz in DIRS)}
def loot(table):return (10,{b'id':(8,b'minecraft:barrel'),b'LootTable':(8,('riftstrata:chests/wilderness/far_rift_village_'+table).encode())})
def generate(raw):
 head,doc=read_nbt(gzip.decompress(raw));palette=doc[b'palette'][1][1];rows=doc[b'blocks'][1][1]
 assert tuple(map(int_value,doc[b'size'][1][1]))==(17,14,19)and not doc[b'entities'][1][1]
 original={}
 for row in rows:
  q=tuple(map(int_value,row[b'pos'][1][1]));p=tuple(a+b for a,b in zip(q,OFFSET));row[b'pos']=(9,(3,[struct.pack('>i',n)for n in p]));original[p]=row
 new={}
 def put(x,y,z,name,props=None,nbt=None,skip_original=False):
  p=x,y,z;assert all(0<=a<b for a,b in zip(p,SIZE)),p
  if p in original:
   if skip_original:return
   raise AssertionError(('authored source collision',p,name))
  new[p]=(state(name,props or {}),nbt)
 def ground(points,y,top='end_stone'):
  for x,z in points:
   put(x,y,z,top,skip_original=True)
   for h in (1,2,3):put(x,y+h,z,'air',skip_original=True)
 def keel(points,y,depth,material):
  # Real irregular natural taper, each level supported by the larger above.
  s=set(points)
  for h in range(1,depth+1):
   if h in (2,4,6,8,10):s=erosion(s)
   for x,z in s:put(x,y-h,z,material if h%3 else 'end_stone',skip_original=True)
 def path(x,z,y,block='spruce_planks',facing=None):
  put(x,y,z,block,stairs(facing)if facing else None,skip_original=True)
  put(x,y-1,z,'dark_oak_planks',skip_original=True)
  for h in (1,2,3):put(x,y+h,z,'air',skip_original=True)
 def rail(x,y,z):put(x,y,z,'dark_oak_fence',FENCE,skip_original=True)
 # Main civic island: preserved central deck nested inside a wider irregular
 # civic terrace; two cross-island branches and a safe overview of both.
 ground(CENTRAL,12,'end_stone');keel(CENTRAL,12,8,'smooth_basalt')
 ground(WEST,8,'end_stone');keel(WEST,8,7,'basalt')
 ground(EAST,16,'end_stone');keel(EAST,16,10,'blackstone')
 # Continuous north/south entry spine, irregular bridge end posts and lanterns.
 for z in list(range(0,23))+list(range(42,65)):
  for x in range(29,34):path(x,z,12)
  if z not in (17,18,19,20,21,22,42,43,44,45):
   for x in (29,33):rail(x,13,z)
 for z in (3,11,52,60):
  for x in (29,33):
   put(x,14,z,'dark_oak_fence',FENCE);put(x,15,z,'lantern',{'hanging':'false','waterlogged':'false'})
 # Civic ring rejoins the preserved deck without altering original walls.
 for z in (20,21,22,42,43,44):
  for x in range(24,40):
   if (x,z)in CENTRAL:path(x,z,12,'dark_oak_planks')
 # West bridge descends into an open practical workshop; three-wide feet,
 # outer shoulders remain guarded. East ascends to the archive.
 for x in range(16,25):
  y=8+min(4,max(0,x-16));f='east'if 17<=x<=20 else None
  for z in range(38,41):path(x,z,y,'deepslate_brick_stairs'if f else 'dark_oak_planks',f)
  for z in (38,40):rail(x,y+1,z)
 for x in range(40,51):
  y=12+min(4,max(0,x-42));f='east'if 43<=x<=46 else None
  for z in range(27,30):path(x,z,y,'deepslate_brick_stairs'if f else 'dark_oak_planks',f)
  for z in (27,29):rail(x,y+1,z)
 # Actual cross-island shoulders continue into civic floor outside old walls.
 for x in range(21,27):
  for z in range(38,43):
   if (x,z)in CENTRAL and x<23:path(x,z,12,'dark_oak_planks')
 for x in range(39,44):
  for z in range(26,31):
   if (x,z)in CENTRAL and not (40<=x<=43 and 27<=z<=29):path(x,z,12,'dark_oak_planks')
 # Civic approach: broad stepped stone arch marks the old deck from afar.
 # It straddles the five-wide spine, retaining a clear 3-high central opening.
 for x in (27,35):
  for y in range(13,18):put(x,y,19,'polished_blackstone_bricks')
  put(x,18,19,'chiseled_deepslate')
 for x in (28,34):
  put(x,16,19,'polished_blackstone_bricks');put(x,17,19,'polished_blackstone_bricks')
 for x in range(29,34):put(x,18,19,'polished_blackstone_bricks')
 put(31,19,19,'chiseled_deepslate')
 for x,z in product(range(24,28),range(20,23)):path(x,z,12,'end_stone_bricks')
 for x,z in product(range(38,42),range(21,25)):
  if (x,z)in CENTRAL:path(x,z,12,'end_stone_bricks')
 # South civic service stall is a visible low canopy distinct from the old homes.
 for x in (37,40):
  for z in (43,45):
   for y in range(13,16):put(x,y,z,'stripped_dark_oak_log',{'axis':'y'})
 for x,z in product(range(37,41),range(43,46)):put(x,16,z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 put(38,13,45,'crafting_table');put(39,13,45,'cartography_table')
 # Lower west crane/carpentry canopy: open lateral loading lanes,
 # asymmetrical raised ridge and visible hanging chain loads.
 for x,z in ((4,29),(4,35),(14,29),(14,35),(9,29)):
  for y in range(9,14):put(x,y,z,'stripped_dark_oak_log',{'axis':'y'})
 for x in range(4,15):
  for z in (29,35):put(x,13,z,'stripped_dark_oak_log',{'axis':'x'})
 for z in range(29,36):
  put(4,13,z,'stripped_dark_oak_log',{'axis':'z'});put(14,13,z,'stripped_dark_oak_log',{'axis':'z'})
 # Half canopy, exposed upper rafters on its loading side.
 for x in range(4,15):
  for z in (29,30,31,32):put(x,14+(1 if z==30 else 0),z,'dark_oak_slab',{'type':'bottom','waterlogged':'false'})
 for x in (7,10,13):
  for y in (10,11,12):put(x,y,34,'chain',{'axis':'y','waterlogged':'false'})
  put(x,9,34,'cut_copper')
 for x,name,props in [(5,'anvil',{'facing':'east'}),(7,'grindstone',{'face':'floor','facing':'east'}),(9,'stonecutter',{'facing':'east'}),(11,'crafting_table',None)]:
  put(x,9,30,name,props)
 put(*CACHES['workshop'],'barrel',BARREL,loot('workshop'))
 for x,z in ((5,36),(13,36),(8,26)):put(x,9,z,'lantern',{'hanging':'false','waterlogged':'false'})
 # An offset loading derrick rises above the low shop, with a visible pulley
 # load and reachable upper service deck. Distinct footprint from arcade.
 for x,z in ((5,37),(14,37)):
  for y in range(9,18):put(x,y,z,'stripped_dark_oak_log',{'axis':'y'})
 for x in range(5,15):put(x,17,37,'stripped_dark_oak_log',{'axis':'x'})
 for y in range(13,17):put(10,y,37,'chain',{'axis':'y','waterlogged':'false'})
 put(10,12,37,'cut_copper')
 # Reach the work balcony with a real four-step approach and railing.
 for x in range(6,9):
  for z in (36,37):path(x,z,9+x-6,'deepslate_brick_stairs','east')
 for x,z in product(range(9,14),range(36,39)):
  put(x,11,z,'dark_oak_planks')
  for y in (12,13,14):
   if not (x==10 and z==37 and y>=12):put(x,y,z,'air')
 for x in range(9,14):rail(x,12,38)
 for z in (36,37,38):rail(13,12,z)
 # Practical paved yard, leaving the low combat lane and workshop cache open.
 for x,z in product(range(4,14),range(27,29)):path(x,z,8,'cobbled_deepslate')
 # High eastern archive: broken open arcade, supported observation level and
 # a visible raised cache. No interchangeable enclosed box.
 pillars=((52,28),(56,27),(60,29),(61,33),(59,37),(55,39),(51,35))
 for x,z in pillars:
  put(x,17,z,'chiseled_deepslate')
  for y in range(18,23):put(x,y,z,'polished_blackstone_bricks')
  put(x,23,z,'chiseled_deepslate')
 # Broken beams leave two clear sightline gaps to the center and open sky.
 for x in range(52,57):put(x,23,28,'polished_blackstone_bricks')
 for z in range(29,34):put(60,23,z,'polished_blackstone_bricks')
 for x in range(55,60):put(x,23,38,'polished_blackstone_bricks')
 # Lower arcade floor, elevated terrace carried by four masonry piers.
 for x,z in product(range(55,60),range(31,35)):
  put(x,20,z,'polished_blackstone_bricks')
  for y in (21,22,23):put(x,y,z,'air')
 for x,z in ((55,31),(59,31),(55,34),(59,34)):
  for y in (17,18,19):put(x,y,z,'polished_blackstone_bricks')
 for x in range(51,55):
  y=17+x-51
  for z in (32,33):path(x,z,y,'deepslate_brick_stairs','east')
 for x in range(55,60):rail(x,21,34)
 for z in (31,32,33,34):rail(59,21,z)
 put(*CACHES['archive'],'barrel',BARREL,loot('archive'))
 for x,z in ((54,28),(60,35),(54,38)):put(x,17,z,'soul_lantern',{'hanging':'false','waterlogged':'false'})
 # Broken upper observatory beacon and side viewing ledge. Its tall corner
 # silhouette differentiates the archive from the wooden derrick.
 for (x,z) in ((56,27),(61,33)):
  for y in range(24,26):put(x,y,z,'polished_blackstone_bricks')
  put(x,26,z,'chiseled_deepslate')
 for x in range(56,60):put(x,25,27,'polished_blackstone_bricks')
 for x,z in product(range(60,63),range(31,34)):
  put(x,20,z,'polished_blackstone_bricks')
  for y in range(21,24):
   if (x,z)!=(61,33):put(x,y,z,'air')
 for z in (31,32,33):rail(62,21,z)
 for x in (60,61):rail(x,21,31);rail(x,21,33)
 # Opening in the existing terrace edge gives access to the viewing ledge.
 put(59,21,32,'air');put(60,21,32,'air')
 for x,z in ((53,29),(58,28),(58,36)):
  put(x,17,z,'bookshelf')
 for x,z in product(range(48,51),range(30,35)):path(x,z,16,'end_stone_bricks')
 # Existing return item in a genuine central provisions cache.
 put(*CACHES['return'],'barrel',BARREL,loot('return'))
 # Edges of natural land outside intentional bridge portals get sparse guard
 # segments, leaving views of the floating rocks and an understandable path.
 for points,y,openings in ((WEST,8,{(17,z)for z in range(38,41)}),(EAST,16,{(46,z)for z in range(27,30)})):
  for x,z in sorted(points):
   if (x,z)in openings or not any((x+dx,z+dz)not in points for dx,dz in DIRS):continue
   if (x+z)%3==0:rail(x,y+1,z)
 # Exact original rows remain untouched except translated local coordinates.
 for p,(block,be)in sorted(new.items(),key=lambda q:(2 if q[1][1]else 1 if q[1][0][b'Name'][1]==b'minecraft:air'else 0,q[0][1],q[0][0],q[0][2])):
  if block not in palette:palette.append(block)
  row={b'pos':(9,(3,[struct.pack('>i',v)for v in p])),b'state':(3,struct.pack('>i',palette.index(block)))}
  if be:row[b'nbt']=be
  rows.append(row)
 doc[b'size']=(9,(3,[struct.pack('>i',v)for v in SIZE]))
 doc[b'entities']=(9,(10,[actor(m,p)for m,p in RESIDENTS]))
 return gzip.compress(write_nbt(head,doc),compresslevel=9,mtime=0)
def reward(entries):
 pools=[]
 for item,lo,hi in entries:
  e={'type':'minecraft:item','name':item}
  if (lo,hi)!=(1,1):e['functions']=[{'function':'minecraft:set_count','count':lo if lo==hi else {'type':'minecraft:uniform','min':lo,'max':hi}}]
  pools.append({'rolls':1,'entries':[e]})
 return {'type':'minecraft:chest','pools':pools}
TABLES={'workshop':reward([('minecraft:iron_ingot',3,4),('minecraft:amethyst_shard',1,2),('minecraft:coal',2,3)]),
 'archive':reward([('riftstrata:fallen_star',1,1),('minecraft:ender_pearl',1,2),('minecraft:book',2,3)]),
 'return':reward([('minecraft:amethyst_shard',2,3),('minecraft:bread',2,4),('minecraft:torch',4,6)])}
def validate(raw,old):
 size,states,kinds,be,entities=decoded(raw);oldsize,os,ok,ob,oe=decoded(old)
 assert size==SIZE and len(entities[1][1])==len(RESIDENTS)
 assert all(states[tuple(a+b for a,b in zip(q,OFFSET))]==s for q,s in os.items())
 assert all(be[tuple(a+b for a,b in zip(q,OFFSET))]==v for q,v in ob.items())
 assert all(kinds[p]=='barrel' for p in CACHES.values())
 def free(q):return kinds.get(q)in ('air','cave_air')
 def floor(q):return kinds.get(q) in {'end_stone','end_stone_bricks','dark_oak_planks','spruce_planks','deepslate_brick_stairs','polished_blackstone_bricks','cobbled_deepslate','cobblestone','dark_oak_slab','cut_copper','chiseled_deepslate'}
 def standing(q):
  x,y,z=q;return 0<=x<SIZE[0] and 0<=y<SIZE[1] and 0<=z<SIZE[2] and floor((x,y-1,z)) and free(q) and free((x,y+1,z)) and free((x,y+2,z))
 # 3-high route topology (stairs represented as a solid floor cell, native
 # actual slope/collision separately pending).
 start=(31,13,0);seen={start};q=deque(seen);assert standing(start)
 while q:
  x,y,z=q.popleft()
  for dx,dz in DIRS:
   for dy in (0,1,-1):
    p=x+dx,y+dy,z+dz
    if p not in seen and standing(p):seen.add(p);q.append(p)
 assert (31,13,64)in seen
 assert (10,12,36)in seen and (61,21,32)in seen
 for m,p in RESIDENTS:
  assert standing(p)and p in seen,(m,p)
  if m=='rift_hound':
   x,y,z=p
   assert all(free((x+dx,y,z+dz))for dx in (-1,0,1)for dz in (-1,0,1)),p
 for p in CACHES.values():
  x,y,z=p;assert any((x+dx,y,z+dz)in seen for dx,dz in DIRS),p
 return {'rows':len(kinds),'sourceRowsPreserved':len(os),'originalCachesPreserved':len(ob),'nativeResidents':len(RESIDENTS),'newRewardCaches':len(CACHES),'reachableStandingCells':len(seen)}
def main():
 p=argparse.ArgumentParser();p.add_argument('--write',action='store_true');a=p.parse_args()
 for name in ('deck','deck_courtyard'):
  old=(BASE/f'{name}.nbt').read_bytes();data=generate(old);stats=validate(data,old)
  out=BASE/f'{name}_district.nbt'
  if a.write:out.write_bytes(data)
  else:assert out.read_bytes()==data
  print(name,stats)
 for key,table in TABLES.items():
  out=D/'loot_tables/chests/wilderness'/f'far_rift_village_{key}.json';raw=(json.dumps(table,indent=2)+'\n').encode()
  if a.write:out.write_bytes(raw)
  else:assert out.read_bytes()==raw
if __name__=='__main__':main()
