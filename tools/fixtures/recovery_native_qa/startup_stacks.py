"""Attribute JFR samples definitely inside the real spawn interval; bound partial aggregate groups separately."""
import argparse,csv,datetime,json,re
from collections import Counter
from pathlib import Path
from zoneinfo import ZoneInfo
from restore_toolchain import digest
def summarize(d,out):
    b=json.loads((d/'receipt.json').read_bytes());assert b['clean']and b['passed']and b['mode']=='detached'
    log=(d/'native.log').read_text();w=json.loads((d/'native-profile-window.json').read_bytes());s=json.loads((d/'native-profile-summary.json').read_bytes());assert s['rawRecordingSHA']==digest(d/'native-qa.jfr')and s['source']==b['bind']['source'] and w['root']==b['root']
    z=ZoneInfo('America/Los_Angeles');f=datetime.datetime.fromtimestamp(w['firstEligibleReadUTCns']/1e9,z)
    times=[m.groups() for m in re.finditer(r'^\[(\d\d:\d\d:\d\d)\].*Time elapsed: (\d+) ms$',log,re.M)];assert len(times)==1
    t,m=times[0];end=f.replace(hour=int(t[:2]),minute=int(t[3:5]),second=int(t[6:]),microsecond=0)
    assert 0<=(f-end).total_seconds()<30
    # Log timestamps have 1 s precision: intersection of all possible intervals for a conservative lower bound.
    end=int(end.timestamp())*10**9;duration=int(m)*10**6;a=end+10**9-duration;bnd=end
    src=d/'native-before-first-eligible-allthreads.tsv';t=Counter();owners=Counter();cats=Counter();immediate=Counter();uncertain=0
    with src.open()as h:
        for r in csv.DictReader(h,delimiter='\t'):
            first,last,count=map(int,(r['firstNs'],r['lastNs'],r['count']))
            if last<end-duration or first>end+10**9:continue
            if not a<=first<=last<=bnd:uncertain+=count;continue
            t[r['thread']]+=count;frames=r['stack'].split(';');owned=next((x for x in frames if x.startswith('dev.riftstrata.')),None);owners[owned or 'no project frame']+=count;immediate[frames[0]]+=count
            for p in ('NoiseBasedChunkGenerator','DensityFunctions','NoiseChunk','NativeStructureProtection','StructureTemplate','StructureStart','NbtIo','BadlandsProductionTown','net.minecraft.world.level.lighting'):
                if any(p in f for f in frames):cats[p]+=count
    rec=dict(source=b['bind']['source'],package=b['bind']['production'],root=b['root'],recording=s['rawRecordingSHA'],startupLog=digest(d/'native.log'),aggregatedStacks=digest(src),spawnBuildMillis=int(m),lowerBoundSampleCount=sum(t.values()),possibleBoundaryGroupSamples=uncertain,threads=dict(t),nearestOwned=dict(owners),overlappingFrames=dict(cats),topLeaves=dict(immediate.most_common(30)),limits='CPU samples, not elapsed milliseconds. All eligible JFR threads. Groups crossing logger-second uncertainty or interval edges are excluded from lower bound. Full recording retained.')
    with out.open('x')as h:json.dump(rec,h,indent=2)
    print({k:rec[k]for k in ('spawnBuildMillis','lowerBoundSampleCount','possibleBoundaryGroupSamples','threads','overlappingFrames')})
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('closed',type=Path);p.add_argument('out',type=Path);n=p.parse_args();summarize(n.closed,n.out)
