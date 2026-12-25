"""New full crimson aliases. Original native deep-nest assets are read, never regenerated."""
import gzip,hashlib,math,struct
from generate_corruption import DATA,Layout,tag,field
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
SIZE=(117,113,117); OFFSET=(43,0,43); LEVELS=(21,37,53,69,85)
OLD=DATA/'structures/world/corruption'; PORTS=((51,53),(65,63)) # old ladder local 8,10 and22,20

def value(row):
 t,v,*_=row
 if t==8:return v
 if t==2:return (number(v),)
 if t==10:return {k:value(child) for k,child in v.items()}
 raise ValueError(row)

def original(variant):
 p=OLD/f'nest_deep_{variant}.nbt'; t=parse_spans(gzip.decompress(p.read_bytes())); palette=[]
 for e in t['palette'][1]:palette.append((e['Name'][1],tuple(sorted((k,v[1]) for k,v in e.get('Properties',(0,{}))[1].items()))))
 assert not t['entities'][1];rows={}
 for e in t['blocks'][1]:
  pos=tuple(map(number,e['pos'][1]));n,props=palette[number(e['state'][1])];be={k:value(v) for k,v in e.get('nbt',(0,{}))[1].items()} or None
  rows[tuple(a+b for a,b in zip(pos,OFFSET))]=(n,props,be)
 return rows

def line(mask,points,width=1):
 for (a,b),(c,d) in zip(points,points[1:]):
  steps=max(abs(c-a),abs(d-b),1)
  for i in range(steps+1):
   x=round(a+(c-a)*i/steps);z=round(b+(d-b)*i/steps)
   for dx in range(-width,width+1):
    for dz in range(-width,width+1):mask.add((x+dx,z+dz))

def lobe(mask,cx,cz,rx,rz,twist=0):
 for x in range(cx-rx-1,cx+rx+2):
  for z in range(cz-rz-1,cz+rz+2):
   u=(x-cx)/rx;v=(z-cz)/rz;theta=math.atan2(v,u)
   if u*u+v*v<=1+.13*math.sin(5*theta+twist)+.10*math.cos(3*theta-twist):mask.add((x,z))

# Different pressure and sightline conditions, no common room shell: upper capillary loops,
# middle two-lobed wound, occluded spiral and hooked lower arterial hall.
LAYOUTS={
 85: ([(51,55),(45,64),(32,44),(29,20),(43,12),(75,12),(88,32),(78,53),(65,65)],[(29,20,13,9),(43,12,10,5),(75,19,17,7),(88,32,8,10)],[(32,44),(18,38),(12,21),(29,20)],[(75,12),(96,13),(103,30),(88,32)]),
 69: ([(51,55),(39,57),(28,63),(23,82),(40,96),(65,90),(85,82),(93,62),(76,64),(65,65)],[(26,83,18,20),(87,80,8,15),(93,62,6,8)],[(23,82),(11,98),(27,108),(40,96)],[(65,90),(64,104),(83,108),(87,80)]),
 53: ([(51,55),(38,42),(39,32),(64,26),(83,40),(81,61),(76,72),(65,65)],[(60,28,22,6),(82,48,11,18),(81,61,7,8)],[(38,42),(22,35),(8,45),(24,57),(51,55)],[(81,61),(101,63),(104,83),(87,85),(76,72)]),
 37: ([(51,55),(38,67),(34,82),(49,91),(70,88),(83,74),(75,65),(65,65)],[(35,79,10,12),(49,91,10,7),(72,89,12,8),(83,74,8,7)],[(38,67),(22,77),(9,65),(12,53),(31,53),(51,55)],[(70,88),(95,97),(107,87),(100,73),(83,74)]),
 21: ([(51,55),(43,48),(28,50),(24,72),(43,79),(59,83),(79,65),(65,65)],[(24,54,13,11),(51,78,20,18)],[(28,50),(17,37),(24,19),(43,24),(43,48)],[(79,65),(93,55),(105,44),(99,24),(79,28),(79,65)])}
CACHE={85:(29,24),69:(26,83),53:(82,48),37:(72,89),21:(51,78)}
# Exact same finite native resident roster for both aliases. No new entity type or spawn loop.
RESIDENTS={85:((23,18),(84,26)),69:((18,87),(86,79)),53:((49,27),(79,53)),37:((29,76),(78,86)),21:((19,55),(57,86))}

def encode(b):
    raw=gzip.decompress(b.encode());old=field('entities',[])+b'\0';assert raw.endswith(old)
    entities=[]
    for y,sites in RESIDENTS.items():
     for (x,z),kind in zip(sites,('crimson_hunter','corpse_dog')):
      entities.append(tag(9,'pos',b'\x06'+struct.pack('>i3d',3,x+.5,float(y),z+.5))+field('blockPos',[x,y,z])+field('nbt',{'id':'riftstrata:'+kind,'PersistenceRequired':True})+b'\0')
    return gzip.compress(raw[:-len(old)]+tag(9,'entities',b'\x0a'+struct.pack('>i',len(entities))+b''.join(entities))+b'\0',compresslevel=9,mtime=0)


