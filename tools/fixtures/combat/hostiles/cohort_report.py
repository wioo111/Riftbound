"""Summarize real original per-case native observer rows against all 35 planned IDs.
A retained partial/HOLD may provide real measurements but cannot imply closure.
No natural encounter, graphics, human experience or performance inference.
"""
from pathlib import Path
from collections import Counter
import argparse,csv,hashlib,json,re
from gate_analyzer import classify
D=Path(__file__).resolve().parent

def digest(p):
    with p.open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()

def require(x,why):
    if not x:raise ValueError(why)

def load(path,plan,roster,roles):
    inp=json.loads((path/'input.json').read_text());raw=path/'native.log';jsonl=path/'case-observed.jsonl'
    require(inp['source']==plan['productionSource']and inp['production']==plan['productionSHA']and inp['official']==plan['officialReceiptSHA']and inp['levelSeed']==plan['seed']and inp['mode']=='iron'and inp['difficulty']==plan['difficulty']and inp['fixedDayTime']==plan['dayTime'],'unexpected native controlled package or settings')
    require(inp['javaSource']==plan['observerJavaSHA'] and inp['sourceCatalog']==plan['sourceCatalogSHA'],'different actual native frozen observer/source catalog')
    if inp['controlledFlat']:require(all(not roster[k]['test_habitat'].startswith('water')for k in inp['cohort']),'wet case misreported as land-only flat')
    else:require(all(roster[k]['test_habitat'].startswith('water')for k in inp['cohort']),'normal wet-only group expected')
    require(len(inp['cohort'])==len(set(inp['cohort']))and set(inp['cohort'])<=set(roster),'invalid exact input roster')
    rawDigest=digest(raw);native=raw.read_text(errors='strict');rows=[] if not jsonl.exists()else[json.loads(l)for l in jsonl.read_text().splitlines()]
    resolved=path/'native-execution.json';complete=False
    if resolved.is_file():
        evidence=json.loads(resolved.read_text());require(evidence['rawSHA']==rawDigest and evidence['timelineSHA']==digest(jsonl)and evidence['source']==inp['source']and evidence['production']==inp['production']and evidence['observer']==inp['observer']and evidence['observed']==len(rows),'raw/native final receipt mismatch')
        require(json.loads((path/'warm-35.json').read_text())==rows,'append-only rows not exact final readback');require('HOSTILE_QA WARM_ONLY 'in native and 'HOSTILE_QA HOLD 'not in native and 'All dimensions are saved'in native,'final native shutdown not verified')
        require({row['case']['id']for row in rows}==set(inp['cohort']),'unaccounted exact final cohort');complete=True
    require(len(rows)==len({r['case']['id']for r in rows}), 'duplicate native case IDs within cohort')
    def case(row):
        c=row['case'];k=c['id'];meta=roster[k];require(k in inp['cohort']and c['armor']=='iron' and c['habitat']==meta['test_habitat']and c['disposition']==meta['disposition']and c['mode']==('move'if k=='copper_sentinel'else'stand'),'actual case differs from frozen source')
        require(row['actualDayTime']==plan['dayTime']and row['actualDifficulty']==plan['difficulty']and row['startHP']==20 and set(row['actualStartingArmor'])=={'minecraft:iron_'+part+':enchanted=false'for part in ('helmet','chestplate','leggings','boots')},'ordinary real unenchanted starting iron/HP/native difficulty admission')
        require(row['elapsed']<=245 if c['habitat'].startswith('water') else row['elapsed']<=300,'native observation exceeds declared window')
        counts,chains=classify(row['timeline']);events=[]
        for r in row['timeline']:
            if r['event']=='actual_health':
                m=re.search(r'own=([0-9.]+) other=([0-9.]+) finalEvent=([0-9.]+)',r['details']);require(m is not None,'actual health record unavailable');n=float(m[1]);
                if n>0:events.append({'tick':r['tick'],'hpLoss':n,'otherLoss':float(m[2])})
        require(abs(sum(m['hpLoss']for m in events)-row['actualOwnHpLoss'])<.002,'actual own measured HP sum mismatch')
        # Preserve every zero, passive result, or conditional miss. A source
        # category indicates interpretation, not proof that a condition fired.
        if row['actualOwnHpLoss']>0:status='ACTUAL_NATIVE_IRON_HIT'
        elif row['unrelatedHpLoss']>0:status='NO_OWN_HIT_WITH_UNRELATED_HP_LOSS'
        elif meta['disposition']=='passive':status='PASSIVE_NO_HIT_OBSERVED_IN_CONTROL'
        elif meta['disposition']=='conditional':status='CONDITIONAL_NO_HIT_IN_WINDOW_REQUIRES_TRIGGER_REVIEW'
        else:status='ACTIVE_NO_HIT_IN_WINDOW_REQUIRES_DIAGNOSIS'
        role=roles[k];band=role['initial_band_actual_HP'];match=re.match(r'([24])–([47])',band)
        if not events or not match:targetReview='UNMEASURED_DIRECT_HP_BAND'
        else:
            lo,hi=map(float,match.groups());fits=[lo-.001<=r['hpLoss']<=hi+.001 for r in events]
            targetReview='OBSERVED_HP_IN_INITIAL_ROLE_BAND'if all(fits)else'OBSERVED_HP_OUTSIDE_INITIAL_ROLE_BAND_REVIEW'
        return dict(id=k,status=status,sourceRole=role,actualInitialHPBandReview=targetReview,sourceDisposition=meta['disposition'],sourceTrigger=meta['actual_trigger'],actualStartPlayer=row['actualPlayerStart'],actualStartMob=row['actualCreatureStart'],elapsedGameTicks=row['elapsed'],actualOwnHpLoss=row['actualOwnHpLoss'],unrelatedHpLoss=row['unrelatedHpLoss'],actualHPHits=events,actualAttemptEvents=row['attemptEvents'],actualHurtEvents=row['hurtEvents'],actualPostArmorEvents=row['postArmorEvents'],actualShieldEvents=row['shieldEvents'],actualArmorWear=row['armorWear'],actualEndArmorValue=row['armor'],actualNativeAwarenessTicks=row['nativeAwarenessTicks'],actualNearTicks=row['within3_2Ticks'],actualSightTicks=row['visibleTicks'],actualAirRemaining=row['airRemaining'],nativeSourceGateCounts=counts,observedSourcePhases=[e for e in row['timeline']if e['event']=='source_phase'],nativeSoundEvents=[e for e in row['timeline']if e['event']=='native_sound'],actualEventChains=chains,rawSHA=rawDigest,finalizedCohortReceipt=complete,caseUUID=row['victimUUID'])
    return {'path':str(path),'cohort':inp['cohort'],'observer':inp['observer'],'allocation':inp.get('qaAllocation'),'rawSHA':rawDigest,'complete':complete,'retainedHold':[l for l in native.splitlines()if 'HOSTILE_QA HOLD 'in l],'rows':[case(r)for r in rows]}

