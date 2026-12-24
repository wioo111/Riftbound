#!/usr/bin/env python3
"""Reproduce the original native fish first-lease proof without Minecraft/Java."""
import hashlib, json, math, re, sys
from pathlib import Path

root = Path(__file__).resolve().parent
raw = Path(sys.argv[1]) if len(sys.argv)>1 else root/'raw-runtime-20261223-213459/native.log'
terminal = raw.parent/'terminal.json'
data = raw.read_bytes()
sha = hashlib.sha256(data).hexdigest()
assert sha=='2ddb206b65e2d2e0970a23e8f1e8d4230dafc075f2d46813bf433dd239b6972d'
rows = data.decode().splitlines()
first, trace, records = {}, {}, {}
disk = set()
def xyz(s): return tuple(map(float,s.strip('()').split(',')))
def boolean(s): return {'true':True,'false':False}[s]
for line in rows:
    if m:=re.search(r'FISH326DIAG_ORIGINAL_COD_DISK (\S+) at=',line): disk.add(m[1])
    if m:=re.search(r'FISH326DIAG_FIRST_LEASE (\S+) game=(\d+) side=(\S+) until=(\d+) actualOwned=(\w+) path=identity=(\d+),.*?actualFish=(\([^)]+\)) actualShark=(\([^)]+\))',line):
        u,g,s,t,o,i,p,h=m.groups()
        assert u not in first and o=='true'
        first[u]={'start_game':int(g),'start_side':s,'until':int(t),'path_identity':int(i),'origin':xyz(p),'source_at_assignment':xyz(h)}
    if m:=re.search(r'FISH326DIAG_NATIVE_TRACE game=(\d+) side=(\S+) fishTick=(\d+) fish=(\S+) live=(\w+) activeLease=(\w+) samePath=(\w+) originalPath=identity=(\d+),node=(\d+)/(\d+),.*?,done=(\w+) livePath=(.*?) fishPos=(\([^)]+\)) delta=.*? displacement=([\d.E+-]+) away=([\d.E+-]+) sharkPos=.*? sharkThreat=(\w+) depth=(\d+) fishDistance=([\d.E+-]+) wet=(\w+) noAI=(\w+) leashed=(\w+) named=(\w+) hurt=(\d+) target=(\S+) waterLOS=(\w+) nowUntil=(-?\d+)',line):
        g,s,ft,u,lv,ac,sm,i,idx,count,done,path,pos,d,a,th,depth,dist,wet,nai,lea,named,hurt,target,los,until=m.groups()
        r=dict(game=int(g),side=s,fish_tick=int(ft),live=boolean(lv),active_lease=boolean(ac),same_path=boolean(sm),path_identity=int(i),node=int(idx),node_count=int(count),original_done=boolean(done),live_path=path,position=xyz(pos),displacement_m=float(d),away_from_assignment_shark_position_m=float(a),shark_threat=boolean(th),shark_depth=int(depth),fish_to_current_shark_m=float(dist),wet=boolean(wet),no_ai=boolean(nai),leashed=boolean(lea),named=boolean(named),hurt=int(hurt),target=target,water_los=boolean(los),ticks_until=int(until))
        trace.setdefault(u,[]).append(r)
    if m:=re.search(r'FISH326DIAG_OWNED_PATH_RELEASE_OBSERVED fish=(\S+) game=(\d+) elapsed=(\d+) originalDone=(\w+) replacement=(\S+) sharkThreat=(\w+) leaseRemaining=(-?\d+) actualNativeDisplacement=([\d.E+-]+) actualAway=([\d.E+-]+)',line): records[m[1]]=m.groups()[1:]
assert len(disk)==9 and len(first)==3 and set(first)==set(trace)==set(records) and set(first)<=disk
result={}
for u,f in sorted(first.items()):
    rr=trace[u]
    s,t=f['start_game'],f['until']
    for r in rr:
        d=math.dist(r['position'],f['origin'])
        a=math.dist(r['position'],f['source_at_assignment'])-math.dist(f['origin'],f['source_at_assignment'])
        assert math.isclose(d,r['displacement_m'],abs_tol=1e-9)
        assert math.isclose(a,r['away_from_assignment_shark_position_m'],abs_tol=1e-9)
        assert r['path_identity']==f['path_identity']
    ends={r['game']:r for r in rr if r['side']=='END'}
    release=next(r for g,r in sorted(ends.items()) if not r['active_lease'] and not r['same_path'])
    end=release['game']
    assert all(ends[k]['active_lease'] and ends[k]['same_path'] and ends[k]['live'] for k in range(s,end))
    assert all(r['active_lease'] and r['same_path'] for r in rr if s<=r['game']<end)
    assert end==int(records[u][0]) and end-s==int(records[u][1])
    assert not release['original_done'] and release['live_path']=='null'
    assert release['shark_threat'] and release['wet'] and release['live'] and release['water_los']
    assert not release['no_ai'] and not release['leashed'] and not release['named'] and release['hurt']==0 and release['target']=='null'
    assert release['fish_to_current_shark_m']<=10 and t<=end<t+5
    assert ends[t]['displacement_m']>.3 and ends[t]['away_from_assignment_shark_position_m']>.1
    result[u]={**f,'nominal_lease_ticks':t-s,'actual_release_elapsed_ticks':end-s,'end_tick_observation_count_held':end-s,'at_nominal_expiry':ends[t],'last_end_tick_owned':ends[end-1],'first_end_tick_released':release,'release_cause_interpretation':'Consistent with native five-tick cleanup now>=until; all sampled other release gates false; no explicit cause event.'}
dims=[m[1] for l in rows if (m:=re.search(r"Saving chunks for level '.*?'/(\S+)",l))]
assert set(dims)=={'minecraft:overworld','minecraft:the_end','minecraft:the_nether','riftstrata:far_rift'}
assert any('ThreadedAnvilChunkStorage: All dimensions are saved' in l for l in rows)
assert any('FISH326DIAG_COMPLETE_FOR_STOP' in l for l in rows)
term=json.loads(terminal.read_text())
assert term['exit']==0 and term['rawSHA']==sha and term['originalMotherUnchanged'] is True
assert term['productionSHA']=='0149ad4e6d78305a181d59c6d4145fbda5470096298187151e6bb346ec7ed028'
assert term['fixtureSHA']=='7508053af6b830037c047907b94f7564fd6d6e01eb5ee850d2dec8f3ff4918e2'
assert term['originalMotherTree']==[41,'2742e392131842db6afa063385464851ca306b7be96bbf16d3756df5e5e7fc83']
out=dict(raw_sha256=sha,terminal_sha256=hashlib.sha256(terminal.read_bytes()).hexdigest(),terminal=term,natural_original_disk_cod=sorted(disk),shark_scope='one controlled normal AI COMMAND shark in actual NATURAL-eligible water; no post-admission AI/movement writes',distance_definition='away is increase in Euclidean distance from the shark position at assignment (fixed reference), not linear outward projection; current shark distance shown separately',dimensions_saved=dims,fish=result,conclusion='All 3 original cod held identical native assigned Path through expiry, moved away from fixed source position, and released normally. No path-overwrite defect evidenced here. Controlled shark does not establish natural spawn rate.')
print(json.dumps(out,indent=2,sort_keys=True))
