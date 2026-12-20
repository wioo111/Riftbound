"""Read native saved bed identities, capped source columns and same-plane escape only."""
from argparse import ArgumentParser
from collections import Counter
from itertools import product
from pathlib import Path
from hashlib import sha256
import json,sys
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools/fixtures/ancient'))

DEEP={'minecraft:'+n for n in ('deep_ocean','deep_cold_ocean','deep_lukewarm_ocean')}
BASE={'minecraft:'+n for n in ('stone','granite','diorite','andesite','tuff','deepslate','calcite','sandstone','red_sandstone')}
FALL={'minecraft:sand','minecraft:red_sand','minecraft:gravel'}
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
TARGETS={(x,-1,d):'minecraft:'+m for x in (-2,0,2) for d,m in enumerate(('magma_block','blackstone','tuff'))}
assert len(TARGETS)==9
def sample(get,key,*xyz):
 s=get(*xyz)
 return s is not None and s['Name'] in key and s.get('Properties',{}).get('waterlogged')!='true'
def rock(get,*p):return sample(get,BASE,*p)
def bed(get,x,y,z):return rock(get,x,y,z) or (sample(get,FALL,x,y,z) and rock(get,x,y-1,z))
def water(get,x,y,z):
 s=get(x,y,z)
 return s is not None and s['Name']=='minecraft:water' and s.get('Properties',{}).get('level')=='0'
def air(get,*p):return sample(get,AIR,*p)
def preflight(get,bi,c):
 x,y,z=c
 if bi(x,y,z) not in DEEP:return ('host',None)
 if not all(bed(get,x+u,y-1,z+v) and water(get,x+u,y,z+v) for u,_,v in TARGETS):
  return ('beds_or_source',None)
 heights=[]
 for n in (-2,0,2):
  h=0
  while h<=6 and water(get,x+n,y+h,z):h+=1
  if h<2 or h>6 or not rock(get,x+n,y+h,z):return ('uncapped_shaft',None)
  heights.append(h)
 for typ in ('wet','dry'):
  for s in (-1,1):
   if not all(bi(x+u,y,z+s*2) in DEEP for u in (-3,3,-5,5)):continue
   floor={(x+u,y-1,z+s*d) for u in range(-5,6) for d in (1,2)}
   route={(x+u,y+h,z+s*d) for u in range(-5,6) for d in (1,2) for h in (0,1)}
   f=water if typ=='wet' else air
   if all(bed(get,*p) for p in floor) and all(f(get,*p) for p in route):
    return ('accepted',{'caps':heights,'side':s,'route_type':typ,'route':route})
 return ('dry_or_wet_exit',None)
def read_case(old,new,bi,c):
 status,r=preflight(old,bi,c)
 if r is None:return status
 x,y,z=c
 def glob(p):u,h,w=p;return (x+u,y+h,z+w)
 for p,want in TARGETS.items():
  found=new(*glob(p))
  if found is None or found['Name']!=want:return 'bed_mask_mismatch'
 if not all(old(*p)==new(*p) for p in r['route']):return 'changed_original_escape_volume'
 if not all(old(x+u,y+h,z+v)==new(x+u,y+h,z+v) for u in (-2,0,2)
        for v in (1,2) for h in (0,1)):return 'changed_non_magma_water'
 for n,cap in zip((-2,0,2),r['caps']):
  if old(x+n,y+cap,z)!=new(x+n,y+cap,z):return 'changed_native_roof'
  for h in range(cap):
   cell=new(x+n,y+h,z)
   if cell is None or cell['Name'] not in {'minecraft:water','minecraft:bubble_column'}:return 'changed_magma_shaft_collision_or_medium'
 return 'paired_palette_and_exit'

def full(r,cx,cz):
 c=r.chunk(cx,cz)
 if c is None or str(c.get('Status','')).split(':')[-1]!='full':return None
 if (int(c['xPos']),int(c['zPos']))!=(cx,cz):raise ValueError('wrong native chunk')
 return c
def structural(c):
 h=c.get('structures',{})
 return bool(h.get('starts',{}) or h.get('References',h.get('references',{})))