def report(paths):
    plan=json.loads((D/'dc1-iron-predeclared.json').read_text());roster={r['id']:r for r in csv.DictReader((D/'source-35.csv').open())}
    require(digest(D/'source-35.csv')==plan['sourceCatalogSHA'] and set(roster)==set().union(*(set(r)for r in plan['cohorts'].values())),'35 exact source roster mismatch')
    roles={r['entity']:r for r in csv.DictReader((D/'attack-role-source.csv').open())};require(set(roles)==set(roster),'complete independent source role roster');native=[load(p,plan,roster,roles)for p in paths];observed={k:[]for k in roster}
    for run in native:
        for row in run['rows']:observed[row['id']].append(row)
    missing=[k for k,v in observed.items()if not v];duplicate=[k for k,v in observed.items()if len(v)>1];held=[{k:v for k,v in r.items()if k!='rows'}for r in native if not r['complete']]
    counts=Counter(row['status']for rows in observed.values()for row in rows)
    return dict(scope='Controlled actual native normal iron cohort. No attack from passive or one untriggered conditional window does not establish natural behavior; no native kill/pickup or graphics claims.',production=plan['productionSHA'],planned=35,observedUnique=35-len(missing),unobserved=missing,duplicateControlledObservations=duplicate,heldCohorts=held,statusCounts=dict(counts),sourceRoleSHA=digest(D/'attack-role-source.csv'),initialBandCounts=dict(Counter(row['actualInitialHPBandReview']for values in observed.values()for row in values)),rows=observed,overall='CONTROLLED_COHORT_OBSERVED_REVIEW_NOT_COMPLETE_BALANCE'if not missing and not held and not duplicate else 'PARTIAL_RETAIN_UNOBSERVED_AND_HOLDS')
if __name__=='__main__':
    a=argparse.ArgumentParser(description=__doc__);a.add_argument('run',nargs='+',type=Path);a.add_argument('--out',type=Path,required=True);p=a.parse_args();require(not p.out.exists(),'write to new independent report');r=report(p.run);p.out.write_text(json.dumps(r,indent=2));print(r['overall'],r['observedUnique'],r['statusCounts'])
