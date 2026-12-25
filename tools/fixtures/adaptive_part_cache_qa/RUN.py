#!/usr/bin/env python3
"""One explicitly leased, controlled native source cache arm; no world target generation."""
from pathlib import Path
from itertools import product
import argparse,gzip,hashlib,json,os,queue,re,shutil,signal,socket,subprocess,sys,threading,time,zipfile
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parents[1]/"world"))
from check_abyss import nbt_lite
SEED=7105814753089342048
DIMS={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
WORKS=('rail_station','mechanical_forge','cells','facility_warehouse_works')
CITY=('library','tomb','lower_court_cache','library_reading_nook')
IDENTITY={'A':(4983936,254112,4983936,288,16,16),'B':(315654,17853,330774,18,47,16)}
PHASES=('BEFORE','PRELOADED','BUILT','AFTER')
ROYAL=('processional_rotunda','western_guard_quarters','eastern_archivum','western_foundry_aqueduct','eastern_tribunal','southern_crowned_sanctum','western_memorial_catacombs','eastern_royal_crypt','old_north_procession','old_south_court','rotunda_barracks','rotunda_archive','barracks_foundry','archive_tribunal','foundry_memorial','tribunal_royal_crypt','memorial_sanctum','sanctum_royal_crypt')
FIXED=('waystation_living_railway','living_power','living_storage','living_quarters','mechanical_yard')
def source_pins(package):
    base='data/riftstrata/structures/'
    names=[base+'ancient/'+n+'.nbt'for n in FIXED+WORKS+CITY]+[base+'reshape/royal_court/'+n+'.nbt'for n in ROYAL]
    assert len(names)==len(set(names))==31
    with zipfile.ZipFile(package)as z:return {n:hashlib.sha256(gzip.decompress(z.read(n))).hexdigest()for n in sorted(names)}
def sha(p):
    h=hashlib.sha256()
    with p.open('rb')as f:
        for b in iter(lambda:f.read(1<<20),b''):h.update(b)
    return h.hexdigest()
def tree(root):
    assert root.is_dir()and not root.is_symlink()
    out={}
    for p in sorted(root.rglob('*')):
        assert not p.is_symlink(),f'donor entry symlink {p.name}'
        if p.is_file()and p.name!='session.lock':out[p.relative_to(root).as_posix()]=sha(p)
    return out
def tree_digest(rows):return hashlib.sha256(json.dumps(rows,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def target_slots(world):
    present=[];headers={};checked=0
    for x,z,kind in product(range(-558-8,-558+9),range(436-8,436+9),('region','entities','poi')):
        d=world/kind;p=d/f'r.{x//32}.{z//32}.mca';external=d/f'c.{x}.{z}.mcc'
        if d.is_symlink()or(d.exists()and not d.is_dir()):present.append([kind,x,z,'directory'])
        if external.exists()or external.is_symlink():present.append([kind,x,z,'external'])
        if p not in headers:
            if p.is_symlink()or(p.exists()and not p.is_file()):headers[p]=b'INVALID'
            elif not p.exists():headers[p]=None
            else:
                with p.open('rb')as f:header=f.read(8192)
                headers[p]=header
        h=headers[p];slot=4*((x%32)+(z%32)*32)
        if h is not None and(len(h)!=8192 or any(h[slot:slot+4])):present.append([kind,x,z,'slot'])
        checked+=1
    return dict(checked=checked,present=present,allAbsent=not present)
def cold_world(world):
    def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))if p.exists()else {}
    seed=nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']
    forced={d:nbt(world/d/'data/chunks.dat').get('data',{}).get('Forced',[])for d in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift')}
    return dict(seed=seed,forced=forced,slots=target_slots(world))
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])*1024
def log_audit(raw,arm):
    text=raw.read_text(errors='replace');prefix='ADAPTIVE_CACHE_PARITY '
    holds=[l.split(prefix,1)[1]for l in text.splitlines()if prefix+'HOLD 'in l]
    def rows(pattern):return re.findall(re.escape(prefix)+pattern,text)
    combination=rows(r'COMBINATION works=(\w+) city=(\w+) cardinality=(\d+)')
    expected=list(product(WORKS,CITY))
    combinations=[(w,c,int(n))for w,c,n in combination]
    expected_combos=[(w,c,k+1)for k,(w,c)in enumerate(expected)]
    forces=rows(r'FORCE phase=(\w+) dimension=([\w:]+) count=(\d+)')
    wanted={(p,d,'0')for p,d in product(PHASES,DIMS)}
    identity=rows(r'IDENTITY arm=([AB]) rows=(\d+) lists=(\d+) references=(\d+) residents=(\d+) geometries=(\d+) aggregates=(\d+)')
    values=None if len(identity)!=1 else tuple(map(int,identity[0][1:]))
    samples=rows(r'MEMORY_SAMPLE phase=(\w+) sample=(\d+) heap=(\d+) RSS=(\d+) HWM=(\d+) gc=(\d+)')
    measure=[dict(phase=p,sample=int(i),heap=int(h),RSS=int(r),HWM=int(m),gc=int(g))for p,i,h,r,m,g in samples]
    done=rows(r'DONE arm=([AB]) combos=(\d+) preHeap=(\d+) retainedHeap=(\d+) deltaHeap=(-?\d+) preRSS=(\d+) retainedRSS=(\d+) deltaRSS=(-?\d+) retainedHWM=(\d+) buildNs=(\d+) targetLoaded=(\d+)')
    summary=None
    all_positive=all(x[k]>0 for x in measure for k in ('heap','RSS','HWM','gc'))
    sample_sequence=[(x['phase'],x['sample'])for x in measure]==[(p,i)for p in ('PRELOADED','RETAINED')for i in range(3)]
    sample_valid=sample_sequence and all_positive and all(b['gc']>=a['gc']and b['HWM']>=a['HWM']for a,b in zip(measure,measure[1:]))
    if len(done)==1 and sample_valid:
        v=done[0];a,c,preH,postH,dh,preR,postR,dr,hwm,ns,loaded=(v[0],*map(int,v[1:]))
        median=lambda phase,key:sorted(x[key]for x in measure if x['phase']==phase)[1]
        if a==arm and c==16 and loaded==0 and ns>0 and (preH,postH,preR,postR)==(median('PRELOADED','heap'),median('RETAINED','heap'),median('PRELOADED','RSS'),median('RETAINED','RSS')) and dh==postH-preH and dr==postR-preR and hwm>=max(x['HWM']for x in measure):
            summary=dict(preHeap=preH,retainedHeap=postH,deltaHeap=dh,preRSS=preR,retainedRSS=postR,deltaRSS=dr,retainedHWM=hwm,buildNs=ns,targetLoaded=loaded)
    ok=not holds and rows(r'COLD_PARSED_COURT arm=([AB]) admitted=true')==[arm] and combinations==expected_combos and len(forces)==len(wanted)and set(forces)==wanted and len(identity)==1 and identity[0][0]==arm and values==IDENTITY[arm] and summary is not None
    return dict(passed=bool(ok),holds=holds,combinations=len(combinations),forces=len(forces),identity=values,samples=measure,summary=summary)
