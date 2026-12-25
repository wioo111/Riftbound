"""Fail-closed aggregation of the six actual matched native density receipts.

Do not infer actual natural density from registry weights, treat an absent
baseline as zero effect, substitute seeds, or convert LOS samples into human
viewing evidence. Reads original logs and input receipts; never starts Java.
"""
from pathlib import Path
from collections import Counter
import argparse, hashlib, json, re

FOUR=('minecraft:zombie','minecraft:skeleton','minecraft:spider','minecraft:creeper')
CONTEXT={'surface_night':'surface','underground_day':'underground','underground_night':'underground'}
VARIANTS=('control','modified')
OLD_METRICS=('PLACEMENT_ATTEMPTS','LIVE_NATURAL_BIRTHS','STOCK_SAMPLE_SUM','VISIBLE_32_SAMPLE_SUM','TARGETING_ACTOR_SAMPLE_SUM')
NEW_METRICS=('PLACEMENT_ALLOWED','BIRTH_SKY_EXPOSURE','NATIVE_NATURAL_STOCK_SAMPLE_SUM','NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM','NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM','DISTINCT_VISIBLE_LOS','DISTINCT_TARGETING_ACTOR','DISTINCT_NATURAL_VISIBLE_LOS','DISTINCT_NATURAL_TARGETING_ACTOR')

class Hold(ValueError):pass

def need(ok,msg):
    if not ok:raise Hold(msg)

def sha(path):
    with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def read_one(lines,tag,required=True):
    exact=[line.split('RESHAPE_ECOLOGY '+tag+' ',1)[1] for line in lines if 'RESHAPE_ECOLOGY '+tag+' ' in line]
    if not exact and not required:return None
    need(len(exact)==1,('missing/duplicated native metric',tag,len(exact)))
    return exact[0]

def parse_map(string,tag):
    if string is None:return None
    need(string.startswith('{')and string.endswith('}'),('map format',tag,string))
    if string=='{}':return {}
    out={}
    for kv in string[1:-1].split(', '):
        key,number=kv.rsplit('=',1)
        need(re.fullmatch(r'(surface|underground|unknown)/(?:openSky/|covered/)?[a-z0-9_]+:[a-z0-9_/.-]+',key) and number.isdecimal()and key not in out,('invalid native count',tag,kv))
        out[key]=int(number)
    return out

