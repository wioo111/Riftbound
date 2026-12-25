"""Decode the actual generated aliases; no inference from source shape names."""
from generate_crimson_complex import *
from collections import deque
from itertools import product

def actual(path):
 t=parse_spans(gzip.decompress(path.read_bytes()));assert tuple(map(number,t['size'][1]))==SIZE and not t['entities'][1]
 pal=[(e['Name'][1],tuple(sorted((k,v[1]) for k,v in e.get('Properties',(0,{}))[1].items()))) for e in t['palette'][1]]
 return {tuple(map(number,e['pos'][1])):(*pal[number(e['state'][1])],{k:value(v) for k,v in e.get('nbt',(0,{}))[1].items()} or None) for e in t['blocks'][1]}

def reachable(nodes,start,blocked=()):
 seen={start};q=deque([start]);blocked=set(blocked)
 while q:
  x,y,z=q.popleft()
  for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
   p=(x+dx,y,z+dz)
   if p in nodes and p not in seen and p not in blocked:seen.add(p);q.append(p)
 return seen

if __name__=='__main__':
 for i in range(2):
  path=OLD/f'nest_complex_{i}.nbt';rows=actual(path);old=original(i);edits={(x,y-1,z+1) for x,z in PORTS for y in LEVELS};assert set(old)<=set(rows)
  assert {p for p,v in old.items() if rows[p]!=v}==edits
  assert all(old[p][0]=='minecraft:air' and rows[p][0]=='minecraft:red_sandstone' for p in edits)
  assert all(rows[p]==v for p,v in old.items() if v[2] or v[0]=='minecraft:ladder')
  s={p:v[0].split(':')[1] for p,v in rows.items()};air={'air','ladder'};covered=set();layer=[]
  def stand(p):
   x,y,z=p;return s.get(p) in air and s.get((x,y+1,z)) in air and (s.get(p)=='ladder' or s.get((x,y-1,z)) not in air|{None})
  for y in LEVELS:
   a,b=(51,y,54),(65,y,64);nodes={p for p in s if p[1]==y and stand(p)};assert a in nodes and b in nodes
   seen=reachable(nodes,a);assert b in seen and len(seen)==len(nodes)
   # Caches remain reachable from either preserved ladder via actual supported foot cells.
   x,z=CACHE[y];assert rows[x,y,z][2]['LootTable'].startswith('riftstrata:chests/crimson_') and (x+1,y,z) in seen
   # Source shell air has no omitted lateral/upward openings, including roof rims.
   air_cells={p for p,v in s.items() if p not in old and v=='air' and y<=p[1]<=y+7}
   for x,h,z in air_cells:
    assert all((x+dx,h+dy,z+dz) in s for dx,dy,dz in ((1,0,0),(-1,0,0),(0,0,1),(0,0,-1),(0,1,0)))
   covered.update((x,z) for x,_,z in seen);layer.append((y,len(seen)))
  ext=(max(x for x,z in covered)-min(x for x,z in covered)+1,max(z for x,z in covered)-min(z for x,z in covered)+1);assert min(ext)>=101,ext
  # Exact signed rotated origin around unchanged historical root min corner.
  cases=0
  for rx,rz in ((0,0),(-456,486),(93,-112)):
   for r in range(4):
    rot=lambda x,z:((x,z),(-z,x),(-x,-z),(z,-x))[r];ox,oz=rot(43,43)
    for x,z in product((0,116),repeat=2):
     u,v=rot(x,z);wx=rx*16+u-ox;wz=rz*16+v-oz;assert abs(wx//16-rx)<=8 and abs(wz//16-rz)<=8
    cases+=1
  print(i,'raw',hashlib.sha256(path.read_bytes()).hexdigest(),'typed',len(rows),'old exact',len(old)-len(edits),'old intact BE',sum(bool(v[2]) for v in old.values()),'opened floor shelves',len(edits),'layers',layer,'reachable footprint',ext,'signed bounds',cases)
