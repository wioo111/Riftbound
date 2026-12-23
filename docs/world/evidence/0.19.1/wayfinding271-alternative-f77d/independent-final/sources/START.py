"""Only an explicitly assigned slot may run a single private A or B process."""
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('arm',choices=['A','B']);p.add_argument('mode',choices=['direct','menu'])
p.add_argument('--slot',choices=['root-assigned'],required=True);p.add_argument('--port',type=int,required=True)
a=p.parse_args(); d=Path(__file__).resolve().parent; ws=d.parents[2]
donor_run=d.parent/'native-fixture/run-native-A-R2'
previous=json.loads((donor_run/'receipt.json').read_text())
assert previous['exit']==0 and previous['eof'] and previous['no_forceload'] and len(previous['dimensions'])==4
assert any('two unmodified real natural ladders' in l for l in previous['experiments'])
donor=donor_run/'Alternate271Synthetic'
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
base='f77dca6f67d957d7c19041aa9b93053542ec7b6813b2ca32041a52e36b4425e9'
r=json.loads((d/'build/receipt.json').read_text()); assert r['baseline']==base
jar=ws/'qa-integrated-20261223/offline-22f100b8-full/riftstrata-0.19.1-candidate-complete.jar' if a.arm=='A' else d/'build/PRIVATE-alternate-271-B.jar'
a.sha=base if a.arm=='A' else r['repair'];assert H(jar)==a.sha
probe=d/'build/observer-srg.jar'; assert H(probe)==r['observer']
before=H(donor/'level.dat')
assert before=='c7f14243462b4b07f5a16f16340a6a2a2ef37b2d4c228c55653a7bb3ee3f53c5'
manifest=lambda world:{f.relative_to(world).as_posix():H(f) for f in sorted(world.rglob('*')) if f.is_file() and f.name!='session.lock'}
source_bytes=manifest(donor)
run=d/f'run-R4-{a.arm}-{a.mode}'; raw=run/'terminal.raw.log'
assert not raw.exists() and not (run/'receipt.json').exists()
def memory(): return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=memory();time.sleep(2);second=memory()
 assert min(first,second)>=4400000,('shared start gate',first,second)
 return first,second
gate()
with socket.socket() as t:t.bind(('127.0.0.1',a.port))
properties=f'level-name=Alternate271Synthetic\nlevel-seed=2029\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\nmax-tick-time=180000\n'
world=run/'Alternate271Synthetic'
if not run.exists():
 run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
 shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 (run/'input.json').write_text(json.dumps(source_bytes,indent=2)+'\n')
 for f in (jar,probe):shutil.copy2(f,run/'mods'/f.name)
 (run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
 (run/'eula.txt').write_text('eula=true\n')
 (run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'server.properties').write_text(properties)
 (run/'staged-ok').write_text('Ready before second memory gate\n')
# A second prelaunch gate refusal never starts Java. Resume identical staging only.
assert (run/'staged-ok').is_file() and not (run/'launch-reserved').exists() and not raw.exists()
assert manifest(world)==source_bytes==json.loads((run/'input.json').read_text())
assert {f.name:H(f) for f in (run/'mods').iterdir()}=={jar.name:a.sha,probe.name:r['observer']}
assert (run/'libraries').resolve(strict=True)==(ws/'qa-common/forge-server/libraries').resolve(strict=True)
assert (run/'server.properties').read_text()==properties
startup=gate()
with (run/'launch-reserved').open('x') as marker: marker.write(str(startup)+'\n')
print('R4_NATIVE_START',run,startup,flush=True)
java=ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
proc=subprocess.Popen([str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true',
 '-Driftalt271.native=true','-Driftalt271.menu='+str(a.mode=='menu').lower(),'-Driftalt271.expectFixed='+str(a.arm=='B').lower(),
 '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def pump():
 for line in proc.stdout:q.put(line)
 q.put(None)
threading.Thread(target=pump,daemon=True).start()
t0=time.monotonic(); stop=None; proof=[]; dimensions=set();eof=zero=False
with (run/'terminal.raw.log').open('x') as out:
 def stop_normally(reason):
  global stop
  if stop is not None:return
  stop=time.monotonic();out.write('QA> forceload query; save-all flush; stop '+reason+'\n');out.flush()
  if proc.poll() is None:
   try:proc.stdin.write('forceload query\nsave-all flush\nstop\n');proc.stdin.flush()
   except BrokenPipeError:pass
 while True:
  if stop is None and (memory()<1536*1024 or time.monotonic()-t0>320):
   stop_normally('shared safety or timeout')
  if stop is not None and time.monotonic()-stop>120:
   if proc.poll() is None:raise SystemExit(f"HOLD waiting normal save, slot not released PID {proc.pid}")
   break
  try: line=q.get(timeout=.5)
  except queue.Empty: continue
  if line is None:eof=True;break
  out.write(line);out.flush()
  if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zero=True
  if 'NATIVE_ALT271 ' in line:
   proof.append(line.strip());print(line,end='',flush=True)
   if 'STOP_NOW' in line:stop_normally('case ended')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line): dimensions.add(m[1])
rc=proc.wait(timeout=20)
assert H(donor/'level.dat')==before
assert manifest(donor)==source_bytes
receipt=dict(arm=a.arm,mode=a.mode,jar_sha=a.sha,observer_sha=H(probe),donor=str(donor),donor_level_sha=before,
 startup=startup,donor_unchanged=True,raw_sha=H(run/'terminal.raw.log'),experiments=proof,dimensions=sorted(dimensions),exit=rc,eof=eof,no_forceload=zero)
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
token='MENU_PASS' if a.mode=='menu' else ('A_REPRODUCED' if a.arm=='A' else 'B_PASS')
print(receipt)
raise SystemExit(0 if rc==0 and eof and zero and len(dimensions)==4 and any(token in l for l in proof) and not any(' HOLD ' in l for l in proof) else 2)
