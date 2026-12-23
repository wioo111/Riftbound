from pathlib import Path
import functools,gzip,hashlib,json,sys
repo=Path('/workspace/scratch/8b668d397669')
dec=repo/'qa-repo/tools/fixtures/wayfinding/inspect_dry_route.py'
args=sys.argv[1:]
SOLID={'minecraft:netherrack','minecraft:basalt','minecraft:blackstone'}
WALK=SOLID|{'minecraft:nether_quartz_ore','minecraft:nether_gold_ore','minecraft:obsidian','minecraft:gravel','minecraft:soul_soil','minecraft:soul_sand','minecraft:magma_block','minecraft:crimson_nylium','minecraft:warped_nylium'}
EMPTY={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
FREE=EMPTY|{'minecraft:lava'}
DIR=((0,-1),(1,0),(0,1),(-1,0))
for world in [Path(a).resolve() for a in args]:
 dim=world/'DIM-1'
 if not dim.is_dir():continue
 sys.argv=['read',str(dim),'0'];d={};exec(dec.read_text().split('# Geometry proof',1)[0],d)
 seed=d['nbt'](gzip.decompress((world/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']
 @functools.lru_cache(40000)
 def bc(x,y,z):return d['state'](x,y,z)
 @functools.lru_cache(20000)
 def col(x,y,z):
  c=d['chunk']('region',x>>4,z>>4)
  return c is not None and c.get('Status') in ('full','minecraft:full') and all(bc(x,i,z) in FREE for i in range(y,y+7))
 @functools.lru_cache(20000)
 def env(x,y,z):
  return y>2 and y+6<253 and all(col(x+a,y,z+b) for a in range(-2,3) for b in range(-2,3))
 def dry(x,y,z):
  return bc(x,y-1,z) in WALK and bc(x,y,z) in EMPTY and bc(x,y+1,z) in EMPTY
 def candidate(x,y,z):
  if bc(x,y,z) not in SOLID or not dry(x,y+1,z):return
  for dx,dz in DIR:
   if bc(x+dx,y,z)=='minecraft:lava': break
  else:return
  sx,sz=x+dx*12,z+dz*12
  for dy in (0,1,-1,2):
   sy=y+1+dy
   if all(env(sx-dx*n,sy,sz-dz*n) for n in (0,2,4,6,8)):break
  else:return
  run=0
  for n in range(58):
   if not env(sx-dx*n,sy,sz-dz*n):break
   run+=1
  dry_along=0
  for n in range(22):
   if not dry(x-dx*n,y+1,z-dz*n):break
   dry_along+=1
  widths=[]
  for a,b in ((-dz,dx),(dz,-dx)):
   for j in range(3):
    if dry(x+a*j,y+1,z+b*j):widths.append(j)
  return run,dry_along,max(widths,default=0),(x,y,z),(sx,sy,sz),(-dx,0,-dz)
 found=[]; full=[]
 for cx in range(-23,15):
  for cz in range(-12,13):
   c=d['chunk']('region',cx,cz)
   if c and c.get('Status') in ('full','minecraft:full'):full.append((cx,cz))
 for cx,cz in full:
  for x in range(cx*16,cx*16+16):
   for z in range(cz*16,cz*16+16):
    for y in (30,31,32,33):
     p=candidate(x,y,z)
     if p and p[0]>=26 and p[1]>=6:found.append(p)
 best=[]
 for p in sorted(found,reverse=True):
  if all(abs(p[3][0]-q[3][0])+abs(p[3][2]-q[3][2])>=15 for q in best):best.append(p)
  if len(best)>=12:break
 marker=candidate(-220,31,23) if seed==12001 else None
 print(json.dumps({'seed':seed,'world':str(world),'strictCount':len(found),'fullChunks':len(full),'control':marker,'candidates':best,
  'scope':'FULL Anvil blocks only, conservative empty-or-fluid swept geometry; actual Native passage/plan must revalidate. No generation or world changes.'}),flush=True)
