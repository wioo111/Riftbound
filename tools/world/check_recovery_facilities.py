"""Exact original three facility assets + deterministic access-model checks. Static only."""
import gzip,sys,hashlib,subprocess,itertools
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
ROOT=Path(__file__).resolve().parents[2]
A='src/main/resources/data/riftstrata/structures/'
FILES={'SUPPLY':('ancient/facility/shallow_supply',(11,9,11)),'LIGHTHOUSE':('facility/coastal_lighthouse_narrow',(7,21,7)),'LIFT':('ancient/facility/water_lift_station',(20,13,22))}
PORTS={'SUPPLY':(((4,1,0),(0,-1),(1,0)),((4,1,10),(0,1),(1,0))), 'LIGHTHOUSE':(((2,1,0),(0,-1),(1,0)),((2,1,6),(0,1),(1,0))), 'LIFT':(((7,9,0),(0,-1),(1,0)),((19,9,12),(1,0),(0,1)))}
def raw(role):
 name,size=FILES[role];path=A+name+'.nbt';data=(ROOT/path).read_bytes();old=subprocess.check_output(['git','show','f4877325:'+path],cwd=ROOT);assert data==old
 t=parse_spans(gzip.decompress(data));assert tuple(map(number,t['size'][1]))==size;pal=t['palette'][1];rows={tuple(map(number,b['pos'][1])):(pal[number(b['state'][1])]['Name'][1].split(':')[-1],b.get('nbt')) for b in t['blocks'][1]};return rows,size,hashlib.sha256(data).hexdigest()
def at(p,lane,d,y):
 (x,_,z),(dx,dz),(ax,az)=p;return x+dx*d+ax*lane,y,z+dz*d+az*lane
def dry(p,end):
 start=p[0][1];delta=end-start;c={}
 def put(l,d,y,s):c[at(p,l,d,y)]=s
 def row(d,f):
  for l in (0,1):
   put(l,d,f-1,'stone');put(l,d,f+4,'stone')
   for y in range(f,f+4):put(l,d,y,'air')
  for l in (-1,2):
   for y in range(f-1,f+5):put(l,d,y,'stone')
 if abs(delta)<=7:
  path=[]
  for d in range(1,9):
   f=start+(1 if delta>0 else -1 if delta<0 else 0)*min(abs(delta),d-1);row(d,f);path.append((0,d,f))
 else:
  lo,hi=sorted((start,end));path=[(0,d,start) for d in (1,2,3)]
  for d in (1,2,3):row(d,start)
  for d in (6,7,8):row(d,end)
  for d in (4,5):
   for l in range(-1,3):put(l,d,lo-1,'stone');put(l,d,hi+4,'stone')
   for y in range(lo,hi+4):
    for l,s in ((-1,'stone'),(0,'ladder' if y<=hi+1 else 'air'),(1,'air'),(2,'stone')):put(l,d,y,s)
  for d,f in ((3,start),(6,end)):
   for y in range(lo,hi+4):
    if not f<=y<=f+3:
     for l in (0,1):put(l,d,y,'stone')
  path.extend((0,4,y) for y in range(start,end+(1 if end>start else -1),1 if end>start else -1));path.extend((0,d,end) for d in (5,6,7,8))
 for l,d,y in path:
  assert c[at(p,l,d,y)] in ('air','ladder') and c[at(p,l,d,y+1)] in ('air','ladder')
  if c[at(p,l,d,y)]=='ladder':assert c[at(p,-1,d,y)]=='stone'
  else:assert c[at(p,l,d,y-1)]=='stone'
 assert path[-1]==(0,8,end)
 assert all(abs(a[2]-b[2])<=1 and abs(a[1]-b[1])<=1 for a,b in zip(path,path[1:]))
 return c

def wet(p,top):
 c={}
 for d in range(1,5):
  for l in range(-1,4):
   c[at(p,l,d,0)]='magma' if (l,d)==(0,3) else 'soul' if (l,d)==(2,3) else 'stone'
   for y in range(1,4):c[at(p,l,d,y)]='stone' if l in (-1,3) else 'water'
   if d<=2:c[at(p,l,d,4)]='stone'
 for d in (3,4):
  for l in range(-1,4):
   for y in range(1,top):c[at(p,l,d,y)]='stone' if l in (-1,3) else 'bubble_down' if (l,d)==(0,3) else 'bubble_up' if (l,d)==(2,3) else 'water'
 for l in range(3):
  for d in (3,4):
   for y in (top,top+1):c[at(p,l,d,y)]='air'
 for l,s in ((0,'bubble_down'),(2,'bubble_up')):assert all(c[at(p,l,3,y)]==s for y in range(1,top)) and c[at(p,l,3,top)]=='air'
 return c

