#!/usr/bin/env python3
"""Private offline server owner; accepts a verified staging dir and compiled sidecar. Explicit slot only."""
from pathlib import Path
from hashlib import sha256
import argparse,os,queue,re,subprocess,threading,time,json
P=argparse.ArgumentParser()
for key in ('slot','run','java','production-sha','observer-sha','donor-level-sha','steps'):P.add_argument('--'+key,required=True)
a=P.parse_args()
assert a.slot=='root-exclusive'; run=Path(a.run).resolve(); w=run/'Village278Synthetic'; props=dict(line.split('=',1) for line in (run/'server.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
assert props['server-ip']=='127.0.0.1' and props['online-mode']=='true' and props['level-name']==w.name and props.get('enable-rcon','false')=='false'
H=lambda p:sha256(p.read_bytes()).hexdigest()
assert H(w/'level.dat')==a.donor_level_sha
assert sorted(H(p) for p in (run/'mods').glob('*.jar'))==sorted((a.production_sha,a.observer_sha))
assert all(not (w/'playerdata'/f'27800000-0000-4000-8000-00000000000{x}.dat').exists() for x in (1,2))
files={p.relative_to(w).as_posix():H(p) for p in (w/'entities').glob('*.mca')}
plan=json.loads(Path(a.steps).read_bytes())
assert all(x['command'].startswith('village278') or x['command'] in ('effect give QA278A minecraft:bad_omen 30 0 true','summon riftstrata:wraith 1320.5 69 -1828.5','time set 60950','time query daytime') for x in plan)
log=(run/'village278-native.log').open('x',encoding='utf-8')
assert int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))>=3670016, '3.5GiB available required'
p=subprocess.Popen([a.java,'-Xmx1280m','-XX:ActiveProcessorCount=2','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run, text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
q=queue.Queue()
def pump():
 for line in p.stdout:log.write(line);log.flush();q.put(line)
 q.put(None)
reader=threading.Thread(target=pump);reader.start()
def send(c):p.stdin.write(c+'\n');p.stdin.flush()
def wait(pattern,t):
 deadline=time.monotonic()+t
 while time.monotonic()<deadline:
  try:line=q.get(timeout=min(.5,max(.01,deadline-time.monotonic())))
  except queue.Empty:continue
  if line is None:raise RuntimeError('early EOF')
  if 'QA278_HOLD' in line:raise RuntimeError(line.strip())
  if pattern in line:return line.strip()
 raise TimeoutError(pattern)
receipts=[]; failure=None
try:
 wait('Done (',180)
 send('forceload add 1280 -1872 1343 -1825')
 receipts.append(wait('force loaded',120))
 assert plan[0]['command'].startswith('village278ready') and plan[0]['expect']=='QA278_STANDS_READY'
 for step in plan:
  time.sleep(step.get('delay',0));send(step['command']);receipts.append(wait(step['expect'],step.get('timeout',20)))
except Exception as e:failure=str(e)
finally:
 if p.poll() is None:
  send('forceload remove 1280 -1872 1343 -1825')
  send('save-all flush');send('stop');p.wait(timeout=90)
 reader.join(timeout=3);log.close()
txt=(run/'village278-native.log').read_text()
dims=set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",txt))
terminal=dict(exit=p.returncode,reader_finished=not reader.is_alive(),failure=failure,receipts=receipts,dimensions=sorted(dims),log_sha=H(run/'village278-native.log'),pre_entity_members=files)
print(json.dumps(terminal))
if failure or p.returncode or len(dims)!=4 or reader.is_alive():raise SystemExit(2)
