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
        joined[n].append({'finalize':final[u][1],'join':e,'uuid':u})
    elif e.startswith('ATTACK_HIT '):
        if any(x['uuid']==u for x in joined[n]):hit[n].append(e)
        else:bad.append(e)
    elif e.startswith('TARGET '):
        if any(x['uuid']==u for x in joined[n]):target[n].append(e)
        else:bad.append(e)
rows=[]
for n in names:
    rows.append({'entity':n,'native_natural_join_count':len(joined[n]),'attack_target_count':len(target[n]),'damage_event_count':len(hit[n]),'natural_positive_evidence':joined[n], 'actual_damage_evidence':hit[n],'controlled_target_evidence':target[n]})
result={'exact_production_sha256':'5b38677fc0136855b24b3bb5d07fd33a27d91c6813d1d28c88a4709f2fc71ae6', 'obs_mode':'Dedicated Forge native game server; connected synthetic player; no player account; observe vanilla natural spawn finalization+successful non-disk entity join; no direct spawn or production patch. Normal difficulty day0 moon fixed at night, BloodNight excluded, no forced spawn. After 300 ticks only unrelated non-persistent vanilla hostile entities cleared on 100-tick intervals to facilitate observed authentic vanilla opportunities; no encounter probability claim. Approaches controlled player teleport only; no forced targets; healing simulation. Not graphical/real person input.', 'seed':2029,'native_complete':any(e.startswith('COMPLETE_FOR_STOP') for e in events),'native_exit_clean_log':('Stopping server' in data and 'All dimensions are saved' in data) or ('Stopping server' in data and 'All chunks are saved' in data), 'log_sha256':hashlib.sha256(log.read_bytes()).hexdigest(), 'phases':phases,'turnover_events':turnover,'natural_species_pass':sum(r['native_natural_join_count']>0 for r in rows),'controlled_attack_species_pass':sum(r['damage_event_count']>0 for r in rows),'rows':rows,'observer_errors':bad,'summary':[e for e in events if e.startswith('SUMMARY ')]}
print(json.dumps(result,indent=2,ensure_ascii=False))
