from pathlib import Path
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
jar=shared/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'qa-runtime.jar'
arm=sys.argv[1];assert arm in ('base','candidate');run=here/('native-rooster276-'+arm)
if len(sys.argv)>2: jar=Path(sys.argv[2]).resolve()
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=3584*1024,'memory guard'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25703))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
(run/'mods').mkdir()
shutil.copy2(observer,run/'mods'/observer.name)
if arm=='candidate':
 import zipfile
 dest=run/'mods/PRIVATE-ROOSTER276-CANDIDATE.jar'
 target='dev/riftstrata/world/longnight/RoosterReturn.class'
 with zipfile.ZipFile(jar) as base,zipfile.ZipFile(here/'production-runtime.jar') as delta,zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as out:
  old=base.read(target);new=delta.read(target);assert old!=new
  for p in base.infolist():out.writestr(p,new if p.filename==target else base.read(p))
 print('OVERLAY_ONLY',target,hashlib.sha256(old).hexdigest(),hashlib.sha256(new).hexdigest(),hashlib.sha256(dest.read_bytes()).hexdigest(),flush=True)
else:shutil.copy2(jar,run/'mods'/jar.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=2029\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25703\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Driftstrata.rooster276.fixed='+str(arm=='candidate').lower(), '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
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
  if 'Done (' in x and not started:cmd('roosterqa');started=True
  if 'ROOSTERQA_' in x:print(x.strip(),flush=True)
  if ('ROOSTERQA_PASS' in x or 'ROOSTERQA_FAIL' in x) and not stopped:
   passed='ROOSTERQA_PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
print('TERMINAL',dict(passed=passed,rc=rc,eof=eof,dimensions=sorted(saves)),flush=True)
sys.exit(0 if passed and eof and rc==0 and len(saves)==4 else 2)
