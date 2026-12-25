"""Cloud-only exclusive native functional test. Preserve every closed donor and fixed negative."""
import argparse,gzip,hashlib,json,os,queue,re,shutil,socket,subprocess,sys,threading,time,zipfile
from pathlib import Path
from selection_oracle import FAMILIES,cohort,sha,parse
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parents[1]/'world'))
from check_abyss import nbt_lite
DIMS={'minecraft:overworld':'','minecraft:the_nether':'DIM-1','minecraft:the_end':'DIM1','riftstrata:far_rift':'dimensions/riftstrata/far_rift'}
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])*1024
def tree(root):
    out={}
    for p in sorted(root.rglob('*')):
        assert not p.is_symlink(),p
        if p.is_file() and p.name!='session.lock':out[p.relative_to(root).as_posix()]=sha(p)
    return out
def absent(world,dimension,foot):
    hits=[];headers={};dr=world/DIMS[dimension]
    for x,z in foot:
        for k in ('region','entities','poi'):
            f=dr/k/f'r.{x//32}.{z//32}.mca';e=dr/k/f'c.{x}.{z}.mcc'
            if e.exists() or e.is_symlink():hits.append([k,x,z,'external'])
            if f not in headers:
                if f.is_symlink():headers[f]=b'INVALID'
                elif not f.exists():headers[f]=None
                elif not f.is_file():headers[f]=b'INVALID'
                else:
                    with f.open('rb')as h:headers[f]=h.read(8192)
            h=headers[f];slot=4*((x&31)+32*(z&31))
            if h is not None and (len(h)!=8192 or h[slot:slot+4]!=b'\0'*4):hits.append([k,x,z,'slot'])
    return dict(checked=len(foot)*3,hits=hits,allAbsent=not hits)
def parse_live(lines,prior):
    rooted=tuple(prior['selection']['root']);foot=set(map(tuple,prior['selection']['footprint']))
    expected=prior['selection']['outcome'];actual=[];full=[];native=[];negative=[];done=[]
    for row in lines:
        row=row.split('STRUCTURE_COHORT ',1)[-1].strip()
        if m:=re.fullmatch(r'ACTUAL_MEMBER root=(-?\d+),(-?\d+) id=(\S+) valid=(true|false)',row):
            assert tuple(map(int,m.groups()[:2]))==rooted;actual.append((m[3],m[4]=='true'))
        elif m:=re.fullmatch(r'ACTUAL_NATIVE root=(-?\d+),(-?\d+) member=(\S+) pieces=(\d+) digest=([a-f0-9]{64})',row):
            assert tuple(map(int,m.groups()[:2]))==rooted;native.append((m[3],int(m[4]),m[5]))
        elif m:=re.fullmatch(r'ACTUAL_NEGATIVE root=(-?\d+),(-?\d+) allMembersInvalid=true',row):negative.append(tuple(map(int,m.groups())))
        elif m:=re.fullmatch(r'FULL chunk=(-?\d+),(-?\d+)',row):full.append(tuple(map(int,m.groups())))
        elif m:=re.fullmatch(r'PHYSICAL_COMPLETE root=(-?\d+),(-?\d+) expected=(\S+) chunks=(\d+) controlledSpectator=true',row):
            done.append((tuple(map(int,m.groups()[:2])),m[3],int(m[4])))
    sel=prior['selection'];assert len(full)==len(set(full)) and set(full)==foot and done==[(rooted,expected,len(foot))]
    expected_ids=[m['structure'] for m in prior['setMembers']]
    assert [m for m,v in actual]==expected_ids
    if expected=='NATIVE_INVALID':
        assert not any(v for _,v in actual) and not native and negative==[rooted]
    elif expected in ('DETACHED_TARGET','OTHER_MEMBER'):
        assert [m for m,v in actual if v]==[sel['member']] and native==[(sel['member'],sel['pieces'],sel['digest'])] and not negative
    else:assert expected=='HOST_UNKNOWN' and not native and not negative
    return dict(actualMembers=actual,full=full,exact=True,scope='actual native root identity/references/FULL only; no survival or source-cell acceptance')
