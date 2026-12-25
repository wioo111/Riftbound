"""Associate synchronous events in actual emitted order, never count every same-tick attempt as rejected."""
from collections import Counter
import re

def classify(events):
    chains=[];active=None;latest_phase=None;latest_sound=None
    for row in events:
        typ=row['event']
        if typ=='source_phase':latest_phase=row
        elif typ=='native_sound':latest_sound=row
        elif typ=='attempt':
            if active:chains.append(active)
            active={'attempt':row,'followers':[],'last_source_phase':latest_phase,'last_native_sound':latest_sound}
        elif typ in ('pre_armor','post_armor','shield_native'):
            # A follower without an actual observed attack stays separate. No fake attempt.
            if active and row['tick']==active['attempt']['tick']:active['followers'].append(row)
            else:
                if active:chains.append(active);active=None
                chains.append({'attempt':None,'followers':[row],'last_source_phase':latest_phase,'last_native_sound':latest_sound})
    if active:chains.append(active)
    counts=Counter()
    def amount(row):
        m=re.search(r' amount=(-?[0-9.]+)',row['details']);return float(m[1])if m else None
    for link in chains:
        a=link['attempt'];f=link['followers'];before=[x for x in f if x['event']=='pre_armor'];after=[x for x in f if x['event']=='post_armor'];shield=[x for x in f if x['event']=='shield_native'and 'canceled=false'in x['details']and (amount(x)or 0)>0]
        if a is None:outcome='unpaired_native_follower'
        elif 'canceled=true'in a['details'] or any('canceled=true'in x['details']for x in before):outcome='explicit_cancel'
        elif any((amount(x)or 0)>0 for x in after):outcome='positive_postarmor_event_with_separate_actual_hp_measurement'
        elif shield:outcome='native_shield_no_positive_postarmor'
        elif after:outcome='zero_postarmor_event'
        elif before:outcome='prearmor_present_no_final_event'
        elif (inv:=re.search(r'invTime=(\d+) nativeLastHurt=([0-9.]+) bypassCooldown=false',a['details']))and int(inv[1])>10 and 'blocking=false'in a['details']and (raw:=re.search(r'raw=([0-9.]+)',a['details']))and float(raw[1])<=float(inv[2]):outcome='native_invulnerability_gate_conditions_observed'
        else:outcome='unresolved_no_prearmor'
        link['outcome']=outcome;counts[outcome]+=1
        if shield:counts['explicit_native_shield_events']+=len(shield)
        # Timing of nearest read-only phase and received packet is available; not declared an attack-specific warning.
        if a:
            for k in ('last_source_phase','last_native_sound'):
                v=link[k];link[k+'_ticks_before']=a['tick']-v['tick'] if v else None
    return dict(counts),chains
