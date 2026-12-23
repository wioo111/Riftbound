from pathlib import Path
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
jar=shared/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-active64-observer.jar'
run=here/('native-active64-'+sys.argv[1]); kind=sys.argv[3]; mode=sys.argv[4]; donor=Path(sys.argv[5]).resolve(strict=True); uid=sys.argv[6]; actor=sys.argv[7]; seed=735 if kind=='sky' else 2029; mat_init=sys.argv[8] if len(sys.argv)>8 else '0'; warm_phase=sys.argv[9] if len(sys.argv)>9 else '2'; assert kind in ('sky','court','mat') and mode in ('warm','cold')
if len(sys.argv)>2: jar=Path(sys.argv[2]).resolve()
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=4400000,'memory guard'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25725))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(donor,run/'Route271',ignore=shutil.ignore_patterns('session.lock'))
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text(f'level-seed={seed}\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25725\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true',f'-Driftstrata.active64.kind={kind}',f'-Driftstrata.active64.mode={mode}',f'-Driftstrata.active64.uuid={uid}',f'-Driftstrata.active64.actor={actor}',f'-Driftstrata.active64.matInitial={mat_init}',f'-Driftstrata.active64.warmPhase={warm_phase}', '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def reader():
 for line in p.stdout:q.put(line)
 q.put(None)
threading.Thread(target=reader,daemon=True).start()
t=time.monotonic();started=stopped=passed=eof=forced=False;saves=set()
def cmd(x):p.stdin.write(x+'\n');p.stdin.flush()
with (run/'terminal.raw.log').open('x') as f:
 while True:
  if (avail()<1536*1024 or time.monotonic()-t>550) and not stopped: cmd('stop');stopped=True
  if time.monotonic()-t>630 and p.poll() is None:forced=True;p.terminate();break
  try:x=q.get(timeout=1)
  except queue.Empty:continue
  if x is None:eof=True;break
  f.write(x);f.flush()
  if 'Done (' in x and not started:cmd('active64qa');started=True
  if 'ACTIVE64_' in x:print(x.strip(),flush=True)
  if 'ACTIVE64_END' in x and not stopped:
   passed='ACTIVE64_END PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
valid_dims=saves=={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
import json
(run/'terminal.json').write_text(json.dumps(dict(passed=passed and eof and rc==0 and not forced and valid_dims,rc=rc,eof=eof,forced=forced,dimensions=sorted(saves),boss=uid,actor=actor,production_sha256=hashlib.sha256(jar.read_bytes()).hexdigest(),observer_sha256=hashlib.sha256(observer.read_bytes()).hexdigest()),indent=2)+'\n')
print('TERMINAL',dict(passed=passed,rc=rc,eof=eof,dimensions=sorted(saves)),flush=True)
sys.exit(0 if passed and eof and rc==0 and not forced and valid_dims else 2)