def build(variant):
 old=original(variant);b=Layout(SIZE);b.blocks.update(old);edits=set();masks={}
 def assign(x,y,z,name,props=None,data=None,gate=False):
  pos=(x,y,z)
  if pos in old:
   if not gate:return
   assert old[pos][0]=='minecraft:air' and old[pos][2] is None;edits.add(pos)
  b.set(x,y,z,name,props,data)
 for y,(main,lobes,branch1,branch2) in LAYOUTS.items():
  mask=set();line(mask,main,2 if y in(69,21) else 1);line(mask,branch1);line(mask,branch2)
  for i,(x,z,rx,rz) in enumerate(lobes):lobe(mask,x,z,rx,rz,(i+variant)*1.4+y)
  # Native tissue remnants that divide sightlines, not scattered decoration. The high capillary
  # shelf is a low series of pockets; the 69 basin has a large central island; the deepest heart
  # has three chord-separated valves. These solid islands alter whether a player can overlook,
  # skirt or circle a volume, without creating an irreversible dead-end.
  islands={85:((29,20,3,2),(75,19,4,2)),69:((25,76,6,8),),53:((62,28,10,2),(82,43,3,5)),37:((35,83,3,5),(70,94,4,2)),21:((45,72,5,6),(61,78,4,3),(48,86,4,3))}[y]
  for cx,cz,rx,rz in islands:
   mask.difference_update({(x,z) for x,z in mask if ((x-cx)/rx)**2+((z-cz)/rz)**2<=1 and (x,z)!=CACHE[y] and (x,z)!=(CACHE[y][0]+1,CACHE[y][1])})
  # Two authentic old ladder landings share the new horizontal layer, no ladder/backing replacements.
  for x,z in PORTS:
   # Original ladder x,z; first empty front face z+1; source floor bridge under it.
   assign(x,y-1,z+1,'red_sandstone',gate=True)
   mask.update((xx,zz) for xx in range(x-1,x+2) for zz in range(z+2,z+5))
  # Existing source shaft footprint is deliberately kept out of new floor plan except front egress.
  assert all(3<=x<=113 and 3<=z<=113 for x,z in mask)
  masks[y]=mask
  heights={(x,z):3+int(any(((x-cx)/rx)**2+((z-cz)/rz)**2<.65 for cx,cz,rx,rz in lobes))*2+int(y==21 and abs(x-51)<7 and abs(z-78)<7)*3 for x,z in mask}
  # Solid floor, 3–8 air, irregular overhead organic pressure; a closed one-block shell around each air cross section.
  for (x,z),h in heights.items():
   assign(x,y-1,z,'red_sandstone' if (x+z)%7 else 'crimson_planks')
   for dy in range(h):assign(x,y+dy,z,'air')
   assign(x,y+h,z,'red_mushroom_block' if (x*7+z*3)%5<2 else 'red_terracotta')
  for (x,z),h in heights.items():
   for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
    q=(x+dx,z+dz);nh=heights.get(q,-1)
    if nh<h:
     for dy in range(max(-1,nh+1),h+1):
      if (q[0],y+dy,q[1]) not in b.blocks:assign(q[0],y+dy,q[1],'red_terracotta' if (x*z+dy)%4 else 'crimson_hyphae',{'axis':'y'} if (x*z+dy)%4==0 else None)
  # Subtle local readable rib lamps; unlike torches, never occupy the route's feet/head.
  for i,(x,z) in enumerate(main[1:-1]):
   if (x,z) in heights and (x,y+heights[x,z],z) not in old:assign(x,y+heights[x,z],z,'shroomlight')
  # Source-view revision: reinforcement forms lit fissures in the tissue islands, not a
  # uniform ceiling grid. A player can read the split paths and cache alcove in actual low light.
  for cx,cz,rx,rz in islands:
   for ox,oz in ((-rx,0),(rx,0),(0,-rz),(0,rz)):
    # Select the first actual side-wall source cell nearest each intended valve face.
    options=[]
    for xx in range(cx+ox-2,cx+ox+3):
     for zz in range(cz+oz-2,cz+oz+3):
      p=(xx,y+2,zz);v=b.blocks.get(p)
      if p not in old and v and v[0] in ('minecraft:red_terracotta','minecraft:crimson_hyphae') and any((xx+dx,zz+dz) in heights for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):options.append((abs(xx-cx-ox)+abs(zz-cz-oz),xx,zz))
    if options:
     _,xx,zz=min(options);assign(xx,y+2,zz,'shroomlight')
  for xx,zz in (CACHE[y],(CACHE[y][0]+1,CACHE[y][1])):
   h=heights.get((xx,zz))
   if h is not None and (xx,y+h,zz) not in old:assign(xx,y+h,zz,'shroomlight')
  # Hanging arch strips stay above two clear player cells. They actually frame changing
  # ceiling sections and preserve every walk node, resident footprint and original state.
  for i,(xx,zz) in enumerate(main[2:-2]):
   for dx,dz in ((-1,0),(1,0),(0,-1),(0,1)):
    q=(xx+dx,zz+dz);h=heights.get(q,0)
    if h>=4 and (q[0],y+h-1,q[1]) not in old:assign(q[0],y+h-1,q[1],'red_mushroom_block')
  # Actual chest is in room footprint with cardinal approach, floor bearing and no forced encounter.
  x,z=CACHE[y];assert (x,z) in mask and (x+1,z) in mask
  assign(x,y,z,'chest',{'facing':'east','type':'single','waterlogged':'false'},{'id':'minecraft:chest','LootTable':'riftstrata:chests/crimson_'+('spine_supplies' if y in(37,69) else 'cache')})
 # Targeted visible 3D morphology, different at each level. Build geometry from actual filled
 # source, with every original core state/BE and all exact two-high resident footprints protected.
 resident_near={(x+dx,y,z+dz) for y,sites in RESIDENTS.items() for x,z in sites for dx in range(-2,3) for dz in range(-2,3)}
 def sculpt(x,y,z,name,attrs=None):
  p=(x,y,z);assert p not in old and (p not in b.blocks or b.blocks[p][2] is None),p
  b.set(x,y,z,name,attrs)
 def tissue(x,y,z,material='nether_wart_block'):
  p=(x,y,z)
  if p not in old and b.blocks.get(p,('missing',))[0]=='minecraft:air':sculpt(*p,material,{'axis':'y'} if material=='crimson_hyphae' else None);return True
  return False
 # Upper capillary constriction: offset overhead cartilage strips are anchored to its actual
 # shallow roof; their low scallops change perceived height without reducing two-player cells.
 for x,z in ((50,56),(49,57),(48,58),(47,60),(46,61),(45,62)):
  if (x,88,z) in b.blocks:tissue(x,87,z,'nether_wart_block')
 # Basin: actual depressed crescent floor (-1) running along the tissue island away from the
 # two resident activity squares and main ladder/cross route. The physical one-step rim is
 # visible on entry and can be climbed in either direction. Explicit side and lower shell.
 basin={(x,z) for x in range(14,23) for z in range(69,83) if ((x-18)/4)**2+((z-76)/7)**2<=1 and (x,69,z) not in resident_near and b.blocks.get((x,69,z),('x',))[0]=='minecraft:air' and b.blocks.get((x,68,z),('x',))[0] in ('minecraft:red_sandstone','minecraft:crimson_planks')}
 assert len(basin)>=20
 for x,z in basin:
  assert (x,67,z) not in old;sculpt(x,67,z,'mud_bricks');sculpt(x,68,z,'air')
 for x,z in basin:
  for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
   p=(x+dx,68,z+dz)
   if p not in b.blocks:sculpt(*p,'red_terracotta')
   if (x+dx,z+dz) not in basin and (x+dx,67,z+dz) not in b.blocks and b.blocks[p][0]!='minecraft:air':sculpt(x+dx,67,z+dz,'red_terracotta')
 # Mid-nest membrane: extend the existing lower septum with two actual solid lobes and an
 # explicit 1-block slit beneath their common roof. Clear alternatives around both ends.
 for x in (78,80):
  for h in range(53,58):
   assert (x,53,47) not in resident_near
   tissue(x,h,47,'nether_wart_block' if h in (53,54,56) else 'crimson_hyphae')
 for x in (78,79,80):
  for h in (55,56,57):tissue(x,h,47,'nether_wart_block')
 # Divided 37 pocket: asymmetric vesicle pendants supported by the high roof, distinct from
 # membrane's slit and lower basin. No changes to either head row or floor.
 for cx,cz in ((31,79),(39,86)):
  for dx,dz in ((0,0),(1,0),(-1,0),(0,1),(0,-1)):
   x,z=cx+dx,cz+dz
   if b.blocks.get((x,42,z),('x',))[0] not in ('minecraft:air','x'):
    tissue(x,41,z,'nether_wart_block');
    if (dx,dz)==(0,0):tissue(x,40,z,'crimson_hyphae');tissue(x,39,z,'red_mushroom_block')
 # Deep heart: an actual suspended asymmetric sac with a central warm underside, hanging
 # from the tall chamber roof and branching toward both surrounding tissue valves.
 for h,r in ((25,1),(26,2),(27,3),(28,2)):
  for x in range(54-r,55+r):
   for z in range(77-r,78+r):
    if (x-54)**2+(z-77)**2<=r*r:tissue(x,h,z,'shroomlight' if h==25 and (x,z)==(54,77) else 'nether_wart_block')
 for x,z in ((51,77),(50,77),(49,76),(49,75),(57,77),(58,78),(58,79),(55,80),(55,81),(56,81)):
  tissue(x,27,z,'crimson_hyphae')
 return b,old,edits,masks

if __name__=='__main__':
 for i in range(2):
  b,old,edits,masks=build(i);p=OLD/f'nest_complex_{i}.nbt';p.write_bytes(encode(b));print(p.name,len(b.blocks),len(old),len(edits),hashlib.sha256(p.read_bytes()).hexdigest())
