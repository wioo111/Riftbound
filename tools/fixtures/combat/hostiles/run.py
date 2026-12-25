"""Exact official Forge package + controlled native E333 actor. No second cloud Java; no natural survival claim."""
from pathlib import Path
from collections import Counter
from gate_analyzer import classify
import argparse,hashlib,json,os,re,socket,subprocess,sys,zipfile,csv,time,shutil
D=Path(__file__).resolve().parent;sys.path.insert(0,str(D.parent));from cloud_lane_gate import verify_cloud_slot
PIN={"renamer-2.0.4-all.jar":"86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c","mappings.tsrg":"bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15"}
def digest(p):
    with p.open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()
def need(ok,error):
    if not ok:raise ValueError(error)
def put(p,a):
    with p.open('x')as f:json.dump(a,f,ensure_ascii=False,indent=2,sort_keys=True)
def main():
    p=argparse.ArgumentParser(description=__doc__);lease=p.add_mutually_exclusive_group(required=True);lease.add_argument('--confirmed-sole-java-slot',action='store_true');lease.add_argument('--isolated-combat-lane',action='store_true',help='requires actual QA wrapper-held cloud lock and exact CPU 0,1,2; no performance inference')
    for k in ('workspace','official','forge','java','renamer','out'):p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--controlled-flat',action='store_true',help='isolated land-only command-controlled biome; never natural evidence');p.add_argument('--receipt-sha',required=True);p.add_argument('--mode',choices=('iron','matrix','loot','no-loot','response'),required=True);p.add_argument('--difficulty',choices=('easy','normal','hard'),default='normal');p.add_argument('--prefix',default='');p.add_argument('--case-ids',default='',help='Exact comma-delimited predeclared remaining roster after an explicitly retained HOLD; never omit the failed receipt');p.add_argument('--habitat-filter',choices=('all','dry','wet'),default='all');p.add_argument('--disposition-filter',choices=('all','active','passive'),default='all');p.add_argument('--port',type=int,required=True);a=p.parse_args()
    w=a.workspace.resolve(strict=True);allocation=verify_cloud_slot(w,a.isolated_combat_lane)
    for k in ('official','forge','java','renamer'):
        q=getattr(a,k).resolve(strict=True);need(q.is_relative_to(w),('outside chosen workspace',q));setattr(a,k,q)
    o=a.out.resolve();need(o.is_relative_to(w)and o!=w and not o.exists()and shutil.disk_usage(w).free>1024**3,'fresh private test folder');need(1024<=a.port<=65535,'local port');
    m=a.official/'mapped.jar';prod=a.official/'private-complete.jar';r=a.official/'official-receipt.json';rec=json.loads(r.read_text());need(digest(r)==a.receipt_sha and rec['ship'] is False and rec['mapped']==digest(m)and rec['production']==digest(prod)and rec['java']==digest(a.java),'exact official build and JDK')
    cp=(a.official/'compile-classpath.txt').read_text().strip().split(os.pathsep);need(all(Path(f).resolve(strict=True).is_relative_to(w)for f in cp),'classpath escapes approved cloud');need([dict(name=Path(f).name,sha256=digest(Path(f)))for f in cp]==rec['actualCompileClasspath'],'actual CP exact')
    for n,v in PIN.items():need(digest(a.renamer/n)==v,n)
    args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';eula=a.forge/'eula.txt';need((a.forge/args).is_file()and eula.is_file()and re.search(r'(?im)^eula\s*=\s*true\s*$',eula.read_text()),'previous authorized fixture installation required')
    with socket.socket()as sock:sock.bind(('127.0.0.1',a.port))
    rows=list(csv.DictReader((D/'source-35.csv').open()));need(len(rows)==len(set(r['id']for r in rows))==35,'exact roster');distance={'wraith':3.5,'wendigo':5.5,'werewolf':4.75,'ash_feather_hunter':7,'night_hag':5,'shriek_wraith':3.0,'silent_miner':2.6,'court_guard':3.5,'copper_sentinel':3.0,'wreck_hermit':1.8,'abyss_stalker':3,'drowner':2.8,'void_eel':3.0,'crag_burrower':3.5,'crimson_hunter':3.0,'corrosion_wing':4.0,'bone_stitcher':2.5}
    exact=a.case_ids.split(',') if a.case_ids else [];need(len(exact)==len(set(exact)) and set(exact)<={r['id']for r in rows},'exact authorized cohort must list valid unique IDs');wanted=[r for r in rows if r['id'].startswith(a.prefix) and (not exact or r['id']in exact)and (a.habitat_filter=='all' or r['test_habitat'].startswith('water')==(a.habitat_filter=='wet'))and (a.disposition_filter=='all' or (r['disposition']=='passive')==(a.disposition_filter=='passive'))];need(wanted and (not exact or {r['id']for r in wanted}==set(exact)),'predeclared prefix/exact cohort has no or omitted trials');need(not a.controlled_flat or all(not r['test_habitat'].startswith('water')for r in wanted),'flat isolated fixture is land-only');o.mkdir();(o/'species.tsv').write_text(''.join('\t'.join((r['id'],r['disposition'],r['test_habitat'],str(distance.get(r['id'],3.0))))+'\n'for r in rows));classes=o/'classes';classes.mkdir();raw=o/'observer-mapped.jar';obs=o/'observer.jar'
    with (o/'build.log').open('x')as log:
        subprocess.run([str(a.java.parent/'javac'),'-J-Xmx240m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join([str(m)]+cp),'-d',str(classes),str(D/'HostileAudit.java')],stdout=log,stderr=subprocess.STDOUT,check=True)
        with zipfile.ZipFile(raw,'x',compression=zipfile.ZIP_DEFLATED)as z:
            z.write(D/'META-INF-mods.toml','META-INF/mods.toml')
            for f in classes.rglob('*.class'):z.write(f,f.relative_to(classes))
        libs=[n for f in [str(m)]+cp for n in ('--lib',f)];subprocess.run([str(a.java),'-Xmx320m','-XX:ActiveProcessorCount=1','-jar',str(a.renamer/'renamer-2.0.4-all.jar'),'--input',str(raw),'--output',str(obs),'--names',str(a.renamer/'mappings.tsrg'),*libs,'--disable-abstract-param'],stdout=log,stderr=subprocess.STDOUT,check=True)
    with zipfile.ZipFile(prod)as z:need(z.testzip()is None and not any(n.startswith('privateqa/')for n in z.namelist()),'production test class leak')
    with zipfile.ZipFile(obs)as z:need(z.testzip()is None and 'privateqa/hostiles/HostileAudit.class'in z.namelist(),'native private observer')
    begin=dict(qaAllocation=allocation,source=rec['sourceCommit'],production=rec['production'],mapped=rec['mapped'],official=a.receipt_sha,observer=digest(obs),javaSource=digest(D/'HostileAudit.java'),sourceCatalog=digest(D/'source-35.csv'),plan=digest(o/'species.tsv'),mode=a.mode,difficulty=a.difficulty,prefix=a.prefix,exactRequested=exact,fixedDayTime=18000,habitatFilter=a.habitat_filter,dispositionFilter=a.disposition_filter,cohort=sorted(r['id']for r in wanted),controlledFlat=a.controlled_flat,levelSeed=3332026,forgeArgs=digest(a.forge/args));put(o/'input.json',begin)
    (o/'mods').mkdir();(o/'mods/Complete.jar').symlink_to(prod);(o/'mods/observer.jar').symlink_to(obs);(o/'libraries').symlink_to(a.forge/'libraries');(o/'config').mkdir();(o/'config/fml.toml').write_text('versionCheck=false\n');(o/'eula.txt').write_text(eula.read_text());(o/'hostile-private-marker').write_text('new private E333 fixture\n')
    (o/'server.properties').write_text(f'level-name=RiftHostileQA\nlevel-seed=3332026\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=5\nsimulation-distance=4\nspawn-protection=0\ndifficulty={a.difficulty}\nmax-tick-time=300000\n'+('level-type=minecraft:flat\ngenerate-structures=false\n'if a.controlled_flat else ''))
    t=time.monotonic();withpid=o/'owned-java-child.json'
    with (o/'native.log').open('x')as log:
        proc=subprocess.Popen([str(a.java),'-Xms256m','-Xmx1280m','-XX:ActiveProcessorCount=2',f'-Dhostileqa.mode={a.mode}',f'-Dhostileqa.prefix={a.prefix}',f'-Dhostileqa.ids={a.case_ids}',f'-Dhostileqa.habitat={a.habitat_filter}',f'-Dhostileqa.disposition={a.disposition_filter}',f'-Dhostileqa.controlledFlat={str(a.controlled_flat).lower()}','@'+args,'nogui'],cwd=o,stdout=log,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True);put(withpid,dict(pid=proc.pid,source=rec['sourceCommit']))
        try:rc=proc.wait(timeout=10800 if a.mode=='matrix'and a.prefix else 2700)
        except subprocess.TimeoutExpired:
            try:proc.stdin.write('stop\n');proc.stdin.flush();proc.wait(timeout=180)
            except subprocess.TimeoutExpired:proc.terminate();proc.wait(timeout=60)
            raise RuntimeError('controlled native time limit; preserve all raw evidence')
    log=(o/'native.log');text=log.read_text(errors='replace');need(rc==0 and 'HOSTILE_QA WARM_ONLY 'in text and 'HOSTILE_QA HOLD 'not in text and 'All dimensions are saved'in text,'native HOLD / incomplete raw record; snapshot diagnostic only')
    data=json.loads((o/'warm-35.json').read_text());need(data==[json.loads(s)for s in (o/'case-observed.jsonl').read_text().splitlines()],'native append/readback mismatch');expected=len(wanted)*(30 if a.mode=='matrix'else 2 if a.mode=='response'else 1);need(len(data)==expected and {r['case']['id']for r in data}=={r['id']for r in wanted},'missing native cases');need(all(row.get('actualDayTime')==18000 and row.get('actualDifficulty')==a.difficulty for row in data),'actual native fixed difficulty/night differs across cohort')
    if a.mode=='response':need({(r['case']['id'],r['case']['mode'])for r in data}=={(q['id'],mode)for q in wanted for mode in ('shield','fight')},'actual response shield and fight case pair mismatch')
    reviewed=[]
    for row in data:
        c=row['case'];unmatched,chains=classify(row['timeline'])
        got=Counter();counts=Counter({k:n-row['initialPlayerInventoryCounts'].get(k,0)for k,n in row['actualPlayerInventoryCounts'].items()});
        for v in row['actualOfferedLoot'].values():got[v['item']]+=v['count']
        pickupVerified=bool(got)and row['creditedDeath']and row['nativeKilledRemoval']and set(row['nativeItemEntityJoinUUIDs'])==set(row['actualOfferedLoot'])and set(row['actualPickupRequestUUIDs'])==set(row['actualOfferedLoot'])and not row['remainingDropEntities']and all(counts[k]>=n for k,n in got.items())
        directOutcome='measured' if row['postArmorEvents']>0 else 'shield_observed' if row['shieldEvents'] else 'no_actual_damage_in_condition'
        reviewed.append(dict(case=c,measured=directOutcome,actualHpLoss=row['actualOwnHpLoss'],nativeAttemptGateCounts=unmatched,nativeAttemptChains=chains,playerCredit=row['creditedDeath'],pickupVerified=pickupVerified,noMobLootSuppressionObserved=a.mode=='no-loot' and row['creditedDeath']and row['nativeKilledRemoval']and not got,loot=got,blocked=row['shieldEvents'],unsafeExtraDamage=row['unrelatedHpLoss']))
    registered={x['id'].split(':',1)[1]for x in json.loads((o/'runtime-entities.json').read_text())};expectedRegistry={r['id']for r in rows}|{r['id']for r in csv.DictReader((D/'registry-difference.csv').open())};
    put(o/'native-execution.json',dict(begin,runtimeRegistry=digest(o/'runtime-entities.json'),runtimeIDs=len(registered),sourceRegistryIDs=len(expectedRegistry),uncategorizedNativeIDs=sorted(registered-expectedRegistry),missingNativeIDs=sorted(expectedRegistry-registered),observed=len(data),rawSHA=digest(log),timelineSHA=digest(o/'case-observed.jsonl'),actualElapsed=time.monotonic()-t,rows=reviewed,scope='Controlled spawn real AI/actual native player hit events only. Runtime observations separate from all natural encounters, true graphics/human play, and comprehensive balance/final acceptance.'))
    return 0
if __name__=='__main__':raise SystemExit(main())
