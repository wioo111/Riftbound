from pathlib import Path
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path('/tmp/rift271-boss-worker').resolve(strict=True)
shared=Path('/workspace/scratch/8b668d397669')
if len(sys.argv)!=4:
    sys.exit('usage: python r17_run.py JAR EXPECTED_SHA256 NEW_SCRATCH_DIR')
jar=Path(sys.argv[1]).resolve(strict=True)
production_sha=hashlib.sha256(jar.read_bytes()).hexdigest()
assert production_sha==sys.argv[2], (production_sha,sys.argv[2])
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-route271-r17.jar'
run=Path(sys.argv[3]).resolve()
assert run.parent==Path(__file__).resolve().parent and run.name.startswith('R17-run-') and not run.exists()
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert observer.is_file()
assert (here/'native-15/Route271/level.dat').is_file()
for _ in range(2):
 assert avail()>=3584*1024,'need at least 3.5 GiB MemAvailable at start'
 time.sleep(1)
port=25675
with socket.socket() as s:s.bind(('127.0.0.1',port))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(here/'native-15'/'Route271',run/'Route271',ignore=shutil.ignore_patterns('session.lock'))
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=12001\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25675\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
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
  if 'Done (' in x and not started:cmd('route271qa');started=True
  if 'ROUTE271_' in x:print(x.strip(),flush=True)
  if 'ROUTE271_END' in x and not stopped:
   passed='ROUTE271_END PASS forced=0' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
print('TERMINAL',dict(passed=passed,rc=rc,eof=eof,dimensions=sorted(saves)),flush=True)
sys.exit(0 if passed and eof and rc==0 and len(saves)==4 else 2)
