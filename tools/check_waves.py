"""Assertions for recorded 0.3.1 single-player sessions."""
from pathlib import Path
from collections import defaultdict
from itertools import groupby
import sys

root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]/'evidence/v0.3.1'
def log(name):
    return (root/(name+'.log')).read_text(encoding='utf8')

def scenes(name):
    records=defaultdict(list)
    assert 'OVERLAP' not in log(name)
    for line in log(name).splitlines():
        if line.startswith('WAVE '):
            r=line.split()
            records[r[1]].append((r[3],*map(float,r[4:])))
    return records

def damage(trace):
    return [(b[1],a[2]-b[2]) for a,b in zip(trace,trace[1:]) if a[2]>b[2]]

a=scenes('waves')
assert len(a)==12
assert [amount for _,amount in damage(a['danger'])]==[5]
assert all(not damage(a[key]) for key in ['walk','marker','diagonal','grove','slope','water','lost'])
for key,duration,brake in [('walk',64,36),('diagonal',100,44)]:
    casts=[(k,len(list(g))) for k,g in groupby(a[key],key=lambda x:x[0])]
    assert ('WEAVE',duration) in casts and ('BRAKE',brake) in casts
    assert not any(r[0] in ('DIVE','WINDUP','REPOSITION') for r in a[key])
    for t in ([48] if key=='walk' else [48,84]):
        row=next(r for r in a[key] if r[0]=='WEAVE' and r[1]==t)
        assert row[5]+.38<row[4]<row[6]-.38 and row[6]-row[5]==4
assert min(r[3] for r in a['walk'])<180
assert any(r[7]==1 and r[8] and r[6]-r[5]==5.5 for r in a['marker'])
assert any(r[0]=='GLIDE' for r in a['water']) and not any(r[0]=='WEAVE' for r in a['water'])
assert a['lost'][-1][0]=='CRUISE' and a['lost'][-1][7]==0
assert 'clipped=true' in log('waves')
saved=log('waves').split('saving=')[-1].split()[0]
for tick in (1,30):
    assert f'CASE resume {tick} {saved} CRUISE' in log('resume')
assert 'gold=true pups=0' in log('legacy') and 'WEAVE' in log('legacy')
b=scenes('tune')
assert 'clipped=true' in log('tune') and not damage(b['wall'])
assert not damage(b['diagonal']) and min(r[3] for r in b['diagonal'])<75
print('PASS wave crossing, single hit, markers, terrain, target loss, two saves and melee')

s=log('duel')
rows=[line.split() for line in s.splitlines() if line.startswith('DUEL ')]
assert 'armor=15' in s and 'removed=true adv=true' in s
assert float(rows[0][16])==180 and float(rows[-1][16])==0 and min(float(r[15]) for r in rows)>0
assert {r[2] for r in rows} <= {'WEAVE','CRUISE','MOLT','BRAKE','GLIDE'}
assert {r[4] for r in rows if r[2]=='WEAVE' and int(r[3])==48}=={'false','true'}
assert any(r[2]=='WEAVE' and int(r[3])==84 for r in rows)
print('PASS autonomous fight, kill tick',next(r[1] for r in rows if float(r[16])==0))
