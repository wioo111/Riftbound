"""Single slot controlled native A/B. Must run sequentially, after root approval."""
from pathlib import Path
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from zipfile import ZipFile
p=argparse.ArgumentParser()
p.add_argument('arm',choices=('A','B'))
p.add_argument('--slot',required=True,choices=('root-alone-3670016',))
p.add_argument('--port',required=True,type=int)
p.add_argument('--b-jar',type=Path)
p.add_argument('--b-sha')
a=p.parse_args()
d=Path(__file__).resolve().parent
ws=Path('/workspace/scratch/8b668d397669')
base=Path('/tmp/rift-watchtower-final-build/PRIVATE-IMMERSION-b7952dce-complete.jar')
base_sha='bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8'
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
assert H(base)==base_sha
if a.arm=='B':
 assert a.b_jar is not None and a.b_sha, 'exact fixed package and SHA required'
 jar=a.b_jar.resolve(strict=True); sha=a.b_sha; assert H(jar)==sha
 with ZipFile(base) as x,ZipFile(jar) as y:
  xf={i.filename for i in x.infolist()};yf={i.filename for i in y.infolist()}
  assert xf==yf and not x.testzip() and not y.testzip()
  diff=sorted(k for k in xf if x.read(k)!=y.read(k))
  assert diff==['dev/riftstrata/world/wayfinding/Wayfinding$1.class','dev/riftstrata/world/wayfinding/Wayfinding.class'],diff
  # The complete clean javac added four source lines; the generated switch
  # companion has identical javap -c -p output and only a shifted LineNumberTable.
  assert (d/'old-switch-javap.txt').read_bytes()==(d/'new-switch-javap.txt').read_bytes()
else:jar=base;sha=base_sha;diff=[]
r=json.loads((d/'build/receipt.json').read_text()); assert r['baseline']==base_sha
probe=d/'build/observer-srg.jar';assert H(probe)==r['observer'] and H(d/'Coalesce271Probe.java')==r['source']
donor=ws/'qa-farrift68-native/variants-r1/FarRift68Synthetic'
receipt=json.loads((donor.parent/'receipt.json').read_text())
assert receipt['exit']==0 and receipt['seed']==12001 and receipt['far_rift_forced']==[]
site=receipt['observed']['collapsed_palace']['site']; assert site['chunk']==[69,111] and site['root']==[1112,73,1784]
manifest=lambda w:{f.relative_to(w).as_posix():H(f) for f in sorted(w.rglob('*')) if f.is_file() and f.name!='session.lock'}
pin=json.loads((d/'donor-manifest.json').read_text())
assert len(pin)==43 and manifest(donor)==pin
assert sum(f.stat().st_size for f in donor.rglob('*') if f.is_file() and f.name!='session.lock')==24726258
def available():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=available();time.sleep(2);second=available()
 assert min(first,second)>=3670016,('sole JVM startup gate',first,second)
 return first,second
gate()
if a.arm=='B':
 prev=json.loads((d/'run-A/receipt.json').read_text())
 assert prev['exit']==0 and prev['eof'] and prev['four_dimensions'] and prev['no_forceload'] and prev['passed_expected_arm']
run=d/f'run-{a.arm}'
raw=run/'terminal.raw.log'
assert not raw.exists() and not (run/'launch-reserved').exists()
with socket.socket() as s:s.bind(('127.0.0.1',a.port))
properties=f'level-name=Coalesce271Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=180000\n'
world=run/'Coalesce271Synthetic'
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
 '-Djava.awt.headless=true','-Drift271.native=true','-Drift271.expectFixed='+str(a.arm=='B').lower(),
 '-Drift271.seed=12001','-Drift271.target=riftstrata:far_rift_palace','-Drift271.rootX=69','-Drift271.rootZ=111',
 '-Drift271.playerX=1118','-Drift271.playerY=75','-Drift271.playerZ=1792',
 '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('NATIVE_COALESCE START',run,startup,flush=True)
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
  if stop is None and (available()<1536*1024 or time.monotonic()-start>360 or shutil.disk_usage(d).free<100*1024**2 or shutil.disk_usage(ws).free<100*1024**2):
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
  if 'NATIVE_COALESCE271 ' in line:
   proof.append(line.strip());print(line,end='',flush=True)
   if 'STOP_NOW' in line:stop_normally('case ended')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line):dims.add(m[1])
rc=proc.wait(timeout=20)
assert manifest(donor)==pin
expected='A_REPRODUCED' if a.arm=='A' else 'B_PASS'
passed=any(expected in l for l in proof) and any('REAL_FULL' in l for l in proof) and any('ADMISSION' in l for l in proof) and not any(' HOLD ' in l for l in proof)
result=dict(arm=a.arm,package=sha,baseline=base_sha,byte_changes=diff,observer=H(probe),
   donor=str(donor),donor_unchanged=True,donor_manifest=H(d/'donor-manifest.json'),
   startup=startup,raw=H(raw),proof=proof,dimensions=sorted(dims),four_dimensions=len(dims)==4,
   exit=rc,eof=eof,no_forceload=zero,passed_expected_arm=passed)
(run/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps(result,indent=2))
raise SystemExit(0 if rc==0 and eof and zero and len(dims)==4 and passed else 2)
