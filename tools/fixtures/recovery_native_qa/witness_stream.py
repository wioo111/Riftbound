"""Bounded witness input and streaming independent comparison; retain the complete native log."""
import re
from collections import Counter
K={b'block',b'support',b'loot',b'air'}
AIR={b'minecraft:air',b'minecraft:cave_air',b'minecraft:void_air'}
WITNESS=re.compile(rb'RECOVERY_QA WITNESS id=(\S+) pos=(-?\d+,-?\d+,-?\d+) kind=(\S+) actual=(\S+) exact=(true|false)$')
def rows(p):
    with p.open('rb')as f:
        for line in f:
            if line.startswith(b'#') or not line.strip():continue
            i,x,y,z,k,v=line.rstrip(b'\r\n').split(b'\t')
            if not (re.fullmatch(rb'[a-zA-Z0-9_.:-]+',i) and k in K and all(re.fullmatch(rb'-?\d+',n)and n==str(int(n)).encode()for n in(x,y,z))and v):raise ValueError('invalid authored witness')
            yield i,(b','.join((x,y,z)),k,v)
def expected_count(p):
    seen=set()
    for i,_ in rows(p):
        if i in seen or len(seen)>=250000:raise ValueError('duplicate or excess witness')
        seen.add(i)
    if not seen:raise ValueError('no witnesses')
    return len(seen)
def compare(p,raw,n):
    want=dict(rows(p));assert len(want)==n
    faults=Counter();good=0;allrows=0;first=[]
    def bad(k,detail):
        faults[k]+=1
        if len(first)<32:first.append(detail[:250].decode('ascii','replace'))
    with raw.open('rb')as f:
        for line in f:
            if b'RECOVERY_QA WITNESS 'not in line:continue
            allrows+=1;m=WITNESS.search(line.rstrip(b'\r\n'))
            if not m:bad('malformed',line);continue
            i,pos,k,actual,yes=m.groups();r=want.pop(i,None)
            if r is None:bad('unexpectedOrDuplicate',line);continue
            if not(pos==r[0] and k==r[1]and yes==b'true'):bad('nativeOrCoordinateMismatch',line);continue
            if (k in {b'support',b'block'}and actual!=r[2]) or (k==b'air'and actual not in AIR):bad('reportedStateMismatch',line);continue
            good+=1
    missing=len(want)
    return dict(expected=n,observed=allrows,matched=good,missing=missing,firstMissing=[i.decode()for i,_ in zip(want,range(32))],faults=dict(faults),firstMismatch=first,passed=not missing and not faults and good==allrows==n)
