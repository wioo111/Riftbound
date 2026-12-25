"""Single opt-in invocation for official receipt, private observer build, native server, and raw log + result."""
import argparse,hashlib,json,os,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
def tree(root):
    return {p.relative_to(root).as_posix():sha(p) for p in sorted(root.rglob('*')) if p.is_file() and p.name!='session.lock'}
def virgin_slots(world,footprint):
    headers={}
    for x,z in footprint:
        for d in ('region','entities','poi'):
            r=world/d/f'r.{x//32}.{z//32}.mca'
            e=world/d/f'c.{x}.{z}.mcc'
            if e.exists() or e.is_symlink():return False
            if r not in headers:
                if r.is_symlink() or r.exists() and not r.is_file():return False
                if r.exists():
                    with r.open('rb') as f:headers[r]=f.read(8192)
                else:headers[r]=None
            h=headers[r];slot=4*((x&31)+32*(z&31))
            if h is not None and (len(h)!=8192 or h[slot:slot+4]!=b'\0'*4):return False
    return True
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def main():
    a=argparse.ArgumentParser();a.add_argument('--qa-checkout',type=Path,required=True);a.add_argument('--sole-java-slot',required=True);a.add_argument('--registered-chart-receipt',type=Path);a.add_argument('--field-records',action='store_true');a.add_argument('--reuse-closed-spawn',action='store_true');a=a.parse_args()
    assert sys.platform.startswith('linux') and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    assert re.fullmatch('[0-9a-f]{40}|[0-9a-f]{64}',a.sole_java_slot)
    qa=a.qa_checkout.resolve(strict=True);work=qa/'.local/recovery-toolchain';bundle=work/('actual-'+a.sole_java_slot[:12]);r=json.loads((bundle/'official-receipt.json').read_text())
    mapped=bundle/'mapped.jar';prod=bundle/'private-complete.jar';assert not r['ship'] and r['sourceCommit']==a.sole_java_slot and sha(mapped)==r['mapped'] and sha(prod)==r['production']
    cp=bundle/'compile-classpath.txt';entries=[Path(x)for x in cp.read_text().strip().split(os.pathsep)];assert [(x.name,sha(x)) for x in entries]==[(x['name'],x['sha256'])for x in r['actualCompileClasspath']]
    runtime=work/'forge-runtime';n=json.loads((work/'server-runtime-receipt.json').read_text());assert n['version']=='1.20.1-47.3.0' and len(n['entries'])==66 and all(sha(runtime/k)==v['sha256'] for k,v in n['entries'].items())
    jbin=Path(json.loads((work/'jdk-receipt.json').read_text())['java_home'])/'bin';assert sha(jbin/'java')==r['java']
    mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1]);assert mem()>=3670016 and shutil.disk_usage(work).free>2*1024**3
    flags=[];receipt=None;donor=None;donor_before=None
    assert not a.reuse_closed_spawn or a.registered_chart_receipt
    if a.registered_chart_receipt:
        prior=a.registered_chart_receipt.resolve(strict=True);receipt=json.loads(prior.read_text());sel=receipt['selection'];bind=receipt['bind']
        assert receipt['passed'] and receipt['clean'] and receipt['mode']=='detached' and receipt['virgin']['allAbsent'] and sel['exact'] and sel['selected']==receipt['root']
        assert bind['index']==0 and bind['seed']==7105814753089342048 and bind['source']==r['sourceCommit'] and bind['production']==r['production'] and sha(prior.parent/'native.log')==receipt['rawSHA']
        assert len(receipt['root'])==2 and all(type(x) is int for x in receipt['root'])
        if a.reuse_closed_spawn:
            donor=(prior.parent/'RecoveryBadlandsSynthetic').resolve(strict=True)
            assert donor.is_relative_to(bundle.resolve()) and receipt['javaExit']==0
            assert receipt['virgin']['checked']==3*len(receipt['footprint']) and receipt['footprint']
            donor_before=tree(donor);assert donor_before==receipt['worldFiles'] and virgin_slots(donor,receipt['footprint'])
            x,z=receipt['root'];assert not (donor/'region'/f'r.{x//32}.{z//32}.mca').exists()
        flags=['-Dqa.riftstrata.chart=true',f"-Dqa.riftstrata.rx={receipt['root'][0]}",f"-Dqa.riftstrata.rz={receipt['root'][1]}"]
    if a.field_records:flags.append('-Dqa.riftstrata.fieldRecords=true')
    src=Path(__file__).resolve().parent;run=bundle/(('native-wayfinding-registered-chart' if receipt else 'native-wayfinding-checkout')+('-fields' if a.field_records else '')+('-closed-spawn' if donor else ''));run.mkdir()
    if donor:
        shutil.copytree(donor,run/'PrivateWayfindingCheckout',ignore=shutil.ignore_patterns('session.lock'))
        assert tree(run/'PrivateWayfindingCheckout')==donor_before and virgin_slots(run/'PrivateWayfindingCheckout',receipt['footprint'])
    d=run/'observer-input';d.mkdir();h=qa/'tools/fixtures/recovery_native_qa'
    shutil.copyfile(src/'NativeRecovery.java',d/'NativeRecovery.java');shutil.copyfile(h/'BUILD.sh',d/'BUILD.sh');shutil.copytree(h/'META-INF',d/'META-INF')
    subprocess.run(['bash',d/'BUILD.sh','--confirmed-sole-java-slot',jbin,mapped,r['mapped'],cp,work/'mappings',run/'observer-out'],check=True)
    ob=run/'observer-out/observer-srg.jar';man=json.loads((run/'observer-out/observer-manifest.json').read_text());assert man==dict(mapped=r['mapped'],observer=sha(ob),javaSource=sha(src/'NativeRecovery.java'),metadata=sha(d/'META-INF/mods.toml'))
    (run/'mods').mkdir();(run/'mods/riftstrata-complete.jar').symlink_to(prod);(run/'mods/PRIVATE-QA.jar').symlink_to(ob);(run/'libraries').symlink_to(runtime/'libraries')
    (run/'checkout-sentinel').write_text('private synthetic transaction QA');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n');(run/'eula.txt').write_text('eula=true\n')
    with socket.socket()as sock:sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
    (run/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nlevel-name=PrivateWayfindingCheckout\nlevel-seed=7105814753089342048\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=240000\n')
    p=subprocess.Popen([jbin/'java','-Xms192m','-Xmx1280m','-XX:ActiveProcessorCount=2','-Dqa.riftstrata.checkout=true',*flags,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    q=queue.Queue()
    def reader():
        for line in p.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=reader,daemon=True).start();begin=time.monotonic();passline=False;chartline=None;fieldline=None;optics=None;threshold=None;root_match=None;field_range=None;all_routes=None;holds=[];clean=False;stop=None;log=run/'native.log'
    with log.open('x')as f:
        while True:
            now=time.monotonic()
            if stop is None and (passline or holds or now-begin>420 or mem()<1400*1024):
                if not (passline or holds):holds.append('runtime deadline or memory guard')
                if p.poll()is None:p.stdin.write('save-all flush\nstop\n');p.stdin.flush()
                stop=now
            if stop is not None and now-stop>90 and p.poll()is None:holds.append('own server shutdown timeout');p.terminate();break
            try:s=q.get(timeout=.35)
            except queue.Empty:continue
            if s is None:break
            f.write(s);f.flush()
            if 'WAYFINDING_NATIVE PASS_COMPLETE 'in s:passline=True
            if 'WAYFINDING_NATIVE PASS_FIELD_RECORDS 'in s:fieldline=s.strip()
            if 'WAYFINDING_NATIVE PASS_OPTICS 'in s:optics=s.strip()
            if 'WAYFINDING_NATIVE PASS_THRESHOLD 'in s:threshold=s.strip()
            if 'WAYFINDING_NATIVE PASS_ALL_ROUTE_FAILURES 'in s:all_routes=s.strip()
            if 'WAYFINDING_NATIVE PASS_FIELD_RANGE 'in s:field_range=s.strip()
            if 'WAYFINDING_NATIVE PASS_ROOT_BINDING 'in s:root_match=s.strip()
            if 'WAYFINDING_NATIVE PASS_REGISTERED_CHART 'in s:chartline=s.strip()
            if 'WAYFINDING_NATIVE HOLD 'in s or re.search(r'failed to (transform|apply)|VerifyError|coremod.*error',s,re.I):holds.append(s.strip())
            if 'All dimensions are saved'in s:clean=True
    try:code=p.wait(timeout=20)
    except subprocess.TimeoutExpired:p.kill();code=p.wait();holds.append('own server did not exit')
    donor_unchanged=donor is None or tree(donor)==donor_before
    good=donor_unchanged and passline and clean and code==0 and not holds and bool(receipt)==bool(chartline) and a.field_records==bool(fieldline) and a.field_records==bool(optics) and a.field_records==bool(threshold) and a.field_records==bool(root_match) and a.field_records==bool(field_range) and a.field_records==bool(all_routes)
    res=dict(passed=good,source=r['sourceCommit'],package=r['production'],mapped=r['mapped'],observer=sha(ob),observerSource=man['javaSource'],rawLog=sha(log),clean=clean,exitCode=code,holds=holds,naturalSurvival=False,client=False,reusedClosedSpawn=bool(donor),closedSpawnDonorUnchanged=donor_unchanged,spawnProfile="same-source detached donor; target slots independently virgin" if donor else "fresh seed cold spawn in this invocation",issuedRegisteredPlannedChart=bool(chartline),targetPhysicallyVisited=False,naturalMerchant=False,chartProof=chartline,fieldRecordsProof=fieldline,opticalProof=optics,thresholdProof=threshold,rootAssociationProof=root_match,deepShaftRangeProof=field_range,allTargetFailureProof=all_routes,priorRegistryReceipt=sha(a.registered_chart_receipt) if receipt else None)
    (run/'receipt.json').write_text(json.dumps(res,indent=2)+'\n');print(json.dumps(res));return 0 if good else 2
if __name__=='__main__':raise SystemExit(main())
