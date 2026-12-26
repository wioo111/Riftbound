#!/usr/bin/env python3
"""Interval equivalence of the actual Lost Village relation; no native world claim."""
import itertools
from pathlib import Path

root=Path(__file__).resolve().parents[2]
s=(root/'src/main/java/dev/riftstrata/world/lostvillage/LostVillageProductionStructure.java').read_text()
for token in ('HEIGHT_CAP=24_576,BEARING_CAP=32_768', 'BlockPos.of(key).equals(p)',
              'if(heights.size()<HEIGHT_CAP)heights.put(key,h)',
              'if(packed&&bearings.size()<BEARING_CAP)bearings.put(key,bottom)',
              'try(var sampler=NativeFootingSampler.open(c).orElse(null))',
              'sampler.disable();return OptionalInt.empty();',
              'if(sampler==null||!sampler.available())return OptionalInt.empty();',
              'if(c.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class)',
              'var q=p.atY(y);if(box.isInside(q))return true;',
              'BadlandsProductionPiece.stable(col.getBlock(y),q)', 'c.chunkGenerator().getBaseColumn(p.getX(),p.getZ(),c.heightAccessor(),c.randomState())',

              'Math.max(min,sampled.getAsInt()-1)',
              'Math.max(guardedBottom,box.minY())<=Math.min(p.getY()-1,box.maxY())',
              'if(box.isInside(p))return Verdict.CONFLICT', 'if(box.minY()<=upper){coreConflict=true;return Verdict.CONFLICT;}',
              'if(result==Verdict.UNKNOWN)return new NativePlan(result,Optional.empty()',
              'if(result==Verdict.CONFLICT){if(relation.coreConflict)excludedRotations.add(i.rotation());continue;}'):
    assert token in s,token

def original(stable,foot,min_y,low,high,inside_xz):
    for y in range(foot-1,min_y-1,-1):
        if inside_xz and low<=y<=high:return True
        if y in stable:return False
    return False

def interval(stable,foot,min_y,low,high,inside_xz):
    if not inside_xz or high<min_y or low>=foot or foot<=min_y:return False
    bottom=next((y+1 for y in range(foot-1,min_y-1,-1) if y in stable),min_y)
    return max(min_y,bottom-1,low)<=min(foot-1,high)

# Exhaust all stable/nonstable assignments across 7 cells, including no bearing,
# lowest cell as first bearing, negatives, bounds and boxes beyond both ends.
checks=0
for min_y in (-64,0,53):
    levels=list(range(min_y,min_y+7));bound=list(range(min_y-1,min_y+9))
    for bits in itertools.product((False,True),repeat=len(levels)):
        stable={y for y,b in zip(levels,bits) if b}
        for foot in bound:
            for low,high in itertools.combinations_with_replacement(bound,2):
                for inside in (False,True):
                    assert original(stable,foot,min_y,low,high,inside)==interval(stable,foot,min_y,low,high,inside),(stable,foot,min_y,low,high,inside)
                    checks+=1
# Fail-closed historical fallback: a state-read failure below or directly at a
# confirmed protected cell must never replace that earlier CONFLICT. A failure
# above the box remains UNKNOWN, and a prior stable contact remains CLEAR.
class ReadFailure(Exception):pass
def fallback(foot,min_y,lo,hi,stable,throws):
    try:
        for y in range(foot-1,min_y-1,-1):
            if lo<=y<=hi:return 'CONFLICT'
            if y==throws:raise ReadFailure
            if y in stable:return 'CLEAR'
        return 'CLEAR'
    except ReadFailure:return 'UNKNOWN'
assert fallback(10,-5,2,3,set(),1)=='CONFLICT'
assert fallback(10,-5,2,3,set(),3)=='CONFLICT'
assert fallback(10,-5,2,3,set(),4)=='UNKNOWN'
assert fallback(10,-5,2,3,{5},4)=='CLEAR'
assert fallback(10,-5,-4,-2,set(),None)=='CONFLICT'
assert fallback(10,-5,-9,-6,set(),None)=='CLEAR'
code=s[s.index('boolean bearingTouches('):s.index('@Override protected Optional<GenerationStub>')]
assert code.index('if(box.isInside(q))return true;') < code.index('BadlandsProductionPiece.stable(col.getBlock(y),q)')
assert code.count('getBaseColumn(')==1 and 'bearings.put(' not in code
print(f'PASS {checks} interval cases plus 6 historical early-box/error fallback cases; native parity/physical timing not measured')
