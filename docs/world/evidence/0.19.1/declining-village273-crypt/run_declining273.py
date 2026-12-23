"""Only an explicitly assigned slot may run a single private A or B process."""
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('sha');p.add_argument('arm',choices=['A','B'])
p.add_argument('site',choices=['lost','cursed','declining'])
p.add_argument('--legacy',action='store_true')
p.add_argument('--slot',choices=['root-assigned'],required=True);p.add_argument('--port',type=int,required=True)
p.add_argument('--geometry',choices=['A','B','fresh'],required=True)
a=p.parse_args(); d=Path(__file__).resolve().parent; ws=d.parents[2]
A_SHA='12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b'
B_SHA='f77dca6f67d957d7c19041aa9b93053542ec7b6813b2ca32041a52e36b4425e9'
O_SHA=(d/'observer.sha256').read_text().strip()
FRESH_SHA='a06d2167a0e5d32b58b60d852203b5e89882f8a68079ed21abcbf486a5a28a2e'
assert a.arm=='B' and a.site=='declining' and not a.legacy and a.sha==(FRESH_SHA if a.geometry=='fresh' else B_SHA)
cases={
 'lost':(2029,'close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic'),
 'cursed':(12001,'qa-ambience279-rebase/runs/20261223-061842-668086-fixed/Ambience279Synthetic'),
 'declining':(735,'qa-nightgate/run/NightGateSynthetic'),
}
seed,source=cases[a.site]
donor=ws/source
if a.legacy:
 assert a.arm=='B' and a.site!='lost'
 prior=d/f'run-12042-{a.site}-A'
 r=json.loads((prior/'receipt.json').read_text())
 assert r['jar_sha']==A_SHA and r['observer_sha']==O_SHA and r['exit']==0 and r['eof'] and r['no_forceload'] and len(r['dimensions'])==4
 assert any('A_FALSE_VARIANT_SOLD' in line for line in r['experiments'])
 donor=prior/'LostChart271Synthetic'
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
jar=a.jar.resolve(strict=True); assert H(jar)==a.sha
probe=d/'NEVER-SHIP-LostChart271.jar'; assert H(probe)==O_SHA
before=H(donor/'level.dat'); assert before=='767fad8c62a57accb80d27731d40604769a778cc3f8d0b4e79a1f67814d81740'
def disk_manifest(world):
 return {f.relative_to(world).as_posix():H(f) for f in sorted(world.rglob('*')) if f.is_file() and f.name!='session.lock'}
source_bytes=disk_manifest(donor)
run=d/('run-crypt273-'+a.geometry); assert not run.exists()
def memory(): return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=memory();time.sleep(2);second=memory()
 assert min(first,second)>=4400000,('shared 4,400,000 KiB start gate',first,second)
 return [first,second]
gate()
with socket.socket() as t:t.bind(('127.0.0.1',a.port))
run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
if a.geometry!='fresh':
 shutil.copytree(donor,run/'LostChart271Synthetic',ignore=shutil.ignore_patterns('session.lock'))
 assert disk_manifest(run/'LostChart271Synthetic')==source_bytes
else: assert not (run/'LostChart271Synthetic').exists()
(run/'input.json').write_text(json.dumps({'geometry':a.geometry,'source':None if a.geometry=='fresh' else str(donor),'sha_files':{} if a.geometry=='fresh' else source_bytes},indent=2)+'\n')
for f in (jar,probe):shutil.copy2(f,run/'mods'/f.name)
(run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'eula.txt').write_text('eula=true\n')
(run/'config/fml.toml').write_text('versionCheck=false\n')
(run/'server.properties').write_text(f'level-name=LostChart271Synthetic\nlevel-seed={seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\nmax-tick-time=180000\n')
startup=gate(); print('LOST_CHART271_LAUNCH',run,startup,flush=True)
java=ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
proc=subprocess.Popen([str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true',
 '-Ddeclining273.geometry='+a.geometry,'-Ddeclining273.combine=true','-Dlostchart271.activate=true','-Dlostchart271.candidate='+str(a.arm=='B').lower(),'-Dlostchart271.site='+a.site,'-Dlostchart271.legacy='+str(a.legacy).lower(),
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
  if stop is None and (run/'request-stop').exists():stop_normally('requested normal stop')
  if stop is None and (memory()<1536*1024 or time.monotonic()-t0>420):
   stop_normally('shared safety or timeout')
  if stop is not None and time.monotonic()-stop>120:
   if proc.poll() is None:raise SystemExit(f'HOLD normal save still running PID {proc.pid}; slot not released')
   break
  try: line=q.get(timeout=.5)
  except queue.Empty: continue
  if line is None:eof=True;break
  out.write(line);out.flush()
  if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zero=True
  if 'LOST_CHART271 ' in line:
   proof.append(line.strip());print(line,end='',flush=True)
   if 'STOP_NOW' in line:stop_normally('case ended')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line): dimensions.add(m[1])
rc=proc.wait(timeout=20)
assert disk_manifest(donor)==source_bytes
receipt=dict(geometry=a.geometry,arm=a.arm,site=a.site,legacy=a.legacy,jar_sha=a.sha,observer_sha=H(probe),donor=str(donor),donor_level_sha=before,
 startup_KiB=startup,donor_manifest_sha=H(run/'input.json'),terminal_raw_sha=H(run/'terminal.raw.log'),experiments=proof,dimensions=sorted(dimensions),exit=rc,eof=eof,no_forceload=zero,scope='Seed735 declining-only native merchant and collision route, bounded controlled clock and original residents; one initial staging; no GUI.')
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
tokens=('B_TRUE_NEGATIVE','DECLINING273_CRYPT_REAL','DECLINING273_MAIN_ROUNDTRIP','DECLINING273_RESIDENTS phase=2','DECLINING273_RESIDENTS phase=3','DECLINING273_RESIDENTS phase=4','DECLINING273_PASS')
if a.geometry=='A':tokens=('B_TRUE_NEGATIVE','DECLINING273_GEOMETRY arm=A','DECLINING273_A_LIP_REPRO')
if a.geometry=='B':tokens+=('DECLINING273_B_CONTROLLED_ONE_BLOCK',)
if a.geometry=='fresh':tokens+=('DECLINING273_GEOMETRY arm=fresh',)
raise SystemExit(0 if rc==0 and eof and zero and len(dimensions)==4 and all(any(x in l for l in proof) for x in tokens) and not any(' HOLD ' in l for l in proof) else 2)