def load(receipt):
    r=json.loads(receipt.read_text());d=receipt.parent;raw=d/'native.log';begin=json.loads((d/'input.json').read_text())
    need(r['input']==begin and r['passed'] is True and r['clean'] is True and not r['failure']and r['noHumanPlayer'] is True and sha(raw)==r['sha256'],('unacceptable source receipt/log',str(receipt)))
    need(set(begin)>={'sha','package','observer','seed','x','z','ticks','context','variant','controlDatapack','stockForge'},('missing input descriptor',str(receipt)))
    need(begin['context'] in CONTEXT and begin['variant'] in VARIANTS,'invalid context/variant')
    # Control changes only one actual datapack resource. If an archive has
    # omitted the world datapack, the receipt alone is not enough for PASS.
    world=d/'ReshapeEcologySynthetic';control=world/'datapacks/ecology-control'
    need(world.is_dir() and all(p.name=='ecology-control' for p in (world/'datapacks').iterdir()) if (world/'datapacks').is_dir() else world.is_dir(),'unmatched external datapack')
    if begin['variant']=='control':
        paths={'pack.mcmeta','data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json'}
        need(control.is_dir() and paths==set(begin['controlDatapack'])=={p.relative_to(control).as_posix()for p in control.rglob('*')if p.is_file()},'control only exact no-op biome datapack')
        need(all(sha(control/p)==begin['controlDatapack'][p]for p in paths),'actual control resource hash mismatch')
        need(json.loads((control/'data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json').read_text())=={'type':'forge:none'},'actual control must disable only ordinary weights')
    else:need(begin['controlDatapack'] is None and not control.exists(),'modified run used control override')
    lines=raw.read_text(errors='strict').splitlines()
    need(not any('RESHAPE_ECOLOGY HOLD ' in line for line in lines),'actual native observer HOLD')
    start=read_one(lines,'START');anchor=read_one(lines,'ANCHOR');ready=read_one(lines,'NATIVE_READY');window=read_one(lines,'WINDOW');read_one(lines,'DONE')
    m=re.search(r'seed=(-?\d+) variant=(\w+) context=(\w+) x=(-?\d+) z=(-?\d+) ticks=(\d+) plainsZ=(\d+)->(\d+)',start)
    need(m is not None,'native start descriptor');v=m.groups();need((int(v[0]),v[1],v[2],int(v[3]),int(v[4]),int(v[5]))==(begin['seed'],begin['variant'],begin['context'],begin['x'],begin['z'],begin['ticks']),'actual native input mismatch')
    old,actual=map(int,v[6:]);need(old>0 and actual==(old if begin['variant']=='control'else max(1,(3*old+5)//10)),'active actual weight control mismatch')
    need(' layer='+CONTEXT[begin['context']]+' ' in anchor and anchor.endswith(' time='+('6000' if begin['context']=='underground_day'else'18000')),'actual native anchor/layer/time')
    ready_num=re.search(r'actualSpawnableChunks=(\d+) warmup=100',ready);need(ready_num and int(ready_num[1])>0,'native spawning not ready')
    w={k:int(n)for k,n in re.findall(r'(\w+)=(\d+)',window)}
    need(w.get('actualTicks',0)>=begin['ticks']-1 and w.get('samples',0)==begin['ticks']//100 and w.get('unmatchedJoin',-1)==0,'actual native matching window incomplete')
    maps={k:parse_map(read_one(lines,k,k in OLD_METRICS),k)for k in OLD_METRICS+NEW_METRICS}
    # These were present in the first actual observer although older QA receipts
    # did not persist them as separate JSON maps. Trust exact raw, never infer.
    need(maps['PLACEMENT_ALLOWED'] is not None and maps['BIRTH_SKY_EXPOSURE'] is not None,'native approval/sky exposure counts absent')
    for k in OLD_METRICS:need(maps[k]==r['actual'][k],('native raw/receipt mismatch',k))
    need(anchor==r['actual']['anchor'] and w==r['actual']['window'] and sum(maps['PLACEMENT_ATTEMPTS'].values())>0,'native receipt mismatch or no actual spawn attempts')
    for row,n in maps['PLACEMENT_ALLOWED'].items():need(n<=maps['PLACEMENT_ATTEMPTS'].get(row,0),('allowed exceeds attempted placement',row))
    sky=Counter()
    for key,n in maps['BIRTH_SKY_EXPOSURE'].items():
        a,b,c=key.split('/',2);need(b in ('openSky','covered'),'invalid sky category');sky[a+'/'+c]+=n
    need(dict(sky)==maps['LIVE_NATURAL_BIRTHS'],'actual birth sky partition mismatch')
    if maps['NATIVE_NATURAL_STOCK_SAMPLE_SUM'] is not None:
        need(w.get('unresolvedWarmupJoin',-1)==0 and w.get('confirmedNaturalIdentityCount',-1)==w.get('warmupNativeNatural',-2)+sum(maps['LIVE_NATURAL_BIRTHS'].values()),'natural origin warmup or measured UUID provenance incomplete')
        for metric,total in [('NATIVE_NATURAL_STOCK_SAMPLE_SUM','STOCK_SAMPLE_SUM'),('NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM','VISIBLE_32_SAMPLE_SUM'),('NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM','TARGETING_ACTOR_SAMPLE_SUM')]:
            need(maps[metric] is not None,('missing actual v2 natural origin map',metric))
            for k,n in maps[metric].items():need(n<=maps[total].get(k,0),('native-origin samples exceed all-origin',metric,k))
    for unique,samples in [('DISTINCT_VISIBLE_LOS','VISIBLE_32_SAMPLE_SUM'),('DISTINCT_TARGETING_ACTOR','TARGETING_ACTOR_SAMPLE_SUM'),('DISTINCT_NATURAL_VISIBLE_LOS','NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM'),('DISTINCT_NATURAL_TARGETING_ACTOR','NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM')]:
        if maps[unique] is not None:
            for k,n in maps[unique].items():need(n<=maps[samples].get(k,0),('distinct exceeds sampled observations',k))
    return dict(receipt=str(receipt),receipt_sha=sha(receipt),log_sha=r['sha256'],input=begin,anchor=anchor,window=w,weight=[old,actual],spawnable=int(ready_num[1]),metrics=maps)

def subset(run,metric,layer,kind=None):
    m=run['metrics'][metric]
    if m is None:return None
    return {k[len(layer)+1:]:n for k,n in m.items() if k.startswith(layer+'/') and (kind is None or kind(k[len(layer)+1:]))}

def totals(run,metric,layer,kind=None):
    m=subset(run,metric,layer,kind)
    return None if m is None else sum(m.values())

def native_rate(run,n):return None if n is None else n*72000/run['window']['actualTicks']
def mean_stock(run,n):return None if n is None else n/run['window']['samples']
def reduction(a,b):return None if a in (None,0)or b is None else 100*(1-b/a)
def ratio(n,d):return None if n is None or d in (None,0)else n/d

def pair(c,m):
    a,b=c['input'],m['input'];context=a['context'];layer=CONTEXT[context]
    need(context==b['context'] and a['variant']=='control'and b['variant']=='modified','mismatched run pair')
    for k in ('sha','package','observer','seed','x','z','ticks','stockForge'):need(a[k]==b[k],('actual unmatched input',k,a[k],b[k]))
    need(c['anchor']==m['anchor'] and c['weight'][0]==m['weight'][0] and c['spawnable']==m['spawnable'],'native actual anchor/table/spawnable chunk mismatch')
    result={};groups=[(entity,lambda k,e=entity:k==e)for entity in FOUR]+[
        ('four_combined',lambda k:k in FOUR),('other_vanilla',lambda k:k.startswith('minecraft:')and k not in FOUR),('all_mod',lambda k:k.startswith('riftstrata:')),('all_hostile',lambda k:True)]
    for label,select in groups:
        cols={}
        for v,run in (('control',c),('modified',m)):
            n=lambda metric:totals(run,metric,layer,select)
            cols[v]=dict(attempts=n('PLACEMENT_ATTEMPTS'),placement_allowed=n('PLACEMENT_ALLOWED'),live_natural_births=n('LIVE_NATURAL_BIRTHS'),
                live_natural_births_per_player_hour=native_rate(run,n('LIVE_NATURAL_BIRTHS')),
                mean_stock_all_origins=mean_stock(run,n('STOCK_SAMPLE_SUM')),
                mean_stock_native_natural_origin=mean_stock(run,n('NATIVE_NATURAL_STOCK_SAMPLE_SUM')),
                mean_visible_LOS_observations=mean_stock(run,n('VISIBLE_32_SAMPLE_SUM')),
                mean_natural_visible_LOS=mean_stock(run,n('NATIVE_NATURAL_VISIBLE_32_SAMPLE_SUM')),
                mean_targeting_actor=mean_stock(run,n('TARGETING_ACTOR_SAMPLE_SUM')),
                mean_natural_targeting_actor=mean_stock(run,n('NATIVE_NATURAL_TARGETING_ACTOR_SAMPLE_SUM')),
                distinct_visible_LOS=n('DISTINCT_VISIBLE_LOS'),distinct_targeting_actor=n('DISTINCT_TARGETING_ACTOR'),
                distinct_native_natural_visible_LOS=n('DISTINCT_NATURAL_VISIBLE_LOS'),distinct_native_natural_targeting_actor=n('DISTINCT_NATURAL_TARGETING_ACTOR'))
        for key in ('live_natural_births_per_player_hour','mean_stock_all_origins','mean_stock_native_natural_origin'):
            cols[key+'_reduction_pct']=reduction(cols['control'][key],cols['modified'][key])
        result[label]=cols
    f=result['four_combined'];density=f['mean_stock_native_natural_origin_reduction_pct'];birth=f['live_natural_births_per_player_hour_reduction_pct']
    # One matched stationary window remains only a controlled observation.
    # Lack of native-origin stock provenance in old logs does not permit an
    # all-origin or weight-based substitute for actual natural density.
    unknown={v:sum(n for key,n in r['metrics']['LIVE_NATURAL_BIRTHS'].items()if key.startswith('unknown/'))for v,r in zip(VARIANTS,(c,m))}
    target='UNKNOWN_LAYER_BIRTHS'if any(unknown.values()) else 'UNMEASURED_NATIVE_ORIGIN'if density is None else('OBSERVED_TARGET_BAND'if 60<=density<=75 else 'OUTSIDE_TARGET_BAND')
    modshare={v:{'distinct_visible_LOS':ratio(result['all_mod'][v]['distinct_visible_LOS'],result['all_hostile'][v]['distinct_visible_LOS']),
                   'native_natural_birth_share':ratio(result['all_mod'][v]['live_natural_births'],result['all_hostile'][v]['live_natural_births'])}for v in VARIANTS}
    return dict(context=context,layer=layer,anchor=c['anchor'],sample_target=target,native_stock_reduction=density,birth_rate_reduction=birth,
                mod_share=modshare,unknown_birth_layers=unknown,groups=result,
                longest_sampled_no_seen_hostile_ticks={v:r['window'].get('longestNoVisibleSampleTicks')for v,r in zip(VARIANTS,(c,m))},
                longest_sampled_no_seen_mod_ticks={v:r['window'].get('longestNoVisibleModSampleTicks')for v,r in zip(VARIANTS,(c,m))},
                all_exact_species_raw={v:r['metrics']for v,r in zip(VARIANTS,(c,m))},
                receipts={v:{'receipt_sha':r['receipt_sha'],'log_sha':r['log_sha']}for v,r in zip(VARIANTS,(c,m))})

def aggregate(receipts):
    need(len(receipts)==6,'exactly all three predeclared pairs (six fresh native runs) are required')
    runs=[load(p)for p in receipts];index={}
    for r in runs:
        p=r['input'];k=(p['context'],p['variant']);need(k not in index,'duplicate context/window');index[k]=r
    need(index.keys()=={(c,v)for c in CONTEXT for v in VARIANTS},'missing required context')
    first=runs[0]['input']
    for r in runs:
        for k in ('sha','package','observer','seed','x','z','ticks','stockForge'):need(r['input'][k]==first[k],('unmatched run suite',k))
    report={k:pair(index[(k,'control')],index[(k,'modified')])for k in CONTEXT}
    need(report['underground_day']['anchor'].split(' time=')[0]==report['underground_night']['anchor'].split(' time=')[0],'underground day/night native cave mismatch')
    return dict(scope='One predeclared matched controlled native seed and stationary synthetic observer; actual births/stock/LOS separated. Not general regional density, graphical view, or unassisted survival acceptance.',production=first['package'],source=first['sha'],observer=first['observer'],seed=first['seed'],windows=report,overall='LIMITED_ACTUAL_OBSERVATION_NOT_FULL_329_CLOSURE')

if __name__=='__main__':
    arg=argparse.ArgumentParser(description=__doc__);arg.add_argument('receipt',nargs='+',type=Path);arg.add_argument('--out',type=Path,required=True);a=arg.parse_args()
    need(not a.out.exists(),'do not overwrite result')
    try:r=aggregate(a.receipt)
    except (Hold,ValueError,KeyError,OSError,UnicodeError)as e:r={'scope':'native receipt HOLD; no density reduction asserted','overall':'HOLD','reason':str(e)}
    with a.out.open('x')as f:json.dump(r,f,indent=2)
    print(r['overall']);raise SystemExit(2 if r['overall']=='HOLD'else 0)