def rotate(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
if __name__=='__main__':
 profiles=0;cells=0
 for role in FILES:
  rows,size,digest=raw(role);print(role,len(rows),digest)
  for p in PORTS[role]:
   for l in (0,1):
    for y in range(p[0][1],p[0][1]+2):
     old=rows.get(at(p,l,0,y),('-',None))[0]
     assert old==('water' if role=='SUPPLY' else '-' if role=='LIGHTHOUSE' else 'air'),(role,p,l,y,old)
   for end in ([5,6,17,40,100,180,300,370] if role=='SUPPLY' else [-350,-180,-20,-8,-1,0,1,2,8,9,10,16,40,100,180,350]):
    model=wet(p,end) if role=='SUPPLY' else dry(p,end)
    assert not set(model)&set(rows),(role,end)
    for r in range(4):
     mapped={(rotate(x,z,r)[0],y,rotate(x,z,r)[1]) for x,y,z in model};assert len(mapped)==len(model)
     assert all(-8<=(8+x)//16<=8 and -8<=(8+z)//16<=8 for x,y,z in mapped)
     cells+=len(mapped);profiles+=1
  if role=='LIFT':
   be=rows[(6,1,10)][1][1];items=be['Items'][1];assert len(items)==1 and items[0]['id'][1]=='minecraft:soul_sand' and number(items[0]['Count'][1])==1
  if role=='SUPPLY':assert rows[(7,5,6)][1][1]['LootTable'][1]=='riftstrata:chests/facility/shallow_supply'
  if role=='LIGHTHOUSE':assert all(rows[(2,y,2)][0]=='ladder' and rows[(1,y,2)][0] in ('polished_deepslate','deepslate_bricks','stone_bricks') for y in range(1,15))
 from generate_lift_seal import masks,D as SEAL_D,add
 original,seals,_,_=masks();sealed_profiles=0
 for a,b in itertools.product((-180,-20,-1,9,12,16,40,180,350),repeat=2):
  world=dict(original)
  for p,y in zip(PORTS['LIFT'],(a,b)):world.update(dry(p,y))
  for p in seals:world.setdefault(p,'glass')
  permitted={at(p,l,9,y) for p,e in zip(PORTS['LIFT'],(a,b)) for l in (0,1) for y in range(e,e+4)}
  for p,m in world.items():
   if m not in ('air','ladder'):continue
   for d in (SEAL_D[0],SEAL_D[1],SEAL_D[2],SEAL_D[4],SEAL_D[5]):
    q=add(p,d);assert q in world or q in permitted,(a,b,p,q)
  sealed_profiles+=1
 # Mechanisms use actual original physical source, not scripted interaction claims.
 lift,_,_=raw('LIFT');assert lift[8,1,15][0]=='cracked_deepslate_bricks' and all(lift[8,y,15][0]=='water' for y in range(2,10)) and lift[8,10,15][0]=='air'
 assert all(lift[5,y,16][0]=='ladder' and lift[4,y,16][0]=='deepslate_bricks' for y in range(1,11))
 supply,_,_=raw('SUPPLY');assert supply[3,4,7][0]=='air' and supply[4,4,7][0]=='cut_copper' and supply[3,3,7][0]=='dark_prismarine'
 assert all(supply[x,4,z][0]=='air' for x in (4,5) for z in range(4,7))
 lighthouse,_,_=raw('LIGHTHOUSE');assert (3,16,3) not in lighthouse and lighthouse[3,15,3][0]=='chiseled_deepslate' and all(lighthouse[p][0]=='redstone_lamp' for p in ((2,16,3),(3,16,2),(4,16,3)))
 print('exact original source mechanisms, all 130 exposed dry lift faces sealed except real portals',sealed_profiles,'combined profiles')
 print('exact raw stock assets, source mouths, ladder backing, bounded route profiles',profiles,'typed transforms',cells)
