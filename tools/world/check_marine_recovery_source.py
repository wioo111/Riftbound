"""Independent finite source geometry and late-mask oracle, not a Forge result."""
import gzip,random
from collections import deque
from pathlib import Path
from check_abyss_districts import load,D
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number
from abyss_districts import R

def read(f):
    t=parse_spans(gzip.decompress(f.read_bytes()));pal=t['palette'][1]
    rows={tuple(map(number,b['pos'][1])):(pal[number(b['state'][1])]['Name'][1].split(':')[-1],b.get('nbt')) for b in t['blocks'][1]}
    return t,rows

def rotate(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]

def check_palace():
    n=0
    for variant,front in ((0,5),(1,13)):
      t,body=read(R.parent/'ancient'/f'expansion_sunken_palace_{variant}.nbt')
      assert len(t['entities'][1])==2 and sum(v[1] is not None and 'LootTable' in v[1][1] for v in body.values())==3
      assert all(body[x,y,0][0]=='water' for x in range(front-1,front+2) for y in range(3,6))
      _,ret=load('district/palace_return');world={p:r[0] for p,r in body.items()}
      for (x,y,z),(s,_) in ret.items():
       q=(front-2+x,2+y,-9+z);assert q not in world;world[q]=s
      for y in range(5,34):
       for x in range(5):
        for z in range(3):
         q=(front-2+x,2+y,-9+z);assert q not in world
         world[q]='prismarine_bricks' if x in (0,4) or z in (0,2) and y<32 else 'bubble_column' if z==1 and x in (1,3) else 'water'
      wet={'water','bubble_column','air','kelp','kelp_plant'};start=(front,4,0);seen={start};q=deque([start])
      while q:
       p=q.popleft()
       for d in D:
        r=tuple(a+b for a,b in zip(p,d))
        if r not in seen and world.get(r) in wet:seen.add(r);q.append(r)
      for x in (front-1,front+1):assert all((x,y,-8) in seen for y in range(3,36))
      for p,row in body.items():
       if row[1] is not None and 'LootTable' in row[1][1]:assert any(tuple(a+b for a,b in zip(p,d)) in seen for d in D),(variant,p)
      offsets=[(0,0)]+[(i*x,i*z) for i in (16,32,48,64,80,96) for x,z in ((1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,1),(1,-1),(-1,-1))]
      assert len(set(offsets))==49
      for root in ((0,0),(-420,546),(230,-167)):
       for r in range(4):
        for x,z in offsets:
         # All body+return logical horizontal bounds, including the actual typed far shaft.
         for a,b in ((0,0),(18,22),(front-2,-9),(front+2,-1)):
          u,v=rotate(a,b,r);wx=root[0]*16+8+x+u;wz=root[1]*16+8+z+v
          assert abs(wx//16-root[0])<=8 and abs(wz//16-root[1])<=8
         n+=1
    return n

def check_gravity():
    rng=random.Random(948123);n=0
    wet={'W','B'}
    for _ in range(1400):
      masks={}
      for col in range(rng.randint(1,40)):
       for y in range(rng.randint(8,70)):
        s=rng.choice(('W','B','S','M','A',None,None))
        if s is not None:masks[(y<<8)|col]=s
      slow=set()
      for k,s in masks.items():
       if s not in wet:continue
       top=k
       while masks.get(top+256) in wet:top+=256
       if top+256 in masks:continue
       slow.add(k)
       if s=='B':
        at=k-256
        while masks.get(at)=='B':slow.add(at);at-=256
        if masks.get(at)=='M':slow.add(at)
      fast=set();previous=[10**9]*256;opened=[False]*256
      for k in sorted(masks,reverse=True):
       if masks[k] not in wet:continue
       col=k&255;open_=opened[col] if previous[col]==k+256 else k+256 not in masks
       previous[col]=k;opened[col]=open_
       if not open_:continue
       fast.add(k)
       if masks[k]=='B' and masks.get(k-256)=='M':fast.add(k-256)
      assert slow==fast
      n+=len(masks)
    return n
if __name__=='__main__':print('Palace body/front/return exact source, native offset bounds',check_palace(),'gravity mask row comparisons',check_gravity())