def main():
    p=argparse.ArgumentParser()
    p.add_argument('--confirmed-sole-java-slot',action='store_true',required=True);p.add_argument('--arm',choices=('A','B'),required=True)
    for n in ('workspace','runtime','java','forge','production','mapped','observer','observer-manifest','official-receipt','donor-world','donor-receipt'):p.add_argument('--'+n,type=Path,required=True)
    for n in ('java','forge-args','production','mapped','observer','observer-manifest','observer-mapped','official-receipt','donor-receipt','source'):p.add_argument('--'+n+'-sha',required=True)
    p.add_argument('--port',type=int,required=True);p.add_argument('--heap-mib',type=int,choices=(1536,2048),default=1536)
    a=p.parse_args();assert sys.platform.startswith('linux')and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
    W=a.workspace.resolve(strict=True);runtime=a.runtime.resolve()
    assert runtime!=W and runtime.is_relative_to(W)and not runtime.exists()and 1024<=a.port<=65535
    for label in ('java','production','mapped','observer','observer_manifest','official_receipt','donor_receipt'):
        path=getattr(a,label).resolve(strict=True);assert path.is_relative_to(W)and sha(path)==getattr(a,label+'_sha');setattr(a,label,path)
    assert re.fullmatch(r'[0-9a-f]{40}|[0-9a-f]{64}',a.source_sha)
    official=json.loads(a.official_receipt.read_text())
    assert official['ship']is False and official['sourceCommit']==a.source_sha and official['production']==a.production_sha and official['mapped']==a.mapped_sha and official.get('java',a.java_sha)==a.java_sha
    v=subprocess.run([str(a.java),'-version'],capture_output=True,text=True,check=True);assert re.search(r'version "17\.',v.stderr)
    mf=json.loads(a.observer_manifest.read_text())
    assert mf['mapped']==a.observer_mapped_sha and mf['observer']==a.observer_sha and mf['javaSource']==sha(D/'AdaptiveCacheParity.java')and mf['metadata']==sha(D/'META-INF/mods.toml')and mf['buildSource']==sha(D/'BUILD.sh')and mf['runSource']==sha(D/'RUN.py')and mf['compareSource']==sha(D/'COMPARE.py')
    for f in (a.production,a.observer):
        with zipfile.ZipFile(f)as z:
            assert len(z.namelist())==len(set(z.namelist()))and z.testzip()is None
            if f==a.production:assert not any(n.startswith('privateqa/')for n in z.namelist())
    forge=a.forge.resolve(strict=True);args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt'
    assert forge.is_relative_to(W)and sha(forge/args)==a.forge_args_sha
    donor=a.donor_world.resolve(strict=True);dr=json.loads(a.donor_receipt.read_text())
    assert donor.is_relative_to(a.donor_receipt.parent)and not runtime.is_relative_to(donor)and dr['clean']and dr['passed']and dr['javaExit']==0 and dr['eof']and set(dr['dimensions'])==DIMS and dr['bind']['seed']==SEED and not any(dr['forces'].values())
    original=tree(donor);assert original==dr['worldFiles']and dr['rawSHA']==sha(a.donor_receipt.parent/'native.log');coldBefore=cold_world(donor);assert coldBefore['seed']==SEED and coldBefore['slots']==dict(checked=867,present=[],allAbsent=True)and not any(coldBefore['forced'].values())
    donor_size=sum(p.stat().st_size for p in donor.rglob('*')if p.is_file()and p.name!='session.lock')
    assert mem()>=(a.heap_mib+1536)*1024**2 and shutil.disk_usage(W).free>donor_size+int(5.25*1024**3)
    with socket.socket()as sk:sk.bind(('127.0.0.1',a.port))
    runtime.mkdir();world=runtime/'AdaptiveCacheParityQA';shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(world)==original and cold_world(world)==coldBefore
    (runtime/'libraries').symlink_to(forge/'libraries');(runtime/'mods').mkdir();(runtime/'mods/Production.jar').symlink_to(a.production);(runtime/'mods/Observer.jar').symlink_to(a.observer)
    (runtime/'config').mkdir();(runtime/'config/fml.toml').write_text('versionCheck=false\n');(runtime/'eula.txt').write_text('eula=true\n')
    (runtime/'private-adaptive-cache-sentinel').write_text('private exact adaptive cache source parity\n')
    settings=f'level-name={world.name}\nlevel-seed={SEED}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=5\nsimulation-distance=5\ndifficulty=normal\nmax-tick-time=900000\n'
    (runtime/'server.properties').write_text(settings);(runtime/'server.properties.requested').write_text(settings)
    bind=dict(arm=a.arm,source=a.source_sha,production=a.production_sha,mapped=a.mapped_sha,observer=a.observer_sha,observerManifest=a.observer_manifest_sha,observerMapped=a.observer_mapped_sha,official=a.official_receipt_sha,java=a.java_sha,forgeArgs=a.forge_args_sha,donor=a.donor_receipt_sha,donorTree=tree_digest(original),seed=SEED,heap=a.heap_mib,cpu=2,sourcePins=source_pins(a.production))
    (runtime/'input.json').write_text(json.dumps(bind,indent=2)+'\n')
    assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1 and mem()>=(a.heap_mib+1536)*1024**2 and shutil.disk_usage(W).free>5*1024**3
    cmd=[str(a.java),'-Xms256m',f'-Xmx{a.heap_mib}m','-XX:ActiveProcessorCount=2',f'-Dadaptive.cache.arm={a.arm}','@'+args,'nogui']
    started=time.monotonic();proc=subprocess.Popen(cmd,cwd=runtime,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True)
    (runtime/'owned-java-child.json').write_text(json.dumps(dict(pid=proc.pid,bind=bind)))
    q=queue.Queue(maxsize=4096);raw=runtime/'native.log';terminated=False;stop_request=None;stop_reason=None;eof=False;dims=set();last_guard=0
    def pump():
        for line in proc.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=pump,daemon=True).start()
    with raw.open('x')as out:
        while True:
            now=time.monotonic()
            if now-last_guard>=1:
                last_guard=now
                pressure=shutil.disk_usage(W).free<5*1024**3 or mem()<int(1.5*1024**3)
            else:pressure=False
            if (now-started>720 or pressure)and stop_request is None and proc.poll()is None:
                stop_request=now;stop_reason='RESOURCE_GUARD'if pressure else'TIMEOUT';out.write('QA> '+stop_reason+' HOLD normal stop requested\n');out.flush()
                try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
                except BrokenPipeError:pass
                try:proc.send_signal(signal.SIGQUIT)
                except ProcessLookupError:pass
            if stop_request is not None and now-stop_request>60 and proc.poll()is None:
                terminated=True;proc.terminate();break
            try:line=q.get(timeout=.5)
            except queue.Empty:continue
            if line is None:eof=True;break
            out.write(line);out.flush()
            if 'Saving chunks for level' in line:
                m=re.search(r"Saving chunks for level '[^']*'/([a-z0-9_]+:[a-z0-9_]+)",line)
                if m and m[1]in DIMS:dims.add(m[1])
    try:rc=proc.wait(timeout=30)
    except subprocess.TimeoutExpired:terminated=True;proc.kill();rc=proc.wait()
    audit=log_audit(raw,a.arm);unchanged=tree(donor)==original;error=None
    try:after=cold_world(world)
    except Exception as exc:after=None;error=type(exc).__name__+': '+str(exc)
    clean=rc==0 and eof and not terminated and stop_request is None and dims==DIMS and after==coldBefore
    receipt=dict(bind=bind,clean=clean,passed=bool(clean and unchanged and audit['passed']),javaExit=rc,eof=eof,stopReason=stop_reason,dimensions=sorted(dims),donorUnchanged=unchanged,coldBefore=coldBefore,coldAfter=after,coldError=error,worldFiles=tree(world),rawSHA=sha(raw),audit=audit,wallTimeSeconds=time.monotonic()-started,scope='controlled native source object cohort only; no natural generation, gameplay, client memory or performance claim')
    (runtime/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2))
    if not receipt['passed']:raise SystemExit(2)
if __name__=='__main__':main()
