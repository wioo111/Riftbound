"""Single slot controlled native A/B. Must run sequentially, after root approval."""
from pathlib import Path
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from zipfile import ZipFile
p=argparse.ArgumentParser()
p.add_argument('mode',choices=('cold',))
p.add_argument('--slot',required=True,choices=('root-alone-3670016',))
p.add_argument('--port',required=True,type=int)
p.add_argument('--a-jar',type=Path,required=True);p.add_argument('--a-sha',required=True)
p.add_argument('--b-jar',type=Path);p.add_argument('--b-sha')
a=p.parse_args();d=Path(__file__).resolve().parent
ws=Path('/workspace/scratch/8b668d397669')
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
base=a.a_jar.resolve(strict=True);base_sha=a.a_sha;assert H(base)==base_sha
jar=base;sha=base_sha;diff=[]
with ZipFile(jar) as z:assert not z.testzip()
r=json.loads((d/'build/receipt.json').read_text());probe=d/'build/observer-srg.jar'
assert H(probe)==r['observer'] and H(d/'FarmProbe.java')==r['source']
original=ws/'close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic'
manifest=lambda w:{f.relative_to(w).as_posix():H(f) for f in sorted(w.rglob('*'))if f.is_file()and f.name!='session.lock'}
original_pin=json.loads((d/'donor-manifest.json').read_text());assert len(original_pin)==33 and manifest(original)==original_pin
prevdir=Path('/tmp/rift66-farm-native/run-warm'); prev0=json.loads((prevdir/'receipt.json').read_text()); assert prev0['exit']==0 and prev0['eof'] and prev0['four_dimensions'] and prev0['no_forceload'] and prev0['original_unchanged'] and prev0['package']==base_sha and H(prevdir/'terminal.raw.log')==prev0['raw'] and any('HOLD phase=4 age=365' in l for l in prev0['proof'])
r2dir=Path('/tmp/rift66-farm-resume/run-resume'); prev2=json.loads((r2dir/'receipt.json').read_text());assert prev2['exit']==0 and prev2['eof'] and prev2['four_dimensions'] and prev2['no_forceload'] and prev2['original_unchanged'] and prev2['package']==base_sha and H(r2dir/'terminal.raw.log')==prev2['raw'] and any('NATIVE_BUCKET pickup' in l for l in prev2['proof']) and any('HOLD phase=5 age=214' in l for l in prev2['proof'])
donor=r2dir/'Farm66Synthetic';old_items='';pin=json.loads((r2dir/'saved-manifest.json').read_text());assert manifest(donor)==pin
src3=Path('/tmp/rift66-farm-r3/run-resume')
if a.mode=='cold':
 prev=json.loads((src3/'receipt.json').read_text())
 assert prev['exit']==0 and prev['eof'] and prev['four_dimensions'] and prev['no_forceload'] and (prev['passed'] or prev.get('ordinary_use_completed'))
 assert H(src3/'terminal.raw.log')==prev['raw']
 assert prev['package']==base_sha and re.fullmatch('[0-9a-f]{64}',prev['old_items_sha'])
 old_items=prev['old_items_sha']; harvested=any('NATIVE_MATURE ' in l for l in prev['proof']) and prev['passed']
 donor=src3/'Farm66Synthetic'
 pin=json.loads((src3/'saved-manifest.json').read_text());assert manifest(donor)==pin
def available():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=available();time.sleep(2);second=available()
 assert min(first,second)>=3670016,('sole JVM startup gate',first,second)
 return first,second
