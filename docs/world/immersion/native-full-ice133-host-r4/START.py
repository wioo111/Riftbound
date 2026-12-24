"""Exclusive root-assigned Forge observer. Fresh isolated default seed, no candidate chunk loading."""
from pathlib import Path
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from zipfile import ZipFile
p=argparse.ArgumentParser();p.add_argument('--slot',required=True,choices=('root-alone-3670016',));p.add_argument('--port',required=True,type=int);a=p.parse_args()
D=Path(__file__).resolve().parent;W=Path('/workspace/scratch/8b668d397669');O=D/'build'
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
actual=D.with_name('rift133-full-ice-host-r3')/'native'
r=json.loads((actual/'build/receipt.json').read_text());jar=actual/'build/PRIVATE-full133-host-r3-54805-complete.jar'
probe=json.loads((O/'receipt.json').read_text());obs=O/'NEVER-SHIP-observer.jar'
assert r['base']=='54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf' and H(jar)==r['candidate']=='0146a70a2922ac30d32faa03947c8899d4f07442f763f167151de222cc8e88a5'
assert H(obs)==probe['observer'] and H(D/'FullIceDetachedProbe.java')==probe['source']
assert H(actual.parent/'full-sha256.patch')==r['source_patch']
with ZipFile(jar) as z:assert not z.testzip()
prior=D.with_name('rift133-full-ice-seam-r2')/'native/run-detached'
donor=prior/'Full133Synthetic'
old=json.loads((prior/'receipt.json').read_text())
assert old['raw']==H(prior/'terminal.raw.log')=='32ae90ebf34616b8fdb3a6da74fd5e40a0ab08276487cff6bfc96f81b4722454' and old['exit']==0 and old['eof'] and old['four_dimensions'] and old['no_forceload'] and not old['passed']
pin=json.loads((prior/'saved-manifest.json').read_text())
assert H(prior/'saved-manifest.json')=='8e3f6ed9f63363af2835d36571e1a402a33b3655054da216810cfa1a73efd719'
manifest=lambda world:{f.relative_to(world).as_posix():H(f) for f in sorted(world.rglob('*'))if f.is_file()and f.name!='session.lock'}
assert manifest(donor)==pin

def available():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
    first=available();time.sleep(2);second=available()
    assert min(first,second)>=3670016,('sole JVM startup gate',first,second)
    return first,second
gate();run=D/'run-detached';assert not run.exists()
with socket.socket() as sock:sock.bind(('127.0.0.1',a.port))
assert shutil.disk_usage(D).free>=170*1024**2 and shutil.disk_usage(W).free>=170*1024**2
run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
shutil.copytree(donor,run/'Full133Synthetic',ignore=shutil.ignore_patterns('session.lock'))
assert manifest(run/'Full133Synthetic')==pin and manifest(donor)==pin
for f in (jar,obs):(run/'mods'/f.name).symlink_to(f.resolve())
(run/'libraries').symlink_to(W/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'eula.txt').write_text('eula=true\n');(run/'config/fml.toml').write_text('versionCheck=false\n')
(run/'server.properties').write_text(f'level-name=Full133Synthetic\nlevel-seed=12001\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=300000\n')
assert {f.name:H(f)for f in (run/'mods').iterdir()}=={jar.name:r['candidate'],obs.name:probe['observer']}
startup=gate()
with (run/'launch-reserved').open('x')as f:f.write(str(startup)+'\n')
cmd=[str(W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Dfull133qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
assert re.findall(r'Boolean.getBoolean\("([^"]+)"\)',(D/'FullIceDetachedProbe.java').read_text())==['full133qa']
print('NATIVE_FULL133 START',run,startup,flush=True)
proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def pump():
    for line in proc.stdout:q.put(line)
    q.put(None)
threading.Thread(target=pump,daemon=True).start()
raw=run/'terminal.raw.log';start=time.monotonic();stop=None;proof=[];dims=set();zero=0;eof=False;ready_at=None;activated=False
with raw.open('x')as out:
    def normal_stop(reason):
        global stop
        if stop is not None:return
        stop=time.monotonic();out.write('QA> four-dimensional force-load query; save-all flush; stop '+reason+'\n');out.flush()
        if proc.poll() is None:
            try:
                proc.stdin.write('execute in minecraft:overworld run forceload query\nexecute in minecraft:the_nether run forceload query\nexecute in minecraft:the_end run forceload query\nexecute in riftstrata:far_rift run forceload query\nsave-all flush\nstop\n');proc.stdin.flush()
            except BrokenPipeError:pass
    while True:
        if stop is None and (available()<1536*1024 or time.monotonic()-start>500 or min(shutil.disk_usage(D).free,shutil.disk_usage(W).free)<100*1024**2):normal_stop('safety deadline')
        if stop is None and ready_at is not None and not activated and time.monotonic()-ready_at>25:normal_stop('observer activation missed')
        if stop is not None and time.monotonic()-stop>230 and proc.poll() is None:raise SystemExit(f'HOLD normal save awaiting PID {proc.pid}, slot NOT released')
        try:line=q.get(timeout=.5)
        except queue.Empty:continue
        if line is None:eof=True;break
        out.write(line);out.flush()
        if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zero+=1
        if re.search(r'\bDone \([\d.]+s\)!',line):ready_at=time.monotonic()
        if 'NATIVE_FULL133 START private' in line:activated=True
        if 'NATIVE_FULL133 ' in line:
            proof.append(line.strip());print(line,end='',flush=True)
            if 'STOP_NOW' in line:normal_stop('case ended')
        if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line):dims.add(m[1])
rc=proc.wait(timeout=20)
assert manifest(donor)==pin
passed=activated and any('DETACHED_PASS' in l for l in proof) and not any(' HOLD 'in l for l in proof)
world=run/'Full133Synthetic';manifest={f.relative_to(world).as_posix():H(f)for f in sorted(world.rglob('*')) if f.is_file()and f.name!='session.lock'}
(run/'saved-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
receipt=dict(scope='actual Forge detached GenerationContext, original sealed R2 clone, no natural placement or gameplay',source_unchanged=True,base=r['base'],candidate=H(jar),observer=H(obs),startup=startup,raw=H(raw),proof=proof,dimensions=sorted(dims),four_dimensions=len(dims)==4,exit=rc,eof=eof,no_forceload=zero>=4,zero_lines=zero,passed=passed)
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2))
raise SystemExit(0 if rc==0 and eof and zero>=4 and len(dims)==4 and passed else 2)
