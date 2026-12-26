#!/usr/bin/env python3
"""Exact source scope and exhaustive persistent oak state model; no native write claim."""
from pathlib import Path
from itertools import product
p=Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world/lostvillage/LostVillageProductionLateFeature.java'
s=p.read_text()
start=s.index('static boolean persistentOakDistanceEquivalent(')
end=s.index('private static void need(',start)
code=s[start:end]
for t in ('now.is(Blocks.OAK_LEAVES)&&expected.is(Blocks.OAK_LEAVES)', 'now.getValue(LeavesBlock.PERSISTENT)&&expected.getValue(LeavesBlock.PERSISTENT)', 'now.equals(expected.setValue(LeavesBlock.DISTANCE,now.getValue(LeavesBlock.DISTANCE)))'):
    assert t in code,t
assert s.count('persistentOakDistanceEquivalent(')==2
assert 'if(now.equals(expected)||connectedEquivalent(now,expected)||persistentOakDistanceEquivalent(now,expected))' in s
assert 'need(connectedEquivalent(dry,expected)' in s # no new waterlogged rewrite path
assert '"distance"' not in s[s.index('CONNECTION='):s.index('completed=')]
assert 'return !s.is(BlockTags.LEAVES)||!s.hasProperty(BlockStateProperties.PERSISTENT)||!s.getValue(BlockStateProperties.PERSISTENT);' in s
# Represent the exact native three leaf properties + block identity. Test all
# possible values for oak and non-oak, both persistent booleans, fluid state,
# and distances 1..7. No distance-only relaxation for a mismatched other state.
def equivalent(now,expected):
    n,p,w,d=now;en,ep,ew,ed=expected
    return n=='oak' and en=='oak' and p and ep and now==(en,ep,ew,d)
states=list(product(('oak','spruce'),(False,True),(False,True),range(1,8)))
checked=0;accepted=0
for now,expected in product(states,repeat=2):
    want=now[0]==expected[0]=='oak' and now[1] and expected[1] and now[2]==expected[2]
    assert equivalent(now,expected)==want,(now,expected)
    checked+=1;accepted+=want
for d in (4,3,4,4,2,1):assert equivalent(('oak',True,False,d),('oak',True,False,7))
assert not equivalent(('oak',True,True,1),('oak',True,False,7))
assert not equivalent(('oak',False,False,1),('oak',True,False,7))
assert not equivalent(('spruce',True,False,1),('oak',True,False,7))
print(f'PASS {checked} strict modeled state pairs ({accepted} accepted), six actual observed distance values; native fixture pending')