gate()
run=d/f'run-{a.mode}'
raw=run/'terminal.raw.log'
assert not raw.exists() and not (run/'launch-reserved').exists()
with socket.socket() as s:s.bind(('127.0.0.1',a.port))
properties=f'level-name=Farm66Synthetic\nlevel-seed=2029\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=180000\n'
world=run/'Farm66Synthetic'
if not run.exists():
 assert shutil.disk_usage(d).free>=170*1024**2 and shutil.disk_usage(ws).free>=170*1024**2,'dual disk reserve before private world clone'
 run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
 shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 for f in (jar,probe):(run/'mods'/f.name).symlink_to(f.resolve())
 (run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
 (run/'eula.txt').write_text('eula=true\n');(run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'server.properties').write_text(properties)
 (run/'input.json').write_text(json.dumps(pin,indent=2)+'\n')
 (run/'staged-ok').write_text('private complete clone, not yet launched\n')
assert (run/'staged-ok').is_file() and manifest(world)==pin and manifest(donor)==pin
assert {f.name:H(f) for f in (run/'mods').iterdir()}=={jar.name:sha,probe.name:r['observer']}
assert (run/'server.properties').read_text()==properties
assert (run/'libraries').resolve(strict=True)==(ws/'qa-common/forge-server/libraries').resolve(strict=True)
startup=gate()
with (run/'launch-reserved').open('x') as out:out.write(str(startup)+'\n')
cmd=[str(ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1',
 '-Djava.awt.headless=true','-Dfarm66.native=true','-Dfarm66.mode='+a.mode,'-Dfarm66.warmDigest='+old_items,'-Dfarm66.harvested='+str(harvested).lower(),
 '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('NATIVE_FARM66 START',run,startup,flush=True)
proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def pump():
 for line in proc.stdout:q.put(line)
 q.put(None)
threading.Thread(target=pump,daemon=True).start()
start=time.monotonic();stop=None;proof=[];dims=set();eof=False;zero=False
with raw.open('x') as out:
 def stop_normally(reason):
  global stop
  if stop is not None:return
  stop=time.monotonic();out.write('QA> dimension-specific forceload query; save-all flush; stop '+reason+'\n');out.flush()
  if proc.poll() is None:
   try:proc.stdin.write('execute in minecraft:overworld run forceload query\nexecute in riftstrata:far_rift run forceload query\nsave-all flush\nstop\n');proc.stdin.flush()
   except BrokenPipeError:pass
 while True:
  if stop is None and (available()<1536*1024 or time.monotonic()-start>950 or shutil.disk_usage(d).free<100*1024**2 or shutil.disk_usage(ws).free<100*1024**2):
   stop_normally('safety deadline')
  if stop is not None and time.monotonic()-stop>120 and proc.poll() is None:
   raise SystemExit(f'HOLD normal save still pending, JVM slot not released PID {proc.pid}')
  try:line=q.get(timeout=.5)
  except queue.Empty:
   if proc.poll() is not None and stop is not None and time.monotonic()-stop>120:break
   continue
  if line is None:eof=True;break
  out.write(line);out.flush()
  if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zero=True
  if 'NATIVE_FARM66 ' in line:
   proof.append(line.strip());print(line,end='',flush=True)
   if 'STOP_NOW' in line:stop_normally('case ended')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line):dims.add(m[1])
rc=proc.wait(timeout=20);assert manifest(donor)==pin and manifest(original)==original_pin and manifest(prevdir/'Farm66Synthetic')==json.loads((prevdir/'saved-manifest.json').read_text()) and manifest(r2dir/'Farm66Synthetic')==json.loads((r2dir/'saved-manifest.json').read_text())
expected={'resume':'WARM_PASS','cold':'COLD_PASS'}[a.mode]
passed=any(expected in l for l in proof) and not any(' HOLD 'in l for l in proof)
sha_items=next((m[1]for l in reversed(proof) if(m:=re.search(r'digest=([0-9a-f]{64})',l))),None)
if rc==0 and eof and len(dims)==4:
 (run/'saved-manifest.json').write_text(json.dumps(manifest(world),indent=2)+'\n')
receipt=dict(mode=a.mode,package=sha,base=base_sha,byte_changes=diff,observer=H(probe),source_manifest=H(run/'input.json'),
 ordinary_use_completed=any('NATIVE_READY digest=' in l for l in proof),source=str(donor),source_unchanged=True,original_unchanged=True,startup=startup,raw=H(raw),proof=proof,
 dimensions=sorted(dims),four_dimensions=len(dims)==4,exit=rc,eof=eof,no_forceload=zero,passed=passed,old_items_sha=sha_items)
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2))
raise SystemExit(0 if rc==0 and eof and zero and len(dims)==4 and passed else 2)
