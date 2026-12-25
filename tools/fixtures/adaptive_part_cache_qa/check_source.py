#!/usr/bin/env python3
"""Synthetic parser/guard tests only; no JVM or native results."""
from pathlib import Path
from itertools import product
from tempfile import TemporaryDirectory
import json,zipfile
from RUN import *
from COMPARE import exact_package_delta
java=(D/'AdaptiveCacheParity.java').read_text()
assert all(x in java for x in ('new PoolElementStructurePiece','RoyalCourtWing.canonical()','WaystationChild.exact(children)','noTargetChunks(level,"AFTER")','noWarmCourtCache(manager,arm)','Set<Object> identities()','Reference.reachabilityFence(keep)','var after=memory("RETAINED")','var actualCounts=count(keep,arm)','preload(manager'))
assert all(x not in java for x in ('setBlock(','addFreshEntity(','setChunkForced(','teleportTo(','setGameMode('))
def synthetic(arm):
    prefix='ADAPTIVE_CACHE_PARITY ';lines=[]
    for phase in PHASES:
        for dim in sorted(DIMS):lines.append(prefix+f'FORCE phase={phase} dimension={dim} count=0')
    for i,(w,c)in enumerate(product(WORKS,CITY)):lines.append(prefix+f'COMBINATION works={w} city={c} cardinality={i+1}')
    lines.append(prefix+f'COLD_PARSED_COURT arm={arm} admitted=true')
    for j,phase in enumerate(('PRELOADED','RETAINED')):
        for i in range(3):lines.append(prefix+f'MEMORY_SAMPLE phase={phase} sample={i} heap={100+j*100+i} RSS={300+j*100+i} HWM={500+j*100+i} gc={1+j*3+i}')
    r,l,ref,n,g,a=IDENTITY[arm]
    lines.append(prefix+f'IDENTITY arm={arm} rows={r} lists={l} references={ref} residents={n} geometries={g} aggregates={a}')
    lines.append(prefix+f'DONE arm={arm} combos=16 preHeap=101 retainedHeap=201 deltaHeap=100 preRSS=301 retainedRSS=401 deltaRSS=100 retainedHWM=602 buildNs=10 targetLoaded=0')
    return '\n'.join(lines)+'\n'
with TemporaryDirectory()as temp:
    q=Path(temp);log=q/'log';negative=0
    for arm in ('A','B'):
        good=synthetic(arm);log.write_text(good);assert log_audit(log,arm)['passed']
        mutations=(('count=0','count=1'),('cardinality=1\n','cardinality=0\n'),('admitted=true','admitted=false'),('retainedHeap=201','retainedHeap=202'),('deltaRSS=100','deltaRSS=90'),('targetLoaded=0','targetLoaded=1'),(f'rows={IDENTITY[arm][0]}','rows=9'),('sample=2 heap','sample=0 heap'),('dimension=minecraft:the_end','dimension=minecraft:overworld'),('buildNs=10','buildNs=0'))
        for old,new in mutations:
            log.write_text(good.replace(old,new,1));assert not log_audit(log,arm)['passed'],(arm,old);negative+=1
        log.write_text(good+'ADAPTIVE_CACHE_PARITY HOLD synthetic\n');assert not log_audit(log,arm)['passed'];negative+=1
    x=q/'a.jar';y=q/'b.jar';p='dev/riftstrata/world/reshape/AdaptiveSurfacePiece'
    common={'data/actual-source.nbt':b'raw','META-INF/MANIFEST.MF':b'Implementation-Timestamp: A\r\n'}
    required={p+'.class',p+'$Geometry.class',p+'$CompositeEntry.class'}
    added={p+'$LocalComposite.class',p+'$PartEntry.class'}
    def jar(f,entries):
        with zipfile.ZipFile(f,'w')as z:
            for n,b in entries.items():z.writestr(n,b)
    aa=common|{n:b'old'for n in required};bb=common|{n:b'new'for n in required|added};bb['META-INF/MANIFEST.MF']=b'Implementation-Timestamp: B\r\n'
    jar(x,aa);jar(y,bb);assert exact_package_delta(x,y)['added']==sorted(added)
    for bad in (bb|{'data/actual-source.nbt':b'altered'},bb|{'unexpected.class':b'new'}, {n:b for n,b in bb.items()if n!=p+'$PartEntry.class'},bb|{'META-INF/MANIFEST.MF':b'Implementation-Timestamp: B\nOther: changed\n'}):
        jar(y,bad)
        try:exact_package_delta(x,y)
        except AssertionError:negative+=1
        else:raise AssertionError('unsafe package delta accepted')
    # Reject external orphan and incomplete/malformed MCA headers, including symlinks.
    world=q/'world';(world/'region').mkdir(parents=True)
    assert target_slots(world)==dict(checked=867,present=[],allAbsent=True)
    x,z=-558,436;ext=world/'region'/f'c.{x}.{z}.mcc';region=world/'region'/f'r.{x//32}.{z//32}.mca'
    ext.write_bytes(b'bad');assert not target_slots(world)['allAbsent'];ext.unlink();negative+=1
    region.write_bytes(bytes(4096));assert not target_slots(world)['allAbsent'];negative+=1
    region.write_bytes(bytes(8192));assert target_slots(world)['allAbsent'];region.unlink()
    region.symlink_to(q/'missing');assert not target_slots(world)['allAbsent'];negative+=1
print(json.dumps(dict(scope='synthetic source/parser guards only; no native claim',positiveArms=2,negativeChecks=negative),indent=2))
