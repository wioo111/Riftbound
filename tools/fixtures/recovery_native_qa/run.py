"""Explicit cloud Java lease; never launches on Windows. Isolated native QA only."""
import argparse,datetime,gzip,hashlib,json,os,queue,re,shutil,signal,socket,subprocess,sys,threading,time,zipfile
from pathlib import Path
from selection import sha,cohort,verify_prefix
from witness_stream import expected_count,compare
from measured_process import MeasuredProcess
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parents[1]/'world'))
from check_abyss import nbt_lite
DIMS={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def tree(root):return {p.relative_to(root).as_posix():sha(p)for p in sorted(root.rglob('*'))if p.is_file()and p.name!='session.lock'}
def absent(world,footprint):
    hits=[];headers={}
    for x,z in footprint:
        for k in ('region','entities','poi'):
            d=world/k;f=d/f'r.{x//32}.{z//32}.mca';e=d/f'c.{x}.{z}.mcc'
            if e.exists() or e.is_symlink():hits.append([k,x,z,'external'])
            if f not in headers:
                if f.is_symlink():headers[f]=b'INVALID'
                elif not f.exists():headers[f]=None
                elif not f.is_file():headers[f]=b'INVALID'
                else:
                    with f.open('rb')as h:headers[f]=h.read(8192)
            h=headers[f];slot=4*((x&31)+32*(z&31))
            if h is not None and (len(h)!=8192 or h[slot:slot+4]!=b'\0'*4):hits.append([k,x,z,'slot'])
    return dict(checked=len(footprint)*3,hits=hits,allAbsent=not hits)
def parse_footprint(lines):
    f=[tuple(map(int,m.groups()))for l in lines if (m:=re.search(r'RECOVERY_QA FOOTPRINT chunk=(-?\d+),(-?\d+)$',l))]
    assert len(f)==len(set(f))<=289
    return sorted(f)
def main():
    p=argparse.ArgumentParser()
    for name in ('workspace','runtime','java','forge','production','mapped','observer','observer-manifest','official-receipt'):p.add_argument('--'+name,type=Path,required=True)
    for name in ('java','production','mapped','observer','observer-manifest','official-receipt','source'):p.add_argument('--'+name+'-sha',required=True)
    p.add_argument('--mode',choices=('detached','physical','cold'),required=True);p.add_argument('--index',type=int,choices=range(6),required=True)
    p.add_argument('--profile-native',action='store_true');p.add_argument('--port',type=int,required=True);p.add_argument('--heap-mib',type=int,choices=(1024,1280,1536),default=1280)
    for n in ('prior','witnesses','detached-spawn'):p.add_argument('--'+n,type=Path);p.add_argument('--'+n+'-sha')
    p.add_argument('--confirmed-sole-java-slot',action='store_true',required=True);a=p.parse_args()
    assert sys.platform.startswith('linux') and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    W=a.workspace.resolve(strict=True);run=a.runtime.resolve();assert run.is_relative_to(W)and not run.exists()and run!=W
    for n in ('java','production','mapped','observer','observer_manifest','official_receipt'):
        f=getattr(a,n).resolve(strict=True);assert f.is_relative_to(W)and sha(f)==getattr(a,n+'_sha');setattr(a,n,f)
    official=json.loads(a.official_receipt.read_text());assert official['ship']is False and official['sourceCommit']==a.source_sha and official['production']==a.production_sha and official['mapped']==a.mapped_sha
    with zipfile.ZipFile(a.production)as z:assert len(z.namelist())==len(set(z.namelist())) and z.testzip()is None
    manifest=json.loads(a.observer_manifest.read_text());assert manifest==dict(mapped=a.mapped_sha,observer=a.observer_sha,javaSource=sha(D/'NativeRecovery.java'),metadata=sha(D/'META-INF/mods.toml'))
    version=subprocess.run([str(a.java),'-version'],capture_output=True,text=True,check=True);assert re.search(r'version "17\.',version.stderr)
    forge=a.forge.resolve(strict=True);assert forge.is_relative_to(W)
    args=forge/'libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';assert args.is_file()
    assert mem()>=3670016 and shutil.disk_usage(W).free>=5*1024**3
    row=cohort(a.index);seed=row['seed'];bind=dict(source=a.source_sha,production=a.production_sha,mapped=a.mapped_sha,observer=a.observer_sha,index=a.index,seed=seed)
    prior=None;donor=None;donorBefore=None;digest='';wcount=0;watched=None
    if a.mode=='detached':assert a.prior is None and a.witnesses is None and a.prior_sha is None and a.witnesses_sha is None
    else:
        assert a.prior and a.witnesses and sha(a.prior)==a.prior_sha and sha(a.witnesses)==a.witnesses_sha
        prior=json.loads(a.prior.read_text());assert prior['clean'] and prior['bind']==bind
        assert prior['mode']==('detached'if a.mode=='physical'else 'physical')and prior['passed']
        digest=prior['digest'];assert re.fullmatch('[a-f0-9]{64}',digest)
        donor=(a.prior.parent/'RecoveryBadlandsSynthetic').resolve(strict=True);assert not run.is_relative_to(donor)
        donorBefore=tree(donor);assert donorBefore==prior['worldFiles'] and sha(a.prior.parent/'native.log')==prior['rawSHA']
        wcount=expected_count(a.witnesses)
        if a.mode=='physical':assert absent(donor,prior['footprint'])['allAbsent']
        else:assert prior['witnessSHA']==a.witnesses_sha and wcount>0
    oldRoot=None;oldFoot=None;oldSeedSpawn=None
    if a.detached_spawn is not None or a.detached_spawn_sha is not None:
        assert a.mode=='detached' and a.detached_spawn and a.detached_spawn_sha
        base=a.detached_spawn.resolve(strict=True)
        assert base.is_relative_to(W)and sha(base)==a.detached_spawn_sha
        oldSeedSpawn=json.loads(base.read_bytes())
        assert oldSeedSpawn['clean']and oldSeedSpawn['passed']and oldSeedSpawn['mode']=='detached'and oldSeedSpawn['javaExit']==0 and oldSeedSpawn['bind']['seed']==seed and oldSeedSpawn['bind']['index']==a.index
        assert oldSeedSpawn['dimensions']==sorted(DIMS)and oldSeedSpawn['dimensionQueries']==sorted(DIMS)and sha(base.parent/'native.log')==oldSeedSpawn['rawSHA']
        donor=(base.parent/'RecoveryBadlandsSynthetic').resolve(strict=True);assert donor.is_relative_to(W)and not run.is_relative_to(donor)
        donorBefore=tree(donor);oldRoot=oldSeedSpawn['root'];oldFoot=oldSeedSpawn['footprint'];assert donorBefore==oldSeedSpawn['worldFiles']and len(oldFoot)>0
        assert absent(donor,oldFoot)==oldSeedSpawn['virgin'] and oldSeedSpawn['virgin']['allAbsent']
    with socket.socket()as s:s.bind(('127.0.0.1',a.port))
    run.mkdir();world=run/'RecoveryBadlandsSynthetic'
    if donor is not None:
        # Reuse only the closed predecessor's spawn preparation. The actual
        # footprint/POI/entity slots must still be entirely virgin for physical.
        # Never copy or force a prebuilt target, and never open the donor itself.
        shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
        assert tree(world)==donorBefore
        if a.mode=='physical':assert absent(world,prior['footprint'])['allAbsent']
        if oldFoot:assert absent(world,oldFoot)['allAbsent']

    (run/'mods').mkdir();(run/'mods/Production.jar').symlink_to(a.production);(run/'mods/Observer.jar').symlink_to(a.observer);(run/'libraries').symlink_to(forge/'libraries')
    (run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
    (run/'eula.txt').write_text('eula=true\n');(run/'recovery-native-private').write_text('private recovery native QA\n')
    if a.witnesses:shutil.copyfile(a.witnesses,run/'witnesses.tsv');assert sha(run/'witnesses.tsv')==a.witnesses_sha
    else:(run/'witnesses.tsv').write_bytes(b'')
    (run/'server.properties').write_text(f'level-name={world.name}\nlevel-seed={seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=6\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=300000\n')
    cmd=[str(a.java),'-Xms256m',f'-Xmx{a.heap_mib}m','-XX:ActiveProcessorCount=2',f'-Drecovery.index={a.index}',f'-Drecovery.mode={a.mode}',f'-Drecovery.digest={digest}']
    if a.profile_native:cmd[1:1]=['-XX:FlightRecorderOptions=stackdepth=192','-XX:StartFlightRecording=name=RiftstrataPrivateQA,settings=profile,disk=true,maxsize=48m,dumponexit=true,filename=native-qa.jfr']
    if a.mode=='cold':cmd += [f'-Drecovery.cx={prior["root"][0]}',f'-Drecovery.cz={prior["root"][1]}']
    cmd+=['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
    (run/'input.json').write_text(json.dumps(dict(bind=bind,mode=a.mode,profiledSeparately=a.profile_native,closedSpawnPreparationReused=donor is not None,crossVersionSpawnOnlyDonor=a.detached_spawn_sha,freshTargetSlotCount=prior['virginSlots']['checked'] if a.mode=='physical' and 'virginSlots' in prior else (len(prior['footprint'])*3 if a.mode=='physical' else None),prior=a.prior_sha,witnessSHA=a.witnesses_sha,heap=a.heap_mib,forgeArgsSHA=sha(args),javaSHA=a.java_sha),indent=2)+'\n')
    started=time.monotonic();proc=MeasuredProcess(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True)
    (run/'owned-java-child.json').write_text(json.dumps(dict(pid=proc.pid,bind=bind)))
    q=queue.Queue(maxsize=4096)
    markers={};stageSamples=[];receivedFull=0
    pinnedStart=(Path('/proc')/str(proc.pid)/'stat').read_text().rsplit(')',1)[1].split()[19]
    def stage(stage,chunk=None):
        # Observe THIS JVM's Linux status at the moment the native stdout marker is received.
        # The observer evaluates each FULL only after exactly 20 continuously loaded server ticks.
        if proc.poll()is not None:return
        base=Path('/proc')/str(proc.pid)
        try:
            assert (base/'stat').read_text().rsplit(')',1)[1].split()[19]==pinnedStart
            status=(base/'status').read_text()
            row=dict(stage=stage,pid=proc.pid,utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),elapsed=time.monotonic()-started,fullChunks=receivedFull,lastChunk=chunk,settledTicksSinceFull=20 if chunk else None)
            for k in ('VmRSS','VmHWM'):row[k+'KiB']=int(re.search(r'^'+k+r':\s+(\d+) kB$',status,re.M)[1])
            assert proc.poll()is None and (base/'stat').read_text().rsplit(')',1)[1].split()[19]==pinnedStart
            stageSamples.append(row)
            with (run/'native-memory-milestones.jsonl').open('a')as f:f.write(json.dumps(row)+'\n')
        except (OSError,AssertionError,TypeError,IndexError,ValueError):pass
    def pump():
        nonlocal receivedFull
        for line in proc.stdout:
            if 'Done ('in line and 'For help, type' in line:stage('server-ready')
            elif 'RECOVERY_QA FULL chunk=' in line:
                m=re.search(r'RECOVERY_QA FULL chunk=(-?\d+),(-?\d+)$',line.rstrip())
                if m:
                    receivedFull+=1
                    if receivedFull in (1,32,64,96,128,160,197):stage('footprint-full',list(map(int,m.groups())))
            elif 'RECOVERY_QA NATIVE_FOOTPRINT_COMPLETE' in line:stage('cohort-complete')
            if a.profile_native:
                if m:=re.search(r'RECOVERY_QA FIRST_ELIGIBLE root=(-?\d+),(-?\d+) noReplacement=true',line):
                    markers.update(root=[int(m[1]),int(m[2])],firstEligibleReadUTCns=time.time_ns())
                if m:=re.search(r'RECOVERY_QA NATIVE_GENERATE_NS root=(-?\d+),(-?\d+) nanos=(\d+)',line):
                    end=time.time_ns();assert markers['root']==[int(m[1]),int(m[2])]
                    markers.update(generateDoneReadUTCns=end,elapsedNanos=int(m[3]))
                    (run/'native-profile-window.json').write_text(json.dumps(markers,indent=2)+'\n')
            q.put(line)
        q.put(None)
    threading.Thread(target=pump,daemon=True).start();samples=[];next_sample=started;identity=None;lines=[];force=set();dims=set();stop=None;stopAt=None;eof=False
    def sample():
        nonlocal next_sample,identity
        now=time.monotonic()
        if now<next_sample or len(samples)>=512 or proc.poll()is not None:return
        next_sample=now+5;row=dict(utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),elapsed=now-started)
        try:
            base=Path('/proc')/str(proc.pid);sid=(base/'stat').read_text().rsplit(')',1)[1].split()[19]
            if identity is None:identity=sid
            assert sid==identity and proc.poll()is None
            status=(base/'status').read_text()
            for k in ('VmRSS','VmHWM'):row[k+'KiB']=int(re.search(r'^'+k+r':\s+(\d+) kB$',status,re.M)[1])
            assert (base/'stat').read_text().rsplit(')',1)[1].split()[19]==identity and proc.poll()is None
            row['systemMemAvailableKiB']=mem()
        except (OSError,AssertionError,TypeError,IndexError,ValueError):
            row.pop('VmRSSKiB',None);row.pop('VmHWMKiB',None);row['unavailable']=True
        samples.append(row)
    raw=run/'native.log';lastProgress=started;progressKey=None;dumpCount=0;lastDump=0.
    with raw.open('x')as out:
        def normal_stop(reason):
            nonlocal stop,stopAt
            if stop is not None:return
            stop=reason;stopAt=time.monotonic();out.write('QA> normal save/stop '+reason+'\n');out.flush()
            if proc.poll()is None:
                try:proc.stdin.write(''.join(f'execute in {d} run forceload query\n'for d in sorted(DIMS))+'save-all flush\nstop\n');proc.stdin.flush()
                except BrokenPipeError:pass
        while True:
            sample()
            now=time.monotonic()
            if stop is None and proc.poll()is None and now-lastProgress>100 and now-lastDump>120 and dumpCount<3:
                # Thread diagnostics only for the single Process object this runner launched.
                proc.send_signal(signal.SIGQUIT);lastDump=now;dumpCount+=1
                out.write(f'QA> captured owned native thread stacks stage={progressKey} unchangedSeconds={now-lastProgress:.1f}\n');out.flush()
            if stop is None and (mem()<1536*1024 or shutil.disk_usage(W).free<5*1024**3 or time.monotonic()-started>2400 or (run/'abort.flag').exists()):normal_stop('safety')
            if stopAt is not None and proc.poll() is None and time.monotonic()-stopAt>120:
                out.write('QA> graceful stop deadline exceeded; terminating only this owned server\n');out.flush()
                stop='unsuccessful-stop';proc.terminate()
                try:proc.wait(timeout=15)
                except subprocess.TimeoutExpired:proc.kill();proc.wait(timeout=15)
            try:l=q.get(timeout=.5)
            except queue.Empty:continue
            if l is None:eof=True;break
            out.write(l)
            if 'RECOVERY_QA WITNESS 'not in l:out.flush()
            key=None
            if ms:=re.search(r'Preparing spawn area: (\d+)%',l):key='spawn '+ms[1]
            elif 'RECOVERY_QA 'in l:key=l[l.index('RECOVERY_QA '):].strip()
            elif 'Preparing level' in l or 'Preparing start region' in l or 'Done ('in l:key=l.strip()
            if key and key!=progressKey:lastProgress=now;progressKey=key
            if m:=re.search(r'No force loaded chunks were found in ([a-z_]+:[a-z_]+)$',l.rstrip()):force.add(m[1])
            if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l):dims.add(m[1])
            if 'RECOVERY_QA WITNESS 'in l:continue  # full untouched row remains on disk in native.log
            if 'RECOVERY_QA 'in l:
                lines.append(l.strip());print(l,end='',flush=True)
                if 'RECOVERY_QA STOP_NOW'in l:normal_stop('observer')
    rc=proc.wait(timeout=30);wall=time.monotonic()-started
    def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))if p.exists()else {}
    forces={d:nbt(world/d/'data/chunks.dat').get('data',{}).get('Forced',[])for d in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift')}
    unchanged=donor is None or tree(donor)==donorBefore
    clean=rc==0 and eof and stop=='observer'and force==dims==DIMS and not any(forces.values()) and unchanged and nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']==seed
    foot=parse_footprint(lines);prefix=verify_prefix(a.production,a.index,lines)if a.mode!='cold'else None
    det=[m for l in lines if(m:=re.search(r'RECOVERY_QA DETACHED root=(-?\d+),(-?\d+) pieces=(\d+) bbox=\S+ digest=([a-f0-9]{64})$',l))]
    root=list(map(int,det[0].groups()[:2]))if len(det)==1 else (prior['root']if a.mode=='cold' else None)
    if len(det)==1:digest=det[0][4]
    virgin=absent(world,foot)if a.mode=='detached'and foot else None
    hold=any('RECOVERY_QA HOLD 'in l or 'RECOVERY_QA SELECTED_HOLD 'in l for l in lines)
    if a.mode=='detached':
        passed=(oldRoot is None or (oldRoot==root and sorted(map(tuple,oldFoot))==foot and absent(donor,foot)['allAbsent']))and clean and not hold and len(det)==1 and bool(prefix and prefix['exact']and prefix['selected']==root)and bool(virgin and virgin['allAbsent'])
    else:
        actual=[m for l in lines if(m:=re.search(r'ACTUAL_ROOT root=(-?\d+),(-?\d+) digest=([a-f0-9]{64}) pieces=(\d+)$',l))]
        full=[tuple(map(int,m.groups()))for l in lines if(m:=re.search(r'RECOVERY_QA FULL chunk=(-?\d+),(-?\d+)$',l))]
        watched=compare(run/'witnesses.tsv',raw,wcount)
        passed=clean and not hold and len(actual)==1 and list(map(int,actual[0].groups()[:2]))==prior['root'] and actual[0][3]==prior['digest'] and str(actual[0][4])==str(prior['pieceCount']) and foot==sorted(map(tuple,prior['footprint'])) and sorted(full)==foot and watched['passed'] and wcount>0 and any('NATIVE_FOOTPRINT_COMPLETE' in l for l in lines)
        if a.mode=='physical':passed=passed and bool(prefix and prefix['exact'] and prefix['selected']==root)
    receipt=dict(bind=bind,closedSpawnOnlyDonorSHA=a.detached_spawn_sha,mode=a.mode,clean=clean,passed=bool(passed),root=root,digest=digest,pieceCount=int(det[0][3])if len(det)==1 else prior.get('pieceCount')if prior else None,footprint=foot,selection=prefix,virgin=virgin,witnessSHA=a.witnesses_sha,witnessAudit=watched,priorSHA=a.prior_sha,worldFiles=tree(world),donorUnchanged=unchanged,javaExit=rc,eof=eof,forces=forces,dimensionQueries=sorted(force),dimensions=sorted(dims),rawSHA=sha(raw),stalledProcessThreadDumps=dumpCount,wallTimeSeconds=wall,memory=dict(scope='Owned headless physical diagnostic; no client or matched performance claim',samples=samples,PID=proc.pid,lifetimeKernelPeakRSSKiB=proc.kernelPeakRSSKiB,alignedNativeMilestones=stageSamples,alignedNativeMilestoneSHA=sha(run/'native-memory-milestones.jsonl')if(run/'native-memory-milestones.jsonl').is_file()else None,observedPeakHWMKiB=max((r['VmHWMKiB']for r in samples if 'VmHWMKiB'in r),default=None)),scope='Native detached or controlled spectator footprint and explicit reviewed witnesses only; no survival or full source coverage claim.')
    (run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print('RECOVERY_RECEIPT',receipt['passed'],receipt['clean'],receipt['root'],sha(run/'receipt.json'));return 0 if passed else 2
if __name__=='__main__':raise SystemExit(main())