def main():
    p=argparse.ArgumentParser(description=__doc__)
    for k in ('workspace','runtime','java','forge','production','mapped','observer','observer-manifest','official-receipt'):p.add_argument('--'+k,type=Path,required=True)
    for k in ('java','production','mapped','observer','observer-manifest','official-receipt','source'):p.add_argument('--'+k+'-sha',required=True)
    p.add_argument('--family',choices=FAMILIES,required=True);p.add_argument('--index',type=int,choices=range(6),required=True);p.add_argument('--mode',choices=['detached','physical','cold'],required=True)
    p.add_argument('--prior',type=Path);p.add_argument('--prior-sha');p.add_argument('--port',type=int,required=True)
    p.add_argument('--heap-mib',type=int,choices=(1024,1280,1536),default=1280);p.add_argument('--confirmed-sole-java-slot',action='store_true',required=True)
    a=p.parse_args()
    assert sys.platform.startswith('linux') and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    W=a.workspace.resolve(strict=True);run=a.runtime.resolve();assert run.is_relative_to(W) and run!=W and not run.exists()
    for k in ('java','production','mapped','observer','observer_manifest','official_receipt'):
        q=getattr(a,k).resolve(strict=True);assert q.is_relative_to(W) and sha(q)==getattr(a,k+'_sha');setattr(a,k,q)
    official=json.loads(a.official_receipt.read_text());assert official['ship'] is False and official['sourceCommit']==a.source_sha and official['production']==a.production_sha and official['mapped']==a.mapped_sha and official['java']==a.java_sha
    manifest=json.loads(a.observer_manifest.read_text());assert manifest['mapped']==a.mapped_sha and manifest['sourceCommit']==a.source_sha and manifest['officialReceipt']==a.official_receipt_sha and manifest['observer']==a.observer_sha
    assert manifest['metadata']==sha(D/'META-INF/mods.toml') and manifest['javaSources']=={n:sha(D/n) for n in ('FirstHostCohort.java','NativeFixedHostObserver.java')}
    with zipfile.ZipFile(a.production)as z:
        assert len(z.namelist())==len(set(z.namelist())) and z.testzip() is None
        setMembers=json.loads(z.read('data/riftstrata/worldgen/structure_set/'+FAMILIES[a.family][0]+'.json'))['structures']
    row=cohort(a.index);seed=row['seed'];dimension='riftstrata:far_rift' if a.family=='FAR_RIFT' else 'minecraft:overworld'
    bind=dict(source=a.source_sha,production=a.production_sha,mapped=a.mapped_sha,observer=a.observer_sha,index=a.index,family=a.family,seed=seed,dimension=dimension)
    forge=a.forge.resolve(strict=True);assert forge.is_relative_to(W)
    forgeArgs=forge/'libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';assert forgeArgs.is_file()
    prior=None;donor=None;before=None;foot=[]
    if a.mode=='detached':assert a.prior is None and a.prior_sha is None
    else:
        assert a.prior and a.prior_sha and a.prior.resolve(strict=True).is_relative_to(W) and sha(a.prior)==a.prior_sha
        prior=json.loads(a.prior.read_text());assert prior['clean'] and prior['evidenceComplete'] and prior['bind']==bind and prior['setMembers']==setMembers
        assert prior['mode']==('detached' if a.mode=='physical' else 'physical') and prior['selection']['root'] is not None
        donor=(a.prior.parent/'StructureCohortSynthetic').resolve(strict=True)
        assert donor.is_relative_to(W) and not run.is_relative_to(donor) and sha(a.prior.parent/'native.log')==prior['rawSHA']
        before=tree(donor);assert before==prior['worldFiles'];foot=prior['selection']['footprint']
        if a.mode=='physical':assert absent(donor,dimension,foot)==prior['virgin'] and prior['virgin']['allAbsent']
    # Independent clone only; no hardlink or sharing mutable world files.
    assert mem()>=int(4.5*1024**3) and shutil.disk_usage(W).free>=5*1024**3+128*1024**2+(sum((donor/q).stat().st_size for q in before)if donor else 0)
    with socket.socket()as s:s.bind(('127.0.0.1',a.port))
    run.mkdir();world=run/'StructureCohortSynthetic'
    if donor:
        shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(world)==before
        if a.mode=='physical':assert absent(world,dimension,foot)['allAbsent']
    (run/'mods').mkdir();(run/'mods/Production.jar').symlink_to(a.production);(run/'mods/Observer.jar').symlink_to(a.observer);(run/'libraries').symlink_to(forge/'libraries')
    (run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
    (run/'eula.txt').write_text('eula=true\n');(run/'structure-cohort-private').write_text('private fixed structure cohort QA\n')
    (run/'footprint.tsv').write_text(''.join(f'{x}\t{z}\n' for x,z in foot))
    (run/'server.properties').write_text(f'level-name={world.name}\nlevel-seed={seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=6\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=300000\n')
    cmd=[str(a.java),'-Xms256m',f'-Xmx{a.heap_mib}m','-XX:ActiveProcessorCount=2',f'-Dcohort.mode={a.mode}',f'-Dcohort.family={a.family}',f'-Dcohort.index={a.index}']
    if prior:
        sel=prior['selection'];x,z=sel['root'];cmd += [f'-Dcohort.rootX={x}',f'-Dcohort.rootZ={z}',f'-Dcohort.expectedOutcome={sel["outcome"]}',f'-Dcohort.expectedDigest={sel["digest"] or ""}',f'-Dcohort.expectedMember={sel["member"] or ""}']
    cmd+=['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
    (run/'input.json').write_text(json.dumps(dict(bind=bind,mode=a.mode,prior=a.prior_sha,heap=a.heap_mib,forgeArgsSHA=sha(forgeArgs),javaSHA=a.java_sha),indent=2)+'\n')
    started=time.monotonic();proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True)
    (run/'owned-java-child.json').write_text(json.dumps(dict(pid=proc.pid,bind=bind)))
    q=queue.Queue(maxsize=4096)
    def pump():
        for line in proc.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=pump,daemon=True).start()
    raw=run/'native.log';lines=[];force=set();dims=set();stop=None;stopAt=None;eof=False
    with raw.open('x')as out:
        def normal(reason):
            nonlocal stop,stopAt
            if stop is not None:return
            stop=reason;stopAt=time.monotonic();out.write('QA> normal save/stop '+reason+'\n');out.flush()
            if proc.poll()is None:
                try:proc.stdin.write(''.join(f'execute in {d} run forceload query\n' for d in sorted(DIMS))+'save-all flush\nstop\n');proc.stdin.flush()
                except BrokenPipeError:pass
        while True:
            if stop is None and (mem()<2*1024**3 or shutil.disk_usage(W).free<5*1024**3 or time.monotonic()-started>2400 or (run/'abort.flag').exists()):normal('safety')
            if stopAt is not None and proc.poll()is None and time.monotonic()-stopAt>120:
                stop='graceful-timeout';proc.terminate()
                try:proc.wait(timeout=15)
                except subprocess.TimeoutExpired:proc.kill();proc.wait(timeout=15)
            try:l=q.get(timeout=.5)
            except queue.Empty:continue
            if l is None:eof=True;break
            out.write(l);out.flush()
            if m:=re.search(r'No force loaded chunks were found in ([a-z_]+:[a-z_]+)$',l.rstrip()):force.add(m[1])
            if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l):dims.add(m[1])
            if 'STRUCTURE_COHORT 'in l:
                lines.append(l.strip());print(l,end='',flush=True)
                if 'STRUCTURE_COHORT STOP_NOW'in l:normal('observer')
    rc=proc.wait(timeout=30)
    def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))if p.exists()else {}
    forces={d:nbt(world/rel/'data/chunks.dat').get('data',{}).get('Forced',[])for d,rel in DIMS.items()}
    unchanged=donor is None or tree(donor)==before
    clean=rc==0 and eof and stop=='observer' and force==dims==set(DIMS) and not any(forces.values()) and unchanged and nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']==seed
    selection=prior['selection']if prior else None;verification=None;virgin=None;error=None;hold=any('STRUCTURE_COHORT HOLD 'in l for l in lines)
    try:
        if a.mode=='detached':
            selection=parse(a.production,a.family,a.index,lines);virgin=absent(world,dimension,selection['footprint'])
            evidence=clean and not hold and virgin['allAbsent']
        else:
            verification=parse_live(lines,prior);evidence=clean and (not hold or selection['outcome']=='HOST_UNKNOWN')
    except Exception as exc:evidence=False;error=repr(exc)
    targetPassed=bool(evidence and selection and selection['outcome']=='DETACHED_TARGET' and a.mode!='detached')
    receipt=dict(bind=bind,setMembers=setMembers,mode=a.mode,clean=clean,evidenceComplete=bool(evidence),targetPassed=targetPassed,selection=selection,virgin=virgin,
        verification=verification,hold=hold,parseError=error,priorSHA=a.prior_sha,rawSHA=sha(raw),worldFiles=tree(world),donorUnchanged=unchanged,
        javaExit=rc,eof=eof,forces=forces,dimensionQueries=sorted(force),dimensions=sorted(dims),wallTimeSeconds=time.monotonic()-started,
        scope='Fixed first host, actual native weighted start, controlled spectator root/footprint and cold identity only. Invalid roots retained; no survival/full source readback claim.')
    (run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print('STRUCTURE_COHORT_RECEIPT',evidence,targetPassed,selection and selection['outcome'],sha(run/'receipt.json'))
    # Complete negative evidence is deliberately nonzero: it can hand off
    # to the same fixed-root physical/cold run, but never look like acceptance.
    return 2 if not evidence else 0 if selection['outcome']=='DETACHED_TARGET' else 3
if __name__=='__main__':raise SystemExit(main())
