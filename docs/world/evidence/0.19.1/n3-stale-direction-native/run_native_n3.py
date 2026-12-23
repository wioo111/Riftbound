"""Only an explicitly assigned slot may run a single private A or B process."""
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('sha');p.add_argument('arm',choices=['A','B'])
p.add_argument('--slot',choices=['root-assigned'],required=True);p.add_argument('--port',type=int,required=True)
a=p.parse_args(); d=Path(__file__).resolve().parent; ws=d.parents[2]
prepared=ws/'qa-route271-gui/alternate-recovery-candidate/native-fixture/run-native-A-R2'
persistence=json.loads((prepared/'receipt.json').read_text())
assert persistence['exit']==0 and persistence['eof'] and persistence['no_forceload'] and len(persistence['dimensions'])==4
donor=prepared/'Alternate271Synthetic'
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
jar=a.jar.resolve(strict=True); assert H(jar)==a.sha
probe=d/'NEVER-SHIP-271native-n3stale.jar'; assert probe.is_file()
before=H(donor/'level.dat')
run=d/('run-native-'+a.arm); assert not run.exists()
def memory(): return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
for _ in range(2):
 assert memory()>=3670016,'shared start gate';time.sleep(1)
with socket.socket() as t:t.bind(('127.0.0.1',a.port))
run.mkdir();(run/'mods').mkdir();(run/'config').mkdir()
shutil.copytree(donor,run/'N3Stale271Synthetic',ignore=shutil.ignore_patterns('session.lock'))
assert H(run/'N3Stale271Synthetic/level.dat')==before
for f in (jar,probe):shutil.copy2(f,run/'mods'/f.name)
(run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'eula.txt').write_text('eula=true\n')
(run/'config/fml.toml').write_text('versionCheck=false\n')
(run/'server.properties').write_text(f'level-name=N3Stale271Synthetic\nlevel-seed=2029\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\nmax-tick-time=180000\n')
assert memory()>=3670016,'post-copy memory gate'
java=ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
proc=subprocess.Popen([str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true',
 '-Driftstalen3.native=true','-Driftstalen3.expectFixed='+str(a.arm=='B').lower(),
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
   if proc.poll() is None:proc.terminate()
   break
  try: line=q.get(timeout=.5)
  except queue.Empty: continue
  if line is None:eof=True;break
  out.write(line);out.flush()
  if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zero=True
  if 'NATIVE_N3_STALE ' in line:
   proof.append(line.strip());print(line,end='',flush=True)
   if 'STOP_NOW' in line:stop_normally('case ended')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line): dimensions.add(m[1])
rc=proc.wait(timeout=20)
assert H(donor/'level.dat')==before
receipt=dict(arm=a.arm,jar_sha=a.sha,observer_sha=H(probe),donor=str(donor),donor_level_sha=before,
 experiments=proof,dimensions=sorted(dimensions),exit=rc,eof=eof,no_forceload=zero,scope='Actual server use of Worm Food and visible action-bar packet; natural anchors, temporary head obstruction, no-actor ladder support physics; no player account or graphics.')
(run/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
token='A_REPRODUCED' if a.arm=='A' else 'B_PASS'
raise SystemExit(0 if rc==0 and eof and zero and len(dimensions)==4 and any(token in l for l in proof) and not any(' HOLD ' in l for l in proof) else 2)
