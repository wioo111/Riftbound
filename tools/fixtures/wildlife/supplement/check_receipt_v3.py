#!/usr/bin/env python3
from pathlib import Path
import sys,json,re,hashlib
log=Path(sys.argv[1]); data=log.read_text(encoding='utf-8',errors='replace'); events=[ln.split('WILD275_NATIVE ',1)[1].strip() for ln in data.splitlines() if 'WILD275_NATIVE ' in ln]; names=['wendigo','wraith','coffin_revenant','werewolf','mimic','night_hag','drowner','shriek_wraith']; final={}; joined={x:[] for x in names}; hit={x:[] for x in names}; target={x:[] for x in names}; phases=[]; turnover=[]; bad=[]
for e in events:
    if e.startswith('PHASE '): phases.append(e)
    if e.startswith('CONTROLLED_CAP_TURNOVER '):turnover.append(e)
    if e.startswith('FAIL '):bad.append(e)
    m=re.search(r'type=([^ ]+) uuid=([^ ]+)',e)
    if not m:continue
    n,u=m.groups()
    if n not in names:continue
    if e.startswith('FINALIZE ') and 'spawnReason=NATURAL' in e:final[u]=(n,e)
    elif e.startswith('JOIN '):
        if not (u in final and final[u][0]==n and 'natural=NATURAL' in e and 'eventTag=false' in e and 'loadedFromDisk=false' in e and 'actualLevelLookup=true' in e):bad.append(e);continue
        joined[n].append({'finalize':final[u][1],'join':e,'uuid':u,'accelerated': 'accelerated=true' in e})
    elif e.startswith('ATTACK_HIT '):
        if any(x['uuid']==u for x in joined[n]):hit[n].append(e)
        else:bad.append(e)
    elif e.startswith('TARGET '):
        if any(x['uuid']==u for x in joined[n]):target[n].append(e)
        else:bad.append(e)
rows=[]
for n in names:
    rows.append({'entity':n,'native_natural_join_count':sum(not x['accelerated'] for x in joined[n]),'accelerated_native_chain_join_count':sum(x['accelerated'] for x in joined[n]),'attack_target_count':len(target[n]),'damage_event_count':len(hit[n]),'natural_positive_evidence':joined[n], 'actual_damage_evidence':hit[n],'controlled_target_evidence':target[n]})
result={'exact_production_sha256':'a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4', 'obs_mode':'Forge dedicated server, connected synthetic survival player. Exact 0.19.1 candidate; copied isolated natural seed2029 world from completed V2. Normal native NATURAL spawn ticks and controlled accelerated vanilla NaturalSpawner.spawnCategoryForPosition MONSTER invocations are separate and all joined UUIDs record provenance. Acceleration chooses actual native terrain with production habitat and real biome spawner membership; no weights or placement rules modified; direct debug entry point bypasses normal scheduler/cap, no mod entity insertion. Only unrelated vanilla hostile turnover, controlled player approach, no target assignment; not human client play or spawn-rate inference.', 'seed':2029,'native_complete':any(e.startswith('COMPLETE_FOR_STOP') for e in events),'native_exit_clean_log':('Stopping server' in data and 'All dimensions are saved' in data) or ('Stopping server' in data and 'All chunks are saved' in data), 'log_sha256':hashlib.sha256(log.read_bytes()).hexdigest(), 'phases':phases,'turnover_events':turnover,'accelerated_sites':[e for e in events if e.startswith('ACCEL_CANDIDATE_SITES ')],'rejected_placements':[e for e in events if e.startswith('PLACEMENT_REJECT ')],'natural_species_pass':sum(r['native_natural_join_count']>0 for r in rows),'accelerated_native_chain_species_pass':sum(r['accelerated_native_chain_join_count']>0 for r in rows),'controlled_attack_species_pass':sum(r['damage_event_count']>0 for r in rows),'rows':rows,'observer_errors':bad,'summary':[e for e in events if e.startswith('SUMMARY ')]}
print(json.dumps(result,indent=2,ensure_ascii=False))