def biome(c,x,y,z):
 for s in c.get('sections',[]):
  if int(s['Y'])!=y//16:continue
  n=s.get('biomes',{}); palette=n.get('palette',[])
  if len(palette)==1:return str(palette[0])
  if not palette:return None
  bits=max(1,(len(palette)-1).bit_length());per=64//bits
  i=((y&15)//4)*16+((z&15)//4)*4+(x&15)//4
  return str(palette[(int(n['data'][i//per])>>((i%per)*bits))&((1<<bits)-1)])
 return None
def oceanfloor(c,x,z):
 h=c.get('Heightmaps',{}).get('OCEAN_FLOOR')
 if h is None or len(h)!=37:raise ValueError('missing packed OCEAN_FLOOR')
 i=(z&15)*16+(x&15)
 return -64+((int(h[i//7])>>((i%7)*9))&511)
def digest(p):
 with p.open('rb') as f:return sha256(f.read()).hexdigest()
def inspect(directory,cx,cz,paired=None):
 from verify_natural import Regions
 r=Regions(directory); q=Regions(paired) if paired else None
 C=Counter();at=[];matches=[];records=[]
 for dx,dz in product(range(-1,2),repeat=2):
  X,Z=cx+dx,cz+dz;c=full(r,X,Z)
  if c is None:continue
  C['full']+=1;st=structural(c)
  if st:C['blocked_known_structure_chunks']+=1
  f=directory/f'r.{X//32}.{Z//32}.mca'
  rec={'chunk':[X,Z],'protected_by_structure':st,'receipt_region':f.name}
  records.append(rec)
  if st:continue
  for lx,lz in product(range(5,11),repeat=2):
   x,z=X*16+lx,Z*16+lz;y=oceanfloor(c,x,z)
   if y>53:
    C['outside_depth']+=1;continue
   p=(x,y,z);b=lambda x,y,z:biome(c,x,y,z)
   name,info=preflight(r.block_state,b,p);C[name]+=1
   if info is not None:
    if len(at)<8:at.append({'pos':p,'caps':info['caps'],'side':info['side'],'route_type':info['route_type']})
    if q is not None and full(q,X,Z) is not None and read_case(r.block_state,q.block_state,b,p)=='paired_palette_and_exit':
     matches.append(p)
 return {'scope':'Archived FULL read-only; saved height/biome proxies, no candidate, bubble or runtime conclusion',
         'center_chunk':[cx,cz],'counts':dict(C),'first_eligible_diagnostics':at,'paired_matches':matches,
         'tiles':records,'region_sha256':{n:digest(directory/n) for n in sorted({x['receipt_region'] for x in records})}}
def test():
 material={}
 for x,y,z in TARGETS:material[x,y,z]= 'minecraft:stone';material[x,0,z]='minecraft:water'
 for x in (-2,0,2):
  for y in (0,1,2):material[x,y,0]='minecraft:water'
  material[x,3,0]='minecraft:stone'
 for x,z in product(range(-5,6),(1,2)):
  material[x,-1,z]='minecraft:stone'
  for y in (0,1): material[x,y,z]='minecraft:water'
 def f(vals):
  def g(*p):
   a=vals.get(p,'minecraft:air')
   return {'Name':a,'Properties':{'level':'0'} if a=='minecraft:water' else {}}
  return g
 b=lambda *p:'minecraft:deep_ocean'
 g=f(material)
 assert preflight(g,b,(0,0,0))[0]=='accepted'
 for side,step,d,h in product((-1,1),(4,5),(1,2),(-1,0,1)):
  assert preflight(f(material|{(side*step,h,d):'minecraft:tuff' if h>=0 else 'minecraft:air'}),b,(0,0,0))[0]=='dry_or_wet_exit'
 for excluded_x in (-5,-3,3,5):
  assert preflight(g,lambda x,y,z:'minecraft:meadow' if x==excluded_x else b(),(0,0,0))[0]=='dry_or_wet_exit'
 after=dict(material);after.update(TARGETS)
 assert read_case(g,f(after),b,(0,0,0))=='paired_palette_and_exit'
 assert read_case(g,f(after|{(0,1,1):'minecraft:tuff'}),b,(0,0,0))=='changed_original_escape_volume'
 assert read_case(g,f(after|{(0,3,0):'minecraft:water'}),b,(0,0,0))=='changed_native_roof'
 assert preflight(f(material|{(0,3,0):'minecraft:air'}),b,(0,0,0))[0]=='uncapped_shaft'
 assert preflight(f(material|{(0,-1,1):'minecraft:water'}),b,(0,0,0))[0]=='beds_or_source'
 print('PASS synthetic cross-validated bed, original exit and roof negatives')
if __name__=='__main__':
 p=ArgumentParser();p.add_argument('--before',type=Path);p.add_argument('--paired',type=Path)
 p.add_argument('--center',nargs=2,type=int);p.add_argument('--selftest',action='store_true');a=p.parse_args()
 if a.selftest:test()
 elif a.before and a.center:print(json.dumps(inspect(a.before,*a.center,a.paired),indent=2))
 else:p.error('need exact archived region and centre, or --selftest')
