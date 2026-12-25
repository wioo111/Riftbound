"""Actual source contract plus numerical boundary model. No native attack PASS."""
from pathlib import Path
import struct,math
P=Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world/riftlife/RiftHound.java'
s=P.read_text();assert 'dx*dx+dz*dz<=reach*reach+targetWidth' in s and 'minY<=targetMaxY+.125 && targetMinY<=maxY+.125' in s
assert 'var body=getBoundingBox();var other=target.getBoundingBox();' in s and 'body.minY,body.maxY,other.minY,other.maxY' in s
start=s.index('private void attackStep(');stop=s.index('public RiftHound(',start);code=s[start:stop]
for t in ('target!=getTarget()','!hasLineOfSight(target)','posture()==2 && attackAge>=8','posture()==3 && attackAge>=3','if(inReach(target))doHurtTarget(target);','if(target instanceof StarDeer)endHunt()','accent("close",.38f);recover();'):
    assert t in code,t
assert code.count('doHurtTarget(target)')==1 and '.add(Attributes.ATTACK_DAMAGE, 6)' in s
f=lambda n:struct.unpack('f',struct.pack('f',n))[0];width=f(1.02);r=f(width*2);reach=f(f(r*r)+f(.6))
def physical(x,z,a,b,c,d):return x*x+z*z<=reach and a<=d+.125 and c<=b+.125
checks=((True,2.16,0,0,.92,0,1.8),(False,2.19,0,0,.92,0,1.8),(True,1.984,0,1.10,2.02,0,1.8),(False,2.19,0,1.10,2.02,0,1.8),(False,1.6,1.6,1.10,2.02,0,1.8),(True,1.984,0,1.925,2.845,0,1.8),(False,1.984,0,1.926,2.846,0,1.8),(True,1.5,0,0,.92,1,2.8),(False,1.5,0,0,.92,2,3.8),(True,1.5,0,0,.92,-1,.8),(False,1.5,0,0,.92,-2,-.2),(False,1.5,0,1.7,2.62,0,1.5),(False,math.nan,0,0,.92,0,1.8))
for expected,*args in checks: assert physical(*args)==expected,args
assert 1.984**2+1.10**2>reach and physical(1.984,0,1.10,2.02,0,1.8)
print('PASS source contract + numeric 13 boundary cases, old formula counterexample model only; real current controlled native retest pending')
