#!/usr/bin/env python3
"""Read-only source and abstract native admission phase checks; not a gameplay test."""
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
P=ROOT/'src/main/java/dev/riftstrata/world/abyss'
s=(P/'AbyssStalker.java').read_text()
hunt=s.split('private final class Hunt extends Goal',1)[1].split('private boolean targetable(Player p)',1)[0]
assert 'private long nextProbe=Long.MIN_VALUE;' in hunt
assert 'if(nextProbe==Long.MIN_VALUE)nextProbe=now+Math.floorMod(getId(),8);' in hunt
assert 'if(now<nextProbe)return false;' in hunt and 'nextProbe=now+8;' in hunt
assert '(tickCount + getId()) % 8' not in hunt
assert hunt.index('tickCount < readyAt')<hunt.index('nextProbe=now+8;')<hunt.index('getNearestPlayer')
assert 'hasLineOfSight(prey)' in hunt and 'openWater(position())' in hunt and 'openWater(prey.position())' in hunt
assert 'getRandom().nextBoolean()' in hunt and 'if (!openWater(side)) side = origin.subtract(offset);' in hunt
assert 'depth >= 18 && depth <= 39' in s
# Native 1.20.1 full GoalSelector pass: server tick + id even, or mob tick <=1.
# Continuous eligible phase model after initial mob startup with independent entity/server clock offsets.
cases=oldStarved=newStarved=maxDelay=maxGap=0
for start in range(16):
    for entityOffset in range(16):
        for ident in range(1,131):
            full=[t for t in range(start,start+100) if (t+ident)%2==0]
            legacy=[t for t in full if (t+entityOffset+ident)%8==0]
            oldStarved+=not legacy
            deadline=None;attempts=[]
            for now in full:
                if deadline is None:deadline=now+ident%8
                if now<deadline:continue
                attempts.append(now);deadline=now+8
            cases+=1;newStarved+=not attempts
            assert attempts and 0<=attempts[0]-start<=9
            assert all(b-a==8 for a,b in zip(attempts,attempts[1:]))
            maxDelay=max(maxDelay,attempts[0]-start)
            maxGap=max(maxGap,max(b-a for a,b in zip(attempts,attempts[1:])))
assert (cases,oldStarved,newStarved,maxDelay,maxGap)==(33280,16640,0,9,8)
j=(P/'LanternJelly.java').read_text()
natural=j.split('public static boolean canSpawn(',1)[1].split('@Override protected void registerGoals',1)[0]
assert 'depth >= 6 && depth <= 30' in natural
assert 'RiftstrataAbyssDistrictDepth' in j and 'isPersistenceRequired()&&depth>30' in j
assert 'tag.contains(DISTRICT_DEPTH,3)' in j and 'tag.putInt(DISTRICT_DEPTH,authoredDepth)' in j
assert 'if(depth<minDepth())' in j and 'else if(depth>maxDepth())' in j
assert 'depth>=minDepth()&&depth<=maxDepth()&&wetBox' in j
for maxNative in (64,127,192,384):
    for saved in range(-1,maxNative+2):
        for persistent in (False,True):
            mark=saved if persistent and 30<saved<=maxNative else 0
            lo=max(6,mark-4) if mark>30 else 6
            hi=min(maxNative,mark+4) if mark>30 else 30
            assert (lo,hi)==(6,30) if not mark else 6<=lo<=mark<=hi<=maxNative and mark-lo<=4 and hi-mark<=4
print(f'Abyss native phase SOURCE/abstract PASS cases={cases}, oldStarved={oldStarved}, newStarved={newStarved}, firstDelay<={maxDelay}, probeGap={maxGap}; ordinary jelly depth 6..30 preserved, native run pending')
