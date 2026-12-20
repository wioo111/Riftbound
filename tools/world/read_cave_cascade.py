"""Read-only Cave Cascade shape/status protocol on explicitly selected FULL chunks."""
from collections import Counter
from argparse import ArgumentParser
from pathlib import Path
import itertools,json,sys
from hashlib import sha256
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools/fixtures/ancient'))

COLD={'minecraft:lush_caves','minecraft:dripstone_caves'}
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
BASE={'minecraft:'+x for x in ('stone','deepslate','andesite','diorite','granite','tuff','calcite','moss_block','dripstone_block')}
DRY={(0,0,0):'tuff',(0,3,0):'glass'}
DRY.update({(x,0,0):'calcite' for x in (1,2,3)})
DRY.update({(x,y,z):'glass' for x,z in ((-1,0),(1,0),(0,-1),(0,1)) for y in (1,2)})
WET={(0,1,0):'8',(0,2,0):'0'}
DIR=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
assert len(DRY)==13 and len(WET)==2
assert all(tuple(a+b for a,b in zip(p,d)) in DRY.keys()|WET.keys() for p in WET for d in DIR)
def _has(p,g,s):
 st=g(*p)
 return st is not None and st['Name'] in s and st.get('Properties',{}).get('waterlogged')!='true'
def _sturdy(p,g):return _has(p,g,BASE)
def _dry(p,g):return _has(p,g,AIR)
def side_lane(get,bi,c,s):
 x,y,z=c
 if not all(bi(x+i,y,z+s*2) in COLD for i in (-3,-2,3,4)):return None
 lane={(x+i,y+h,z+s*j) for i in range(-3,5) for j in (2,3) for h in (-1,0,1)}
 if not all((_sturdy if q[1]==y-1 else _dry)(q,get) for q in lane):return None
 return lane
def ready(get,bi,c):
 x,y,z=c
 if bi(x,y,z) not in COLD:return None
 if not all(_dry((x+u,y+h,z+v),get) for u,h,v in DRY.keys()|WET.keys()):return None
 if not all(_sturdy((x+u,y-1,z+v),get) for u,h,v in DRY if h==0):return None
 for s in (-1,1):
  lane=side_lane(get,bi,c,s)
  if lane is not None:return lane
 return None
def compare(old,new,bi,c):
 lane=ready(old,bi,c)
 if lane is None:return False
 def w(q):return tuple(a+b for a,b in zip(c,q))
 def target(p,n,level=None):
  st=new(*w(p))
  return st is not None and st['Name']=='minecraft:'+n and (level is None or st.get('Properties',{}).get('level')==level)
 if not all(target(q,n) for q,n in DRY.items()) or not all(target(q,'water',l) for q,l in WET.items()):return False
 footprint=DRY.keys()|WET.keys()
 shell={tuple(a+b for a,b in zip(q,d)) for q in footprint for d in DIR}-footprint
 if not all(old(*w(q))==new(*w(q)) for q in shell):return False
 return all(old(*q)==new(*q) for q in lane)
def full(reg,cx,cz):
 c=reg.chunk(cx,cz)
 if c is None or str(c.get('Status','')).split(':')[-1]!='full':return None
 if (int(c.get('xPos',0)),int(c.get('zPos',0)))!=(cx,cz):raise ValueError('wrong chunk')
 return c
