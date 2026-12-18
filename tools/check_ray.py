"""Check recorded client sessions; never simulates a flight or damage tick."""
from pathlib import Path
from itertools import groupby
import re, math, sys

base=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]/'evidence/v0.3.0'
def read(name):
    return (base/(name+'.log')).read_text(encoding='utf8')

def trace(name):
    data=read(name)
    assert 'OVERLAP' not in data
    rows={}
    for line in data.splitlines():
        if not line.startswith('RAY '): continue
        r=line.split()
        rows[int(r[2])]=dict(action=r[3],age=int(r[4]),gold=r[5]=='true',seg=int(r[6]),
            pos=tuple(map(float,r[7:10])),lock=tuple(map(float,r[10:13])),
            speed=math.hypot(*map(float,r[13:16])),hp=float(r[16]),boss=float(r[17]),dist=float(r[18]))
    assert rows and len(rows)==max(rows)-min(rows)+1
    return rows

def casts(rows):
    return [(name,list(group)) for name,group in groupby(rows,key=lambda r:r['action'])]

r=trace('trials')
text=read('trials')
assert re.findall(r'sweep .* (true|false)',text)==['true','false','true','false']
def scene(name):
    i=int(re.search('NOTE '+name+r' (\d+) ',text)[1])
    next_case=re.search(r'NOTE (?!'+name+r' )\w+ (\d+) ',text[text.index('NOTE '+name+' '):])
    end=int(next_case[1]) if next_case else max(r)+1
    return [r[t] for t in range(i,end)]

flat=scene('flat')
cruise,wind,dive,brake=casts(flat)[:4]
assert [x[0] for x in (cruise,wind,dive,brake)]==['CRUISE','WINDUP','DIVE','BRAKE']
assert len(cruise[1])>=40 and max(t['speed'] for t in cruise[1])<=.49
assert len(wind[1])==24 and len({t['lock'] for t in wind[1][14:]+dive[1]})==1
assert len(dive[1])<=14 and max(t['speed'] for t in dive[1])<=1.16
assert {t['hp'] for t in dive[1]}=={20,13} and len(brake[1])==32
assert sum(t['dist']<4 for t in brake[1])>=20 and brake[1][-1]['boss']<180
call=next(i for i,t in enumerate(flat) if t['action']=='CALL')
assert sum(t['action']=='CALL' for t in flat)==36
assert [int(x)-85-call for x in re.findall(r'NOTE flat (\d+) pups=[12]',text)]==[18,30]
assert 'cap=3' in text and 'pups=0' in text and 'removed=true fin=1 adv=true' in text
for label in ['wall','side','shield','roof']:
    trial=scene(label)
    assert all(t['hp']==20 for t in trial)
    assert any(t['action']=='DIVE' for t in trial)==(label!='roof')
assert float(re.search('wallStop=([0-9.]+)',text)[1])<=6
assert 'shield=8 active=true' in text
for label in ['trees','hill']:
    assert max(t['speed'] for t in scene(label))>.05
assert all(r[i]['action']=='CRUISE' and r[i]['lock']==(0,0,0) for i in [1239,2106])
assert 'guardian=SWING ray=CRUISE' in text and 'guardian=SLAM ray=WINDUP' in text
assert re.findall(r'lure (FAIL|CONSUME) left=(\d)',text)==[('FAIL','1'),('FAIL','1'),('CONSUME','0'),('FAIL','1')]
print('PASS sweep, shield, wall, evasion, cruise, retaliation, summons, terrain, target loss, coexistence and rewards')

def chain(rows,n):
    moves=casts(rows)
    molt=next(g for a,g in moves if a=='MOLT')
    assert len(molt)==50 and [i for i,t in enumerate(molt) if t['gold']]==list(range(25,50))
    stop=next(i for i,(a,g) in enumerate(moves) if a=='BRAKE')
    assert len(moves[stop][1])==40
    assert sum(t['dist']<4 for t in moves[stop][1])>=20
    stages=moves[:stop]
    assert sum(a=='DIVE' for a,g in stages)==n
    assert sum(a=='REPOSITION' and len(g)>=12 for a,g in stages)==n-1
    locks=set()
    for a,g in stages:
        if a=='WINDUP':
            assert len(g)==16 and len({t['lock'] for t in g[8:]})==1
            locks.add(g[-1]['lock'])
        if a=='DIVE':
            assert len(g)<=15 and all(t['lock'] in locks for t in g)
            assert g[0]['hp']-g[-1]['hp']==5
            assert sum(x['hp']>y['hp'] for x,y in zip(g,g[1:]))==1
    assert len(locks)==n

for name,n in [('pair',2),('triple',3)]: chain(scene(name),n)
arc=trace('arc')
for start,length,n in [(85,215,2),(300,266,3)]:
    chain([arc[t] for t in range(start,start+length)],n)
print('PASS transition, per-segment locks, 2/3 strikes, recovery and revised climb')

uid=re.search('savingDive=(.*)',text)[1]
for name in ['before','after','finish']:
    assert 'loaded='+uid in read(name) and 'orphanCount=0' in read(name)
before,after,finish=map(trace,['before','after','finish'])
assert all(before[t]['action']=='CRUISE' for t in range(1,31))
assert before[max(before)]['age']==16 and after[1]['age'] in (16,17)
assert after[max(after)]['age']==36 and finish[1]['age'] in (36,37)
assert read('after').count('changed=true')==1 and 'changed=' not in read('finish')
assert all(t['gold'] for t in finish.values()) and any(t['action']=='DIVE' for t in finish.values())
print('PASS dive save, orphan cleanup, pre/post molt saves and single transition')

duel=read('duel')
rows=[l.split() for l in duel.splitlines() if l.startswith('DUEL ')]
assert 'armor=15' in duel and 'removed=true adv=true' in duel
assert float(rows[0][15])==20 and float(rows[0][16])==180
assert min(float(t[15]) for t in rows)>0 and float(rows[-1][16])==0
assert {t[2] for t in rows} >= {'WINDUP','DIVE','BRAKE','MOLT','CALL'}
windows=[sum(t[17]=='true' for t in g) for action,g in groupby(rows,key=lambda t:t[2]) if action=='BRAKE']
print('PASS survival kill at tick',next(t[1] for t in rows if float(t[16])==0),'sword reach per brake',windows)
