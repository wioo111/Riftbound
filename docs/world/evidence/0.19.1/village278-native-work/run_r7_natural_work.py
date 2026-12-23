"""One assigned #278 offline Forge slot. Disclosed initial staging; actual villager Brain and POI untouched."""
from pathlib import Path
from hashlib import sha256
import argparse,queue,re,subprocess,threading,time,json,shutil,socket
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('sha');p.add_argument('--slot',choices=['root-assigned'],required=True)
p.add_argument('--port',type=int,default=25676);p.add_argument('--run',required=True,type=Path)
a=p.parse_args()
r=Path(__file__).resolve().parent
run=a.run.resolve();assert run.parent==r and not run.exists()
donor=r.parent/'qa-wildlife-20261223/runtime-20261222-154934/Wild275Synthetic'
obs=r/'r7-native-src/build/NEVER-SHIP-village278-r7-observer.jar'
H=lambda p:sha256(p.read_bytes()).hexdigest()
assert H(a.jar)==a.sha
for known,sha in {
 'level.dat':'559295a6289276501d47a7a05e41b014130853cb1b359b68593f00dda9c58736',
 'region/r.2.-4.mca':'a4ce7951d3e4525fe50423b2d139e4151023125c96f54a6e01f81b0774cd2e02',
 'entities/r.2.-4.mca':'0fa8a12ac0ba7fb3dece47062b0f062e64421e0b21fe4aece52b6fabf8e02849',
 'poi/r.2.-4.mca':'bb63f7030fb69c27e8d06e8ea74542caaac65e2873b93adb72382801e0db19ab',
}.items():
 assert H(donor/known)==sha, f'prechecked original member changed: {known}'
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
for _ in range(2):
 assert mem()>=3670016,'no start: 3.5 GiB gate'
 time.sleep(1)
with socket.socket() as sock:sock.bind(('127.0.0.1',a.port))
run.mkdir()
(run/'libraries').symlink_to(r.parent/'qa-common/forge-server/libraries',target_is_directory=True)
w=run/'Village278Synthetic';shutil.copytree(donor,w,ignore=shutil.ignore_patterns('session.lock'))
worldfiles={p.relative_to(w).as_posix():H(p) for p in w.rglob('*') if p.is_file()}
assert all(H(donor/k)==v for k,v in worldfiles.items())
assert not any((w/'playerdata'/f'27800000-0000-4000-8000-00000000000{i}.dat').exists() for i in (1,2))
(run/'mods').mkdir()
for f in [a.jar,obs]:shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text(f'level-name={w.name}\nlevel-seed=2029\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nenable-rcon=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
manifest=dict(source=str(donor),seed=2029,workshop_uuid='2516337d-3a79-4461-aece-be40dfcb5bd0',
    existing_job=[1297,71,-1826],stands=[[1310,68,-1824],[1298,71,-1829]],jar_sha=a.sha,sidecar_sha=H(obs),all_source_files_equal=worldfiles,
    disclosed_setup=['private PlayerList survival observer starting stands','enable native daylight cycle on copy (donor disabled it)','preset daytime 51000 and then dusk 60950 before blood night','exact ordinary trade input once, trade via vanilla MerchantMenu','bounded 4x3 chunk testing tickets before native player join, removed before stop','no block placement, change to merchant Brain, table, villager position, event state or profession'])
(run/'prelaunch.json').write_text(json.dumps(manifest,indent=2)+'\n')
assert mem()>=3670016,'no start, shared memory changed while staging'
java=r.parent/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
j=subprocess.Popen([str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
Q=queue.Queue()
def pump():
 for line in j.stdout:Q.put(line)
 Q.put(None)
threading.Thread(target=pump,daemon=True).start()
steps=[('forceload add 1280 -1856 1343 -1809','force loaded',100),
       ('gamerule doDaylightCycle true','doDaylightCycle is now set to: true',35),
       ('time set 51000','Set the time to 51000',35),
       ('village278readynight 1310 68 -1824','QA278_STANDS_READY',100),
       ('village278joinnight 1310 68 -1824','QA278_JOIN',35),
       ('village278nightbind 1310 68 -1824','QA278_NIGHT_RESIDENT',35),
       ('village278nightstation 1297 71 -1826','QA278_STATION_READY',230),
       ('time set 60950','Set the time to 60950',35),
       ('village278nightauto 1310 68 -1824','QA278_PASS nextday WORK paid',1600)]
saved=set();eof=False;failure=None;receipts=[];forced_zero=False;armed=False
logpath=run/'terminal.raw.log'
def write(line):
 log.write(line);log.flush()
def send(c):
 write('QA> '+c+'\n');j.stdin.write(c+'\n');j.stdin.flush()
def monitor(line):
 global forced_zero
 write(line)
 if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:forced_zero=True
 if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line):saved.add(m[1])
def wait(token,t):
 end=time.monotonic()+t
 while time.monotonic()<end:
  if mem()<1536*1024: raise RuntimeError('shared RAM below 1.5GiB: save and stop normally')
  try: l=Q.get(timeout=.5)
  except queue.Empty: continue
  if l is None: raise RuntimeError('unexpected EARLY EOF')
  monitor(l)
  if 'QA278_HOLD' in l:raise RuntimeError(l.strip())
  if 'QA278_NIGHT actual' in l:receipts.append(l.strip());print(l.strip(),flush=True)
  if 'QA278_NATIVE_ORDINARY_DEBIT' in l:receipts.append(l.strip())
  if token in l:return l.strip()
 raise TimeoutError(token)
with logpath.open('x') as log:
 try:
  wait('Done (',200)
  for c,token,limit in steps:
   send(c);v=wait(token,limit);receipts.append(v);print(v,flush=True)
 except BaseException as ex:
  failure=str(ex);print('R7 HOLD',failure,flush=True)
 finally:
  if j.poll() is None:
   for c in ('forceload remove all','forceload query','save-all flush','stop'):
    try:send(c)
    except BrokenPipeError:break
  end=time.monotonic()+130
  while time.monotonic()<end:
   try:l=Q.get(timeout=.5)
   except queue.Empty:continue
   if l is None:eof=True;break
   monitor(l)
  if not eof and j.poll() is None:j.terminate()
rc=j.wait(timeout=20)
result=dict(jar_sha=a.sha,sidecar_sha=H(obs),failure=failure,receipts=receipts,exit=rc,eof=eof,
            forced_zero=forced_zero,dimensions=sorted(saved),raw_sha256=H(logpath),prelaunch_sha256=H(run/'prelaunch.json'))
(run/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
print(json.dumps(result),flush=True)
raise SystemExit(0 if not failure and rc==0 and eof and forced_zero and len(saved)==4 else 2)