def cold(c,x,y,z):
 for s in c.get('sections',[]):
  if int(s['Y'])!=y//16:continue
  b=s.get('biomes',{})
  p=b.get('palette',[])
  if not p:return None
  if len(p)==1:return str(p[0])
  i=((y&15)//4)*16+((z&15)//4)*4+(x&15)//4
  bits=max(1,(len(p)-1).bit_length());per=64//bits
  return str(p[(int(b['data'][i//per])>>((i%per)*bits))&((1<<bits)-1)])
 return None
def structure_free(c):
 n=c.get('structures',{})
 return not n.get('starts',{}) and not n.get('References',n.get('references',{}))
def inspect(before,centers,after=None):
 from verify_natural import Regions
 a=Regions(before);b=Regions(after) if after else None
 stats=Counter(); cave_examples=[]; positives=[]
 windows=sorted({(x+dx,z+dz) for x,z in centers for dx,dz in itertools.product(range(-1,2),repeat=2)})
 for cx,cz in windows:
  A=full(a,cx,cz); B=full(b,cx,cz) if b else None
  if A is None:continue
  stats['full_baseline']+=1
  stats['full_paired']+=B is not None
  if not structure_free(A):continue
  if not any(COLD&set(map(str,s.get('biomes',{}).get('palette',[]))) for s in A.get('sections',[]) if -3<=int(s['Y'])<=2):continue
  stats['cave_palette_no_structure_full']+=1
  basebio=lambda x,y,z:cold(A,x,y,z)
  for lx,lz,y in itertools.product(range(5,11),range(5,11),range(-42,35)):
   c=(cx*16+lx,y,cz*16+lz)
   if basebio(*c) not in COLD:continue
   stats['cave_biome_proxy']+=1
   if ready(a.block_state,basebio,c) is None:continue
   stats['complete_baseline_geometry']+=1
   if len(cave_examples)<8:cave_examples.append(c)
   if B is not None and structure_free(B) and compare(a.block_state,b.block_state,basebio,c):positives.append(c)
 return {'scope':'Closed native baseline geometry proxy or paired decoded signature only; not a natural source/flow receipt or actual biome interpolation',
    'denominator_expected':len(windows),'counts':dict(stats),'first_baseline_footprints':cave_examples,'paired_matches':positives}
def selftest():
 c=(0,0,0);base={(x,-1,z):'stone' for x in range(-3,5) for z in range(-3,4)}
 def accessor(a):
  def get(*p):
   v=a.get(p,'air')
   return {'Name':'minecraft:'+v.split(':')[0],'Properties':{'level':v.split(':')[1]} if ':' in v else {}}
  return get
 n=base|DRY|{p:'water:'+h for p,h in WET.items()}
 def bi(*p):return 'minecraft:lush_caves'
 assert ready(accessor(base),bi,c)
 assert compare(accessor(base),accessor(n),bi,c)
 assert not compare(accessor(base),accessor(n|{(0,1,0):'water:0'}),bi,c)
 assert not compare(accessor(base),accessor(n|{(0,3,0):'air'}),bi,c)
 assert not compare(accessor(base),accessor(n|{(0,4,0):'water:1'}),bi,c)
 assert not compare(accessor(base|{(0,1,0):'water:0'}),accessor(n),bi,c)
 assert not compare(accessor(base|{(0,-1,0):'air'}),accessor(n),bi,c)
 assert not compare(accessor(base),accessor(n|{(-2,1,-2):'stone'}),bi,c)
 assert not ready(accessor(base),lambda *p:'minecraft:plains',c)
 # Both routes have an exit wall outside the original six-column reader range.
 assert not ready(accessor(base|{(-3,0,-2):'stone',(-3,0,2):'stone'}),bi,c)
 assert ready(accessor(base|{(4,-1,-3):'air'}),bi,c)
 assert not ready(accessor(base|{(4,-1,-3):'air',(4,-1,3):'air'}),bi,c)
 print('PASS synthetic closed two-state column, escaped water, missing cap, occupied water, unsupported base, blocked dry exit and wrong biome')
if __name__=='__main__':
 p=ArgumentParser();p.add_argument('--selftest',action='store_true');p.add_argument('--before',type=Path)
 p.add_argument('--after',type=Path);p.add_argument('--center',type=int,nargs=2,action='append')
 a=p.parse_args()
 if a.selftest:selftest()
 elif a.before is not None and a.center:print(json.dumps(inspect(a.before,a.center,a.after),indent=2))
 else:p.error('Need exact registered centers and closed control input or --selftest')
