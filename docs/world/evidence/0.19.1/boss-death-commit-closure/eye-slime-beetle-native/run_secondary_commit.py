from pathlib import Path
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
jar=shared/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-secondary-observer.jar'
arm=sys.argv[1];assert arm in ('base','candidate')
selected=int(sys.argv[2]) if len(sys.argv)>2 else -1
assert -1<=selected<4
run=here/('native-secondary-'+arm+'-'+str(selected))
if arm!='base':jar=here/'NEVER-SHIP-secondary-candidate.jar'
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=2500*1024,'memory guard'
 assert not any(x.name.isdigit() and (x/'comm').is_file() and (x/'comm').read_text().strip()=='java' for x in Path('/proc').iterdir()),'other JVM is active'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25681))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(here.parent/'native-8'/'Route271',run/'Route271',ignore=shutil.ignore_patterns('session.lock'))
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=2029\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25681\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true', '-Driftstrata.bosscommit.case='+str(selected), '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def reader():
 for line in p.stdout:q.put(line)
 q.put(None)
threading.Thread(target=reader,daemon=True).start()
t=time.monotonic();started=stopped=passed=eof=False;saves=set()
def cmd(x):p.stdin.write(x+'\n');p.stdin.flush()
with (run/'terminal.raw.log').open('x') as f:
 while True:
  if (avail()<1536*1024 or time.monotonic()-t>550) and not stopped: cmd('stop');stopped=True
  if time.monotonic()-t>630 and p.poll() is None:p.terminate();break
  try:x=q.get(timeout=1)
  except queue.Empty:continue
  if x is None:eof=True;break
  f.write(x);f.flush()
  if 'Done (' in x and not started:cmd('bosscommitqa');started=True
  if 'BOSSCOMMIT_' in x:print(x.strip(),flush=True)
  if 'BOSSCOMMIT_END' in x and not stopped:
   passed='BOSSCOMMIT_END PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
print('TERMINAL',dict(passed=passed,rc=rc,eof=eof,dimensions=sorted(saves)),flush=True)
sys.exit(0 if passed and eof and rc==0 and len(saves)==4 else 2)
