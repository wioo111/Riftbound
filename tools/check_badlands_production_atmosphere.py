#!/usr/bin/env python3
"""Exact authored atmosphere source/audio readback and a separate timing model.
No Minecraft/Forge runtime or actual player-eye claim."""
from pathlib import Path
import json,hashlib,re,collections,sys
R=Path(__file__).resolve().parents[1]
A=R/'art/world/badlands'
O=R/'src/main/resources/data/riftstrata/badlands_production'
S=R/'src/main/resources/assets/riftstrata/sounds/badlands'
src=json.loads((A/'integration.json').read_text())['areas']
assert (O/'integration.json').read_bytes()==(A/'integration.json').read_bytes()
names='approach gate window saloon alarm court cells chapel station mine bridge pit hall cache'.split()
assert set(src)==set(names) and len(src)==14
sounds='wind bell chain creak drip step latch stone'.split()
original=A/'devresources/assets/badlands_test/sounds'
assert sorted(x.stem for x in S.glob('*.ogg'))==sorted(sounds)
for n in sounds:
    assert (S/f'{n}.ogg').read_bytes()==(original/f'{n}.ogg').read_bytes()
    assert (S/f'{n}.ogg').read_bytes()[:4]==b'OggS'
watch=(A/'devpack/data/badlands_test/functions/watch.mcfunction').read_text()
assert '109 99 121 minecraft:tripwire_hook[powered=true]'in watch
assert '110 74 8 minecraft:chest unless data block 110 74 8 Items[3]'in watch
all_edits=[];all_cues=[];all_sites=[]
for n,e in src.items():
    assert watch.count('run function badlands_test:event/'+n+'\n')==1
    event=(A/f'devpack/data/badlands_test/functions/event/{n}.mcfunction').read_text()
    for c in e['cues']:
        t=c['tick'];x,y,z=c['block']
        text=event if t==0 else (A/f'devpack/data/badlands_test/functions/cue/{n}_{t}.mcfunction').read_text()
        assert f'positioned {x+.5} {y+64+.5} {z+.5} run playsound badlands_test:{c["sound"]}'in text
        all_cues.append((n,t,c['sound'],x,y,z))
    for c in e['edits']:
        x,y,z=c['block'];t=c['tick'];text=(A/f'devpack/data/badlands_test/functions/effect/{n}{t}.mcfunction').read_text()
        assert re.search(rf'setblock {x} {y+64} {z} minecraft:',text)
        all_edits.append((n,t,x,y,z))
    for c in e['spawn_feet']:
        x,y,z=c['block'];all_sites.append((n,c['entity'],x,y,z))
assert len(all_cues)==45 and len(all_edits)==14 and len({q[2:]for q in all_edits})==14 and len(all_sites)==21
assert collections.Counter(n for n,*_ in all_sites)=={'gate':2,'saloon':2,'alarm':2,'court':2,'cells':2,'chapel':2,'station':2,'mine':2,'pit':2,'hall':3}
# Independently model current slot contract: all initial entity ticking readiness before
# native attempts, occupied +60 once, no replay while logically paused.
class Slot:
    def __init__(self,n):
        self.elapsed=0;self.done=set();self.retries={};self.wait=[0]*n
        self.committed=False;self.complete=False;self.heard=[];self.edited=[];self.attempted=[]
    def tick(self,key,wall,ready,attempt,touched=set()):
        e=src[key];start=e['spawn_tick'];n=len(e['spawn_feet']);t=self.elapsed
        if self.complete:return
        if start is not None and t==start:
            waiting=False
            for site in range(n):
                if site in self.done or site in self.retries:continue
                if not ready(site,wall):
                    self.wait[site]+=1
                    if self.wait[site]>=200:self.done.add(site);self.committed=True
                    else:waiting=True
            if waiting:return
        for site in range(n):
            if start is None or t<start or site in self.done or t<self.retries.get(site,0):continue
            outcome=attempt(site,wall);self.attempted.append((site,wall,outcome))
            if outcome=='occupied' and site not in self.retries:self.retries[site]=t+60
            else:self.done.add(site)
            self.committed=True
        self.heard.extend((r['tick'],r['sound'])for r in e['cues']if r['tick']==t)
        group=[r for r in e['edits']if r['tick']==t]
        if not any(tuple(r['block'])in touched for r in group):self.edited.extend(tuple(r['block'])for r in group)
        last=max([0]+[r['tick']for r in e['cues']]+[r['tick']for r in e['edits']]+([start]if start is not None else []))
        latch=max([0]+[r['tick']for r in e['edits']]+([start]if start is not None else []))
        if n==0 and t>=latch:self.committed=True
        if t>=last and len(self.done)==n:self.committed=self.complete=True
        self.elapsed+=1
g=Slot(2)
for w in range(160):
    g.tick('gate',w,lambda site,t:site!=1 or t>=45,lambda site,t:'occupied'if site==0 and t==45 else 'spawned')
assert g.attempted==[(0,45,'occupied'),(1,45,'spawned'),(0,105,'spawned')]
assert g.heard==[(0,'creak'),(15,'chain'),(32,'step')]and g.complete
h=Slot(2)
for w in range(240):h.tick('gate',w,lambda s,t:False,lambda s,t:(_ for _ in ()).throw(AssertionError('unexpected attempt')))
assert h.complete and not h.attempted and h.heard==g.heard
w=Slot(0);v=Slot(0)
for t in range(45):
    w.tick('window',t,lambda s,t:True,lambda s,t:'spawned',{(90,43,125)})
    v.tick('window',t,lambda s,t:True,lambda s,t:'spawned')
assert w.complete and v.complete and not w.edited and len(v.edited)==5 and w.heard==v.heard
cache=Slot(0)
for t in range(145):cache.tick('cache',t,lambda s,t:True,lambda s,t:'spawned')
assert cache.complete and len(cache.edited)==9 and len(cache.heard)==6
# Actual source integration entry points, static only.
java=(R/'src/main/java/dev/riftstrata/world/badlands/BadlandsProductionAtmosphere.java').read_text()
for fragment in ('getChunkNow','onRewardTaken','awaitingEntityTicks','RETRY_NOT_READY','READY_WAIT=200','time+60','Math.toRadians(30)','TripWireHookBlock.POWERED','RIFTSTRATA_BADLANDS_EDIT_SKIPPED','EntityMultiPlaceEvent','ClientboundSoundPacket'):
    assert fragment in java,fragment
assert '@SubscribeEvent public static void tick'not in java and 'forceload'not in java
if '--integrated'in sys.argv:
    registry=json.loads((R/'src/main/resources/assets/riftstrata/sounds.json').read_text())
    for n in sounds:assert f'badlands.{n}'in registry
    dispatch=(R/'src/main/java/dev/riftstrata/encounter/WorldEvents.java').read_text()
    assert dispatch.count('BadlandsProductionAtmosphere.tick(level)')==1
    assert dispatch.count('BadlandsProductionLateFeature.tick(level)')==1
print('ATMOSPHERE_STATIC 14 areas,45 exact point cues,14 exact distinct edits,21 sites,8 original Ogg; model readiness +60/timeout/touched/two instances PASS; native interaction/audio/route/save not executed')
