from pathlib import Path
import json
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-skyarc-observer.jar'
assert len(sys.argv)==3 and sys.argv[1] in ('A','B','C') and sys.argv[2] in ('--check','--root-approved')
arm=sys.argv[1]
fixed=str(arm!='A').lower()
run=here/('native-skyarc-7f-'+arm)
baseline=shared/'qa-integrated-20261223/offline-f9425a10-full/riftstrata-0.19.1-candidate-complete.jar'
assert hashlib.sha256(baseline.read_bytes()).hexdigest()=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
candidate=here/'NEVER-SHIP-skyarc-7f-overlay.jar'
donor=Path('/tmp/rift271-boss-worker/active64-470e/native-active64-sky-cold-470e/Route271')
from read_entity import nbt
import gzip
def world_manifest():
 return {str(p.relative_to(donor)):hashlib.sha256(p.read_bytes()).hexdigest() for p in donor.rglob('*') if p.is_file() and p.name!='session.lock'}
def signature(d):return hashlib.sha256(repr(sorted(d.items())).encode()).hexdigest()
original=world_manifest()
assert signature(original)==(here/'donor.sha256').read_text().strip()
assert hashlib.sha256((baseline.parent/'mapped.jar').read_bytes()).hexdigest()=='bab2aaec6fd3f3434bc05f0a57fd5615a48b1e1b80dcb3be746fe46a5f585322'
for rel in ('data/chunks.dat','dimensions/riftstrata/far_rift/data/chunks.dat'):
 assert nbt(gzip.decompress((donor/rel).read_bytes()))['data']['Forced']==[]
assert nbt(gzip.decompress((donor/'level.dat').read_bytes()))['Data']['Time']==5300
scheduler=nbt(gzip.decompress((donor/'dimensions/riftstrata/far_rift/data/sky_whale.dat').read_bytes()))['data']
assert scheduler['Next']==6499 and 'Active' not in scheduler and 'Owner' not in scheduler
if sys.argv[2]=='--check':
 print('CHECK: real seed735 donor unchanged, zero forced, natural remaining 1199 ticks',len(original),signature(original))
 sys.exit(0)
pins=dict(line.split()[::-1] for line in (here/'outputs.sha256').read_text().splitlines())
for f in (observer,candidate):
 assert hashlib.sha256(f.read_bytes()).hexdigest()==pins[f.name]
from zipfile import ZipFile
with ZipFile(baseline) as a, ZipFile(candidate) as b:
 assert a.namelist()==b.namelist()
 assert [n for n in a.namelist() if a.read(n)!=b.read(n)]==['dev/riftstrata/boss/skywhale/SkyWhale.class']
jar=candidate if arm!='A' else baseline
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=4400000,'memory guard'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25744))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(donor,run/'Route271',ignore=shutil.ignore_patterns('session.lock'))
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=735\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25744\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Driftstrata.qa.skyarc=true','-Driftstrata.sky64.arc.patched='+fixed,'-Driftstrata.sky64.arc.single='+str(arm=='C').lower(), '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def reader():
 for line in p.stdout:q.put(line)
 q.put(None)
threading.Thread(target=reader,daemon=True).start()
t=time.monotonic();started=stopped=passed=eof=forced=False;saves=set();cases=[]
def cmd(x):p.stdin.write(x+'\n');p.stdin.flush()
with (run/'terminal.raw.log').open('x') as f:
 while True:
  if (avail()<1536*1024 or time.monotonic()-t>420) and not stopped: cmd('stop');stopped=True
  if time.monotonic()-t>550 and p.poll() is None:forced=True;p.terminate();break
  try:x=q.get(timeout=1)
  except queue.Empty:continue
  if x is None:eof=True;break
  f.write(x);f.flush()
  if 'Done (' in x and not started:cmd('skyarcqa');started=True
  if 'SKYARC_' in x:print(x.strip(),flush=True)
  if 'SKYARC_END PASS ' in x:cases.append(x.split('SKYARC_END PASS ',1)[1].strip())
  if 'SKYARC_END' in x and not stopped:
   passed='SKYARC_END PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
required={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
ok=passed and eof and rc==0 and not forced and saves==required and len(cases)==1 and signature(world_manifest())==signature(original)
receipt=dict(passed=ok,rc=rc,eof=eof,forced=forced,dimensions=sorted(saves),cases=cases,arm=arm,donor_sha256=signature(original),production_sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),observer_sha256=pins[observer.name])
(run/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n')
print('TERMINAL',receipt,flush=True)
sys.exit(0 if ok else 2)
