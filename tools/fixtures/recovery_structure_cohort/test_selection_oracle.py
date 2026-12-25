"""Synthetic parser regression only, using actual package placement data."""
import argparse
from pathlib import Path
from selection_oracle import *
from run import parse_live
def rejected(fn):
    try:fn()
    except AssertionError:return
    raise AssertionError('forged evidence accepted')
def main():
    a=argparse.ArgumentParser();a.add_argument('production',type=Path);p=a.parse_args().production;n=0
    for f in FAMILIES:
      for i in range(6):
        qs,ms,t=roots(p,f,i);assert len(set(qs))==289
        a,b=qs[0],qs[1];x,z=b
        prefix=[f'CANDIDATE i=1 root={a[0]},{a[1]} placement=false',f'CANDIDATE i=2 root={x},{z} placement=true',
            f'HOST root={x},{z} holders=[minecraft:test] members=[true] probe=CLEAR result=YES',
            f'FIRST_TARGET_HOST root={x},{z} target={t} noReplacement=true']
        order=members_order(ms,cohort(i)['seed'],b)
        base=[f'FIXED_ROOT root={x},{z}',f'FOOTPRINT chunk={x},{z}']
        invalid=prefix+[f'NATIVE_MEMBER root={x},{z} id={m} valid=false' for m in order]+base+['RESULT outcome=NATIVE_INVALID examined=2 noReplacement=true']
        neg=parse(p,f,i,invalid);assert neg['outcome']=='NATIVE_INVALID'
        outcome='DETACHED_TARGET' if order[0]==t else 'OTHER_MEMBER'
        winner=prefix+[f'NATIVE_MEMBER root={x},{z} id={order[0]} valid=true',f'DETACHED_NATIVE root={x},{z} member={order[0]} pieces=1 digest='+('a'*64)]+base+[f'RESULT outcome={outcome} examined=2 noReplacement=true']
        pos=parse(p,f,i,winner);assert pos['member']==order[0]
        unknown=prefix[:2]+[f'HOST root={x},{z} holders=[] members=[] probe=UNKNOWN result=UNKNOWN']+base+['RESULT outcome=HOST_UNKNOWN examined=2 noReplacement=true']
        unk=parse(p,f,i,unknown);assert unk['outcome']=='HOST_UNKNOWN'
        rejected(lambda:parse(p,f,i,invalid[:1]+[invalid[1].replace('i=2','i=3')]+invalid[2:]))
        rejected(lambda:parse(p,f,i,winner[:-1]+['RESULT outcome=NATIVE_INVALID examined=2 noReplacement=true']))
        def rows(winner):return [f'ACTUAL_MEMBER root={x},{z} id={m["structure"]} valid={str(m["structure"]==winner).lower()}' for m in ms]
        def tail(o):return [f'FULL chunk={x},{z}',f'PHYSICAL_COMPLETE root={x},{z} expected={o} chunks=1 controlledSpectator=true']
        negrows=rows(None)+[f'ACTUAL_NEGATIVE root={x},{z} allMembersInvalid=true']+tail('NATIVE_INVALID')
        assert parse_live(negrows,dict(selection=neg,setMembers=ms))['exact']
        posrows=rows(order[0])+[f'ACTUAL_NATIVE root={x},{z} member={order[0]} pieces=1 digest='+('a'*64)]+tail(outcome)
        assert parse_live(posrows,dict(selection=pos,setMembers=ms))['exact']
        assert parse_live(rows(None)+tail('HOST_UNKNOWN'),dict(selection=unk,setMembers=ms))['exact']
        rejected(lambda:parse_live(rows(order[0])+negrows[len(ms):],dict(selection=neg,setMembers=ms)))
        rejected(lambda:parse_live(posrows[:-2]+[posrows[-1]],dict(selection=pos,setMembers=ms)))
        rejected(lambda:parse_live(posrows[:len(ms)]+[posrows[len(ms)].replace('a'*64,'b'*64)]+posrows[len(ms)+1:],dict(selection=pos,setMembers=ms)))
        n+=11
    print('PASS',n,'synthetic positive/negative/tamper checks, 48 actual-package family/seed rosters; not native evidence')
if __name__=='__main__':main()
