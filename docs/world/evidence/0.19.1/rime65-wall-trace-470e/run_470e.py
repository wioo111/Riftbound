from pathlib import Path
import json
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-rime65-trace-observer.jar'
assert len(sys.argv)==3 and sys.argv[1] in ('A','B') and sys.argv[2]=='--root-approved'
arm=sys.argv[1]
fixed=str(arm=='B').lower()
run=here/('native-rime65-470e-'+arm)
baseline=shared/'qa-integrated-20261223/offline-46b0d0dc-full/riftstrata-0.19.1-candidate-complete.jar'
assert hashlib.sha256(baseline.read_bytes()).hexdigest()=='470e92b6d3022f26f5fa2434c75452a47016d095d2f8474b7505ac6e282c7be5'
candidate=here/'NEVER-SHIP-rime65-470e-overlay.jar'
pins=dict(line.split()[::-1] for line in (here/'outputs.sha256').read_text().splitlines())
for f in (observer,candidate):
 assert hashlib.sha256(f.read_bytes()).hexdigest()==pins[f.name]
from zipfile import ZipFile
with ZipFile(baseline) as a, ZipFile(candidate) as b:
 assert a.namelist()==b.namelist()
 assert [n for n in a.namelist() if a.read(n)!=b.read(n)]==['dev/riftstrata/Rimeblade.class']
jar=candidate if arm=='B' else baseline
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=4400000,'memory guard'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25728))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=2029\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25728\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Driftstrata.qa.rime.trace=true','-Driftstrata.qa.rime.trace.fixed='+fixed, '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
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
  if 'Done (' in x and not started:cmd('rime65qa');started=True
  if 'RIME65_' in x:print(x.strip(),flush=True)
  if 'RIME65_CASE ' in x:cases.append(x.split('RIME65_CASE ',1)[1].strip())
  if 'RIME65_END' in x and not stopped:
   passed='RIME65_END PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
required={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
ok=passed and eof and rc==0 and not forced and saves==required and len(cases)==2
receipt=dict(passed=ok,rc=rc,eof=eof,forced=forced,dimensions=sorted(saves),cases=cases,arm=arm,production_sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),observer_sha256=pins[observer.name])
(run/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n')
print('TERMINAL',receipt,flush=True)
sys.exit(0 if ok else 2)
