"""Only an explicitly assigned slot may run a single private A or B process."""
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('sha');p.add_argument('arm',choices=['A','B'])
p.add_argument('site',choices=['lost','cursed','declining'])
p.add_argument('--legacy',action='store_true')
p.add_argument('--slot',choices=['root-assigned'],required=True);p.add_argument('--port',type=int,required=True)
a=p.parse_args(); d=Path(__file__).resolve().parent; ws=d.parents[2]
A_SHA='12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b'
B_SHA='b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0'
O_SHA=(d/'observer.sha256').read_text().strip()
assert a.sha==(A_SHA if a.arm=='A' else B_SHA) and a.site=='declining' and not a.legacy
prior=json.loads((d.parent/'declining273-native-cartographer-v4/run-native-declining-A/receipt.json').read_text());assert prior['terminal_raw_sha']=='16ebad6c77e1ee2403cb84c668ef29b6f1565d36b48783d6e4ed3df15750d568' and prior['exit']==0 and prior['eof'] and len(prior['dimensions'])==4 and sum('REAL_NOVICE_TRADE' in l for l in prior['experiments'])==4
cases={
 'lost':(2029,'close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic'),
 'cursed':(12001,'qa-ambience279-rebase/runs/20261223-061842-668086-fixed/Ambience279Synthetic'),
 'declining':(735,'qa-nightgate/run/NightGateSynthetic'),
}
seed,source=cases[a.site]
donor=d.parent/'declining273-native-cartographer-v4/run-native-declining-A/LostChart271Synthetic'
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
before=H(donor/'level.dat')
def disk_manifest(world):
 return {f.relative_to(world).as_posix():H(f) for f in sorted(world.rglob('*')) if f.is_file() and f.name!='session.lock'}
source_bytes=disk_manifest(donor)
assert H(d/'donor-manifest.json')=='cf5f310dffe67cd7a30ba13163520a11afcfcfe2b59ee839f9da84226e6758ec' and source_bytes==json.loads((d/'donor-manifest.json').read_text())
run=d/('run-native-'+a.site+'-'+a.arm+('-legacy' if a.legacy else '')); assert not run.exists()
def memory(): return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=memory();time.sleep(2);second=memory()
 assert min(first,second)>=3670016,('shared 3,670,016 KiB start gate',first,second)
 return [first,second]
gate()
with socket.socket() as t:t.bind(('127.0.0.1',a.port))
run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
shutil.copytree(donor,run/'LostChart271Synthetic',ignore=shutil.ignore_patterns('session.lock'))
assert disk_manifest(run/'LostChart271Synthetic')==source_bytes
(run/'input.json').write_text(json.dumps({'source':str(donor),'sha_files':source_bytes},indent=2)+'\n')
for f in (jar,probe):shutil.copy2(f,run/'mods'/f.name)
(run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'eula.txt').write_text('eula=true\n')
(run/'config/fml.toml').write_text('versionCheck=false\n')
(run/'server.properties').write_text(f'level-name=LostChart271Synthetic\nlevel-seed={seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\nmax-tick-time=180000\n')
startup=gate(); print('LOST_CHART271_LAUNCH',run,startup,flush=True)
java=ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
proc=subprocess.Popen([str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true',
 '-Dlostchart271.activate=true','-Dlostchart271.candidate='+str(a.arm=='B').lower(),'-Dlostchart271.site='+a.site,'-Dlostchart271.legacy='+str(a.legacy).lower(),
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
receipt=dict(arm=a.arm,site=a.site,legacy=a.legacy,jar_sha=a.sha,observer_sha=H(probe),donor=str(donor),donor_level_sha=before,
 startup_KiB=startup,donor_manifest_sha=H(run/'input.json'),terminal_raw_sha=H(run/'terminal.raw.log'),experiments=proof,dimensions=sorted(dimensions),exit=rc,eof=eof,no_forceload=zero,scope='Original natural declining-village cartographer, real native tier-up by paper trades and original menu, actual cold-resumed four prior trades and remaining original stock, untouched original source; no GUI.')
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
token='POSITIVE_LOST' if a.site=='lost' else 'A_FALSE_VARIANT_SOLD' if a.arm=='A' else 'B_TRUE_NEGATIVE'
raise SystemExit(0 if rc==0 and eof and zero and len(dimensions)==4 and any(token in l for l in proof) and any('NATIVE_APPRENTICE' in l and 'actualTrades=' in l for l in proof) and any('REAL_NOVICE_TRADE' in l for l in proof) and not any(' HOLD ' in l for l in proof) else 2)
