"""#68 optional, genuinely distinct room topology in arm 1 of each old dungeon.
A deterministic append-only existing-template edit, applied after original shell
generation and existing cues/loot/residents; no world access, new loot or registry.
Run default --check against shipped resources; --apply for authoring.
"""
from argparse import ArgumentParser
from collections import deque
from pathlib import Path
from itertools import product
from hashlib import sha256
import gzip,json,struct
from crafts_stonework_veins import read_nbt,write_nbt,int_value
DATA=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata/structures/ancient'
AIR='minecraft:air';WATER='minecraft:water'
FREE={AIR,'minecraft:cave_air','minecraft:ladder','minecraft:stone_button','minecraft:lever','minecraft:rail','minecraft:powered_rail','minecraft:wall_torch','minecraft:torch','minecraft:soul_wall_torch'}
V2=((1,0),(-1,0),(0,1),(0,-1))
V3=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
# x0,x1,z0,z1,y0,yroof, two open 2-high doors, familiar local walls, witness/old-route targets.
SPECS={
 'expansion_prison':((2,6,1,4,1,4),((2,2),(6,3)),'minecraft:deepslate_bricks','minecraft:deepslate_tiles',(14,8),((3,17),(4,10),(9,9),(9,21))),
 'library_courtyard':((5,9,1,4,1,4),((5,2),(9,3)),'minecraft:bookshelf','minecraft:deepslate_bricks',(14,8),((3,17),(4,10),(9,9),(10,17),(16,20))),
 'expansion_mine':((2,6,6,10,1,4),((4,6),(6,8)),'minecraft:deepslate_bricks','minecraft:deepslate_bricks',(12,1),((3,16),(8,21),(13,5),(13,17),(16,8),(16,12))),
 'expansion_corrupt_altar':((2,6,10,14,1,4),((4,10),(6,12)),'minecraft:chiseled_deepslate','minecraft:deepslate_tiles',(13,15),((3,17),(5,6),(13,15),(4,15),(7,19))),
 'expansion_sunken_palace':((2,6,10,15,1,5),((4,10),(6,13)),'minecraft:prismarine_bricks','minecraft:dark_prismarine',None,()),
}
def decode(raw):
 name,d=read_nbt(gzip.decompress(raw));assert write_nbt(name,d)==gzip.decompress(raw)
 pal=d[b'palette'][1][1]; rows=d[b'blocks'][1][1]; by={tuple(map(int_value,r[b'pos'][1][1])):r for r in rows}
 assert len(by)==len(rows)
 def kind(r):return pal[int_value(r[b'state'][1])][b'Name'][1].decode()
 return name,d,pal,by,{p:kind(r)for p,r in by.items()}
def edits_for(n):
 if n=='micro_ice_temple':
  # Dry east service bay: open the two-high internal packed-ice pinch
  # east of the original barrel. A new north-side partition connects the
  # formerly north-only cell through this new walkable standing space.
  # Never disturb the original western archaeology at (4,1,4) or water.
  return {(9,1,2):('minecraft:packed_ice',AIR),(9,2,2):('minecraft:packed_ice',AIR),
          (8,1,1):(AIR,'minecraft:packed_ice'),(8,2,1):(AIR,'minecraft:packed_ice')}
 bounds,doors,wall,roof,_,_=SPECS[n];x0,x1,z0,z1,y0,yt=bounds
 fill=WATER if n=='expansion_sunken_palace' else AIR
 changes={}
 for x,y,z in product(range(x0,x1+1),range(y0,yt+1),range(z0,z1+1)):
  if y==yt:changes[x,y,z]=(fill,roof)
  elif x in (x0,x1) or z in (z0,z1):
   if (x,z) in doors and y<y0+2:continue
   changes[x,y,z]=(fill,wall)
 return changes
def apply_build_room(n,variant,build):
 if variant!=1:return
 changes=edits_for(n)
 assert all(build.blocks[p][0] in (old.split(':',1)[1],new.split(':',1)[1]) and build.blocks[p][2] is None for p,(old,new) in changes.items())
 for p,(old,new) in changes.items():
  if build.blocks[p][0]!=new.split(':',1)[1]:build.put(*p,new.split(':',1)[1])
 return build
def ground(c,start,y=1):
 def ok(xz):
  x,z=xz;below=c.get((x,y-1,z))
  return c.get((x,y,z)) in FREE and c.get((x,y+1,z)) in FREE and below is not None and below not in FREE|{WATER,'minecraft:bubble_column'}
 if not ok(start):return set()
 q=deque([start]);seen={start}
 while q:
  x,z=q.popleft()
  for dx,dz in V2:
   p=x+dx,z+dz
   if p not in seen and ok(p):seen.add(p);q.append(p)
 return seen
def wet(c,start):
 free={AIR,WATER,'minecraft:bubble_column'}
 def ok(p):x,y,z=p;return c.get(p)in free and c.get((x,y+1,z))in free
 assert ok(start);seen={start};q=deque([start])
 while q:
  p=q.popleft()
  for v in V3:
   r=tuple(a+b for a,b in zip(p,v))
   if r not in seen and ok(r):seen.add(r);q.append(r)
 return seen
def flow(c):
 water={p for p,v in c.items()if v in (WATER,'minecraft:bubble_column')};air={p for p,v in c.items()if v==AIR};q=deque(water);seen=set(water)
 while q:
  p=q.popleft()
  for v in ((1,0,0),(-1,0,0),(0,0,1),(0,0,-1),(0,-1,0)):
   r=tuple(a+b for a,b in zip(p,v))
   if r in air and r not in seen:seen.add(r);q.append(r)
 return air&seen
