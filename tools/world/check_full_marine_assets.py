"""Static exact source/core parity and packed-coordinate transform checks for expanded sea city."""
import gzip,sys
from pathlib import Path
from collections import Counter
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from abyss_districts import R,NAMES
from wild_dungeon_loot import parse_spans
from generate_crafts_archaeology import number

def data(path):
    raw=gzip.decompress(path.read_bytes());t=parse_spans(raw);pal=t['palette'][1]
    def state(p):return p['Name'][1],tuple(sorted((k,v[1]) for k,v in p.get('Properties',(None,{}))[1].items()))
    def span(n):return raw[min(v[2] for v in n.values()):max(v[3] for v in n.values())+1]
    states=[state(p) for p in pal];rows={};packed=[]
    for row in t['blocks'][1]:
        x,y,z=map(number,row['pos'][1]);v=number(row['state'][1]);assert 0<=x<128 and 0<=z<128 and 0<=y<64 and 0<=v<4096
        p=x|(z<<7)|(y<<14)|(v<<20);assert (p&127,(p>>14)&63,(p>>7)&127,p>>20)==(x,y,z,v)
        assert (x,y,z) not in rows
        rows[x,y,z]=(states[v],span(row['nbt'][1]) if 'nbt'in row else None);packed.append(p)
    return rows,packed

def rot(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
if __name__=='__main__':
    total=0;core=0;add=0
    for name in NAMES:
      old,_=data(R/'district'/f'body_{name}.nbt');new,_=data(R/'district'/f'body_{name}_full.nbt')
      assert set(old)<=set(new) and all(new[p]==s for p,s in old.items()),name
      core+=len(old);add+=len(new)-len(old);assert sum(s[1] is not None for s in new.values())-sum(s[1] is not None for s in old.values())==3
    for path in sorted((R/'district').glob('*.nbt'))+sorted(R.glob('*_route.nbt')):
      rows,packed=data(path);total+=len(packed)
      for p,(x,y,z) in zip(packed,rows):
       for r in range(4):
        u,v=rot(p&127,(p>>7)&127,r)
        for ax,az in ((0,0),(-7303,7770),(123, -456)):
         ex,ez=rot(x,z,r);assert (ax+u,az+v,(ax+u)>>4,(az+v)>>4)==(ax+ex,az+ez,(ax+ex)>>4,(az+ez)>>4)
    print('exact old five source core rows',core,'new outer functional rows',add,'unique template packed positions',total,'rotated signed checks',total*12)
