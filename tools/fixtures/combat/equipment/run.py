"""Compile private observer and use an exact official complete.jar in a fresh local-only Forge world."""
from pathlib import Path
import argparse,hashlib,json,os,re,socket,subprocess,sys,zipfile,csv,time,shutil
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parent))
from cloud_lane_gate import verify_cloud_slot
PIN={"renamer-2.0.4-all.jar":"86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c","mappings.tsrg":"bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15"}
def digest(p):
    with p.open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()
def need(ok,error):
    if not ok:raise ValueError(error)
def put(p,a):
    with p.open('x')as f:json.dump(a,f,ensure_ascii=False,indent=2,sort_keys=True)
def main():
    p=argparse.ArgumentParser(description=__doc__);lease=p.add_mutually_exclusive_group(required=True);lease.add_argument('--confirmed-sole-java-slot',action='store_true');lease.add_argument('--isolated-combat-lane',action='store_true',help='requires exact live QA wrapper lock, assigned CPU and non-performance allocation')
    for k in ('workspace','official','forge','java','renamer','out'):p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--controlled-flat',action='store_true',help='isolated command-controlled biome; never natural evidence');p.add_argument('--receipt-sha',required=True);p.add_argument('--profile',choices=('pulse','long','defense'),required=True);p.add_argument('--case-prefix',default='');p.add_argument('--port',type=int,required=True);p.add_argument('--legacy-prism',action='store_true');a=p.parse_args()
    w=a.workspace.resolve(strict=True);allocation=verify_cloud_slot(w,a.isolated_combat_lane)
    for k in ('official','forge','java','renamer'):
        q=getattr(a,k).resolve(strict=True);need(q.is_relative_to(w),('cannot use path',q));setattr(a,k,q)
    o=a.out.resolve();need(o.is_relative_to(w)and o!=w and not o.exists()and shutil.disk_usage(w).free>1024**3,'fresh isolated output')
    m=a.official/'mapped.jar';pjar=a.official/'private-complete.jar';r=a.official/'official-receipt.json';rec=json.loads(r.read_text())
    need(a.receipt_sha==digest(r)and rec['ship'] is False and rec['mapped']==digest(m)and rec['production']==digest(pjar)and rec['java']==digest(a.java),'official output receipt mismatch')
    cp=(a.official/'compile-classpath.txt').read_text().strip().split(os.pathsep);need(all(Path(f).resolve(strict=True).is_relative_to(w)for f in cp),'class path escape')
    need([dict(name=Path(f).name,sha256=digest(Path(f)))for f in cp]==rec['actualCompileClasspath'],'exact ordered classpath mismatch')
    for k,v in PIN.items():need(digest(a.renamer/k)==v,k)
    args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';eula=a.forge/'eula.txt';need((a.forge/args).is_file()and eula.is_file()and re.search(r'(?im)^eula\s*=\s*true\s*$',eula.read_text()),'actual prior authorized Forge installation')
    with socket.socket()as sock:sock.bind(('127.0.0.1',a.port))
    o.mkdir();classes=o/'classes';classes.mkdir();observer=o/'observer.jar';raw=o/'mapped-observer.jar'
    with (o/'compile.log').open('x')as log:
        subprocess.run([str(a.java.parent/'javac'),'-J-Xmx240m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join([str(m)]+cp),'-d',str(classes),str(D/'EquipmentAudit.java')],stdout=log,stderr=subprocess.STDOUT,check=True)
        with zipfile.ZipFile(raw,'x',compression=zipfile.ZIP_DEFLATED)as z:
            z.write(D/'META-INF-mods.toml','META-INF/mods.toml')
            for f in classes.rglob('*.class'):z.write(f,f.relative_to(classes))
        libs=[n for f in [str(m)]+cp for n in ['--lib',f]]
        subprocess.run([str(a.java),'-Xmx320m','-XX:ActiveProcessorCount=1','-jar',str(a.renamer/'renamer-2.0.4-all.jar'),'--input',str(raw),'--output',str(observer),'--names',str(a.renamer/'mappings.tsrg'),*libs,'--disable-abstract-param'],stdout=log,stderr=subprocess.STDOUT,check=True)
    with zipfile.ZipFile(pjar)as z:need(z.testzip() is None and not any(n.startswith('privateqa/')for n in z.namelist()),'invalid production')
    with zipfile.ZipFile(observer)as z:need(z.testzip() is None and 'privateqa/equipment/EquipmentAudit.class'in z.namelist(),'invalid private observer')
    start=dict(qaAllocation=allocation,source=rec['sourceCommit'],production=rec['production'],official=a.receipt_sha,mapped=rec['mapped'],observer=digest(observer),javaSource=digest(D/'EquipmentAudit.java'),catalog=digest(D/'source-candidate.csv'),profile=a.profile,casePrefix=a.case_prefix,legacyPrism=a.legacy_prism,controlledFlat=a.controlled_flat,levelSeed=3342026,forgeArgs=digest(a.forge/args));put(o/'input.json',start)
    (o/'mods').mkdir();(o/'mods/Complete.jar').symlink_to(pjar);(o/'mods/observer.jar').symlink_to(observer);(o/'libraries').symlink_to(a.forge/'libraries');(o/'config').mkdir();(o/'config/fml.toml').write_text('versionCheck=false\n');(o/'eula.txt').write_text(eula.read_text());(o/'equipment-private-marker').write_text('new private F334 fixture\n')
    (o/'server.properties').write_text(f'level-name=RiftEquipmentQA\nlevel-seed=3342026\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=5\nsimulation-distance=4\nspawn-protection=0\ndifficulty=normal\nmax-tick-time=300000\n'+('level-type=minecraft:flat\ngenerate-structures=false\n'if a.controlled_flat else ''))
    begin=time.monotonic();cmd=[str(a.java),'-Xms256m','-Xmx1280m','-XX:ActiveProcessorCount=2',f'-Dequipmentqa.profile={a.profile}',f'-Dequipmentqa.casePrefix={a.case_prefix}',f'-Dequipmentqa.legacyPrism={str(a.legacy_prism).lower()}',f'-Dequipmentqa.controlledFlat={str(a.controlled_flat).lower()}','@'+args,'nogui']
    with (o/'native.log').open('x')as log:
        proc=subprocess.Popen(cmd,cwd=o,stdout=log,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True);put(o/'owned-java-child.json',dict(pid=proc.pid,source=rec['sourceCommit']))
        try:rc=proc.wait(timeout=5400 if a.profile=='long'and not a.case_prefix else 1500)
        except subprocess.TimeoutExpired:
            try:proc.stdin.write('stop\n');proc.stdin.flush();proc.wait(timeout=180)
            except subprocess.TimeoutExpired:proc.terminate();proc.wait(timeout=60)
            raise RuntimeError('scope timed out; retain raw evidence')
    text=(o/'native.log').read_text(errors='replace');need(rc==0 and 'EQUIPMENT_QA WARM_ONLY 'in text and 'EQUIPMENT_QA HOLD 'not in text and 'All dimensions are saved'in text,'native HOLD or unclean exit')
    warm=json.loads((o/'warm-results.json').read_text());data=[json.loads(x)for x in (o/'trial-events.jsonl').read_text().splitlines()];need(warm==data,'warm timeline truncated')
    declared=int(re.search(r'EQUIPMENT_QA start .*cases=(\d+)',text)[1]);need(declared==len(warm)==len({t['trial']['id']for t in data}),'missing declared cases')
    runtime=json.loads((o/'runtime-registry.json').read_text());reg={x['id']:x for x in runtime};catalog={row['01_id'] for row in csv.DictReader((D/'source-candidate.csv').open())};need(catalog<=reg.keys(),('catalog ID absent from actual package',catalog-reg.keys()));extra=sorted(i for i,row in reg.items()if i not in catalog and any(row[x]for x in ('isArmor','isArrow','isBow','isCrossbow','isMelee','wearMax')))
    # Distinguish executed observations from quality and coverage. A miss or zero direct damage remains visible.
    unacceptable=[x['trial']['id']for x in warm if x['trial']['mode']in ('melee','cast','bow','crossbow','cone','empowered')and x['hits']==0]
    effects=json.loads((o/'runtime-effects.json').read_text());effectIds={i for items in effects.values()for i in items};expectedEffects={r['id']for r in csv.DictReader((D/'support-effects.csv').open())};
    put(o/'execution-receipt.json',dict(start,registeredEffects=digest(o/'runtime-effects.json'),uncatalogedEffectIDs=sorted(effectIds-expectedEffects),missingEffectIDs=sorted(expectedEffects-effectIds),executed=len(warm),nativeReadback=True,raw=digest(o/'native.log'),warm=digest(o/'warm-results.json'),registry=digest(o/'runtime-registry.json'),registryItems=len(runtime),catalogItems=len(catalog),uncatalogedCombatTypes=extra,zeroDamageCases=unacceptable,elapsed=time.monotonic()-begin,coverage='controlled stationary/lateral target + native packet actions; prefix only if supplied; no GUI, natural acquisition, relocation survival, boss, old-save or final balance pass'))
    return 0
if __name__=='__main__':raise SystemExit(main())