def topology(n,before,after):
 if n=='micro_ice_temple':
  start=(9,3);old=ground(before,start);new=ground(after,start)
  room={(9,1),(9,2),(9,3),(9,4),(8,3),(8,4)};door=(7,3)
  assert room|{door}<=new and (9,2) not in old
  assert {(8,3),(7,2),(7,3),(9,3),(9,1)}<=old&new
  assert flow(after)==flow(before), 'water changed reachable dry air'
  assert old-new=={(8,1)} and new-old=={(9,2)}
  assert after[(8,1,1)]==after[(8,2,1)]=='minecraft:packed_ice'
  assert after[(9,1,2)]==after[(9,2,2)]==AIR
  assert after[(8,1,2)]=='minecraft:barrel' and after[(9,1,3)]==after[(9,2,3)]=='minecraft:ladder'
  return {'old_ground_nodes':len(old),'new_ground_nodes':len(new),'room_floor_cells':len(room),'new_actual_walkable_floor':[(9,2)],'door':door,'protected_routes':[(8,3),(7,2),(7,3),(9,3),(9,1)],'room_cells':sorted(room),'only_new_partition_cell_removed':True}
 bounds,doors,wall,roof,start,targets=SPECS[n];x0,x1,z0,z1,y0,yt=bounds
 if n=='expansion_sunken_palace':
  starts=((13,3,0),(3,4,6),(14,4,13),(9,6,18),(3,1,17))
  old=wet(before,starts[0]);new=wet(after,starts[0])
  assert set(starts)<=old&new and flow(before)==flow(after)==set()
  assert all(before[p]!=after[p] or before[(p[0],p[1]+1,p[2])]!=after[(p[0],p[1]+1,p[2])] for p in old-new)
  room={(x,y,z)for x,z,y in product(range(x0+1,x1),range(z0+1,z1),range(y0,yt-1))}
  door_cells={(x,y0,z)for x,z in doors}
  assert room|door_cells<=new
  # All room interior consists of traversable water, bounded by the new roof
  # and full walls except for the two actual open passages.
  assert all(after[r]==WATER for r in room)
  return {'old_swim_nodes':len(old),'new_swim_nodes':len(new),'room_two_high_cells':len(room),'room_floor_cells':(x1-x0-1)*(z1-z0-1),'doors':sorted(door_cells),'protected_routes':starts,'old_air_pockets_same':True,'no_old_passable_space_isolated':True}
 old=ground(before,start);new=ground(after,start);room=set(product(range(x0+1,x1),range(z0+1,z1)))
 assert room|set(doors)<=new
 # Both mouths must give accessible direct exterior cells, not face a second wall.
 for x,z in doors:
  ext=(x-1,z)if x==x0 else (x+1,z)if x==x1 else (x,z-1)if z==z0 else(x,z+1)
  assert ext in new
 assert set(targets)<=old&new,(n, set(targets)-old,set(targets)-new)
 assert all(before[(x,y0,z)]!=after[(x,y0,z)] or before[(x,y0+1,z)]!=after[(x,y0+1,z)] for x,z in old-new)
 return {'old_ground_nodes':len(old),'new_ground_nodes':len(new),'room_floor_cells':len(room),'room_cells':sorted(room),'doors':doors,'protected_routes':targets,'no_old_passable_space_isolated':True,'distinct_room_enclosure_cells':sum(1 for p,v in after.items()if before[p]!=v)}
def edit(path,n,check):
 raw=path.read_bytes();name,doc,pal,by,actual=decode(raw);edits=edits_for(n)
 # Safety: only predeclared internal coordinates, all old blocks a single
 # known template material, no block entity or entity positions touched.
 size=tuple(map(int_value,doc[b'size'][1][1])); assert all(0<x<size[0]-1 and 0<y<size[1]-1 and 0<z<size[2]-1 for x,y,z in edits)
 assert all(actual[p] in (old,new) and b'nbt' not in by[p] for p,(old,new)in edits.items())
 states=[actual[p]==new for p,(old,new)in edits.items()]
 assert all(states) or not any(states), 'partially applied room geometry'
 before=dict(actual);after=dict(actual)
 for p,(old,new) in edits.items():before[p]=old;after[p]=new
 stats=topology(n,before,after)
 # Idempotent actual exact input if already applied, and strict same palette
 # names/properties when transforming any declared canonical state.
 if not all(states):
  assert not check, 'room variant missing'
  for p,(old,new)in edits.items():
   indices=[i for i,state in enumerate(pal) if state[b'Name'][1]==new.encode() and set(state)=={b'Name'}]
   assert len(indices)<=1,(n,new)
   if not indices:
    pal.append({b'Name':(8,new.encode())});index=len(pal)-1
   else:index=indices[0]
   by[p][b'state']=(3,struct.pack('>i',index))
  path.write_bytes(gzip.compress(write_nbt(name,doc),compresslevel=9,mtime=0))
  _,newdoc,newpal,newby,actual_after=decode(path.read_bytes());assert actual_after==after
  assert doc[b'entities']==newdoc[b'entities']
 stats.update({'sha256':sha256(path.read_bytes()).hexdigest(),'size':size,'changed_cells':len(edits)})
 return stats
def main():
 p=ArgumentParser(description=__doc__);p.add_argument('--apply',action='store_true');p.add_argument('--directory',type=Path,default=DATA);a=p.parse_args()
 result={}
 for n in list(SPECS)+['micro_ice_temple']:
  result[n]=edit(a.directory/(n+'_1.nbt'),n,not a.apply)
 print(json.dumps(result,indent=2))
if __name__=='__main__':main()
