"""One private native dedicated process. Controlled test tickets only; no placement or player mutation."""
from pathlib import Path
import argparse,subprocess,hashlib,sys,queue,threading,time,shutil,re,socket,json
p=argparse.ArgumentParser()
p.add_argument('target',choices=['ice_temple','crimson_nest','wild_badlands_settlement','expansion_mine','ancient_waystation','far_rift_ring','lost_village'])
p.add_argument('jar',type=Path);p.add_argument('sha');p.add_argument('output',type=Path)
p.add_argument('--port',type=int,default=25676)
p.add_argument('--spec',type=Path,help='Exact prechecked donor and origin JSON; no data changes in source world')
a=p.parse_args()
here=Path(__file__).resolve().parent;shared=here.parent
run=a.output.resolve();assert run.parent==here and not run.exists()
jar=a.jar.resolve(strict=True)
digest=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert digest(jar)==a.sha
observer=here/'lost-bell-r2-native-src/build/NEVER-SHIP-lost-bell-observer.jar'
if a.spec:
 record=json.loads(a.spec.read_text());assert record['target']==a.target
 donor=Path(record['donor']).resolve(strict=True);seed=record['seed'];x,y,z=record['origin']
 if record.get('level_sha256'):
  assert digest(donor/'level.dat')==record['level_sha256'], 'Donor now differs from audited recipe'
elif a.target=='ice_temple':
 donor=shared/'close-crafts/brush/run-ice-archaeology-records--50119/CloseBrushSynthetic'
 seed,x,y,z=-50119,5435,99,3649
elif a.target=='crimson_nest':
 # Prefer the existing FULL StructureStart over a partially generated sample.
 records=[json.loads(line) for line in (here/'crimson-donor-start.jsonl').read_text().splitlines()]
 record=next((row for row in records if row['status']=='minecraft:full'),records[0])
 donor=Path(record['save']);seed=record['seed'];x,y,z=record['chunk'][0]*16+8,100,record['chunk'][1]*16+8
else:
 p.error('a prechecked --spec is required for this target')
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=3584*1024,'not enough shared memory to start'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',a.port))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(donor,run/'Route271',ignore=shutil.ignore_patterns('session.lock'))
(run/'mods').mkdir()
assert a.target=='lost_village' and a.spec
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text(f'level-seed={seed}\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
result=dict(jar_sha=a.sha,observer_sha=digest(observer),donor=str(donor),seed=seed,target=a.target,origin=[x,y,z],donor_level_sha256=digest(donor/'level.dat'),probe_results=[],retickets=0)
proc=subprocess.Popen([java,'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def read():
 for line in proc.stdout:q.put(line)
 q.put(None)
threading.Thread(target=read,daemon=True).start()
t0=time.monotonic();stage=0;stopped=False;probe_t=0;attempts=0;saved=set();eof=False
with (run/'terminal.raw.log').open('x') as log:
 def cmd(c):
  log.write(f'QA> {c}\n');log.flush()
  proc.stdin.write(c+'\n');proc.stdin.flush()
 def cleanup(reason):
  global stopped
  if stopped:return
  result['stop_reason']=reason
  cmd('forceload remove all');cmd('forceload query');cmd('save-all flush');cmd('stop')
  stopped=True
 while True:
  t=time.monotonic()
  if not stopped and (avail()<1536*1024 or t-t0>590):cleanup('RAM or timeout')
  if t-t0>670 and proc.poll() is None:proc.terminate();break
  if stage==1 and t>=probe_t and not stopped:
   attempts+=1;cmd('riftlostbellqa');stage=2
  try:l=q.get(timeout=.5)
  except queue.Empty:continue
  if l is None:eof=True;break
  log.write(l);log.flush()
  if 'Done (' in l and stage==0 and not stopped:
   # A lit, hard-bounded natural load around the candidate. The observer itself performs only reads/queries.
   cmd(f'forceload add {x-32} {z-32} {x+32} {z+32}')
   stage=1;probe_t=time.monotonic()+12
  if 'LOST_BELL278_JOIN ' in l or 'LOST_BELL278_READY ' in l or 'LOST_BELL278_PULSED ' in l:
   print(l.rstrip(),flush=True); result['probe_results'].append(l.rstrip())
  if ('LOST_BELL278_NATIVE_PASS' in l or 'LOST_BELL278_NATIVE_HOLD' in l) and stage==2:
   print(l.rstrip(),flush=True);result['lost_bell']=l.rstrip();cleanup('empty village bell phase finished')
  if 'No force loaded chunks' in l or 'No chunks are force loaded' in l:result['forced_zero_readback']=True
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l):saved.add(m[1])
rc=proc.wait(timeout=20)
result.update(exit=rc,eof=eof,dimensions=sorted(saved))
(run/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
print(result,flush=True)
sys.exit(0 if rc==0 and eof and len(saved)==4 and result['probe_results'] and result.get('forced_zero_readback') and 'LOST_BELL278_NATIVE_PASS' in result.get('lost_bell','') and any('LOST_BELL278_READY actualEntityTick=true' in line for line in result['probe_results']) else 2)
