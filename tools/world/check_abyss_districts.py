"""Recovery-only geometry oracle: exact typed NBT rows, signed layout, route and native references."""
import gzip,sys
from collections import deque,Counter
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import abyss_districts as g
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
C=((0,27),(40,67),(80,27),(40,-13),(80,-53)); K=((40,27),(80,67),(80,-13),(40,-53))
D=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def load(name):
    t=parse_spans(gzip.decompress((g.R/(name+'.nbt')).read_bytes())); pal=t['palette'][1]
    return tuple(map(number,t['size'][1])),{tuple(map(number,b['pos'][1])):(pal[number(b['state'][1])]['Name'][1].split(':')[-1],b.get('nbt')) for b in t['blocks'][1]}
def turn_name(a,b,k):
    face=lambda p:'w' if p[0]<k[0] else 'e' if p[0]>k[0] else 'n' if p[1]<k[1] else 's'
    return face(a)+face(b)
def pieces(sign,root='trench_living_route'):
    c=[(x*sign,z) for x,z in C];k=[(x*sign,z) for x,z in K]
    out=[(root,(-15,0,-14),'n','root')]
    for i,(x,z) in enumerate(c):
      out.append(('district/body_'+g.NAMES[i],(x-12,12,z-12),'n','body'))
      for a,b in g.PORTS:out.append(('district/shaft_'+('up' if a==5 else 'down'),(x-12+a-2,23,z-12+b-2),'n','shaft'))
    for a,b,t in zip(c,c[1:],k):
      out.append(('district/turn_'+turn_name(a,b,t),(t[0]-2,13,t[1]-2),'n','turn'))
      for p,q in ((a,t),(b,t)):
       if p[0]==q[0]:
        lo=min(p[1]+(13 if p[1]<q[1] else -13),q[1]+(-3 if p[1]<q[1] else 3));x=p[0]
        out.append(('district/gallery',(x-2,13,lo),'n','gallery'))
        for d in (5,12,19):out.append(('district/marker',(x+4,13,lo+d),'n','marker'))
       else:
        assert p[1]==q[1]
        lo=min(p[0]+(13 if p[0]<q[0] else -13),q[0]+(-3 if p[0]<q[0] else 3));z=p[1]
        out.append(('district/gallery',(lo,13,z+2),'e','gallery'))
        for d in (5,12,19):out.append(('district/marker',(lo+d,13,z+4),'n','marker'))
    return out

def prove(sign,root):
    world={}; owners={}; roster=pieces(sign,root)
    counts=Counter(p[3] for p in roster); assert counts=={'root':1,'body':5,'shaft':20,'gallery':8,'turn':4,'marker':24},counts
    for j,(asset,(ax,ay,az),rot,role) in enumerate(roster):
      size,cells=load(asset)
      for (x,y,z),(s,nbt) in cells.items():
       q=(ax+x,ay+y,az+z) if rot=='n' else (ax+z,ay+y,az-x)
       assert q not in world,(q,asset,owners.get(q))
       world[q]=s;owners[q]=asset
       assert -8<=((8+q[0])//16)<=8 and -8<=((8+q[2])//16)<=8,(asset,q)
    wet={'water','bubble_column','air','kelp','kelp_plant'}
    start=(-11,38,-1);assert world[start] in wet
    done={start};todo=deque([start]);
    while todo:
      p=todo.popleft()
      for d in D:
       q=tuple(a+b for a,b in zip(p,d))
       if q not in done and world.get(q) in wet:done.add(q);todo.append(q)
    for x in (-1,1):
      for y in range(17,27):assert (x,y,7) in done,(root,sign,"root return",x,y)
    for i,(x,z) in enumerate(C):
      x*=sign
      assert (x,14,z) in done,(root,sign,i,'body')
      for a,b in g.PORTS:
        q=(x-12+a,48,z-12+b)
        assert q in done,(root,sign,i,'shaft',q)
      for dx in (-7,7):
        q=(x+dx,17,z+1)
        assert world.get(q)=='air' and q in done,(root,sign,i,'refuge',q,world.get(q))
    print(root,sign,'pieces',len(roster),'typed rows',len(world),'connected wet+air',len(done),'20 shaft tops and 10 dry refuges')
if __name__=='__main__':
    for r in ('trench_living_route','thermal_living_route','trench_living_wreck_pocket_route'):
      for s in (-1,1):prove(s,r)
