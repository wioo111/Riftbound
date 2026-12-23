from pathlib import Path
import shutil, subprocess, sys, time, threading, re, json, hashlib
d=Path('/tmp/rift-seep-native-61223')
s=Path('/workspace/scratch/8b668d397669/qa-common')
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert mem()>=3670016,'startup RAM <3.5GiB'
arm=sys.argv[1]; seed,x0,z0,x1,z1=map(int,sys.argv[2:])
assert arm in ('A','B') and 0<=x1-x0<6 and 0<=z1-z0<6
assert arm=='B' and seed==-50119
source=d/'B--50119--64--138-pred-index-v6'/'FreshSeepQA'
assert source.is_dir()
case=d/f'{arm}-{seed}-{x0}-{z0}-swim2'
case.mkdir(); (case/'mods').mkdir(); (case/'mods'/'Riftstrata-PRIVATE-QA.jar').symlink_to(d/'B-swim2-NEVER-SHIP.jar')
shutil.copytree(source,case/'FreshSeepQA',ignore=shutil.ignore_patterns('session.lock'))
(case/'libraries').symlink_to(s/'forge-server/libraries')
(case/'eula.txt').write_text('eula=true\n')
(case/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port=26643\nlevel-seed={seed}\nlevel-name=FreshSeepQA\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nenable-query=false\n')
(case/'config').mkdir(); (case/'config'/'fml.toml').write_text('versionCheck = false\n')
j=next((s/'jdk').glob('*/bin/java'))
events=[]; hits=[]; raw=case/'server.raw.log'; ticketed=False; closed=False; failure=None
with raw.open('w',buffering=1) as f:
 p=subprocess.Popen([str(j),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','-Dqa.seep.swim=true',f'-Dqa.seep.rect={x0},{z0},{x1},{z1}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
 def read():
  for l in p.stdout:
   f.write(l);events.append(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def wait(f,limit):
  end=time.monotonic()+limit
  while time.monotonic()<end and p.poll() is None:
   if mem()<1572864:raise RuntimeError('RAM <1.5GiB; safe STOP')
   a=f()
   if a:return a
   time.sleep(.5)
  raise RuntimeError('timeout or exit '+str(p.poll()))
 def grep(q):return next((l for l in events if re.search(q,l)),None)
 def send(c):
  f.write('QA> '+c+'\n');p.stdin.write(c+'\n');p.stdin.flush()
 bounds=f'{16*x0} {16*z0} {16*x1+15} {16*z1+15}'
 wanted={(x,z) for x in range(x0,x1+1) for z in range(z0,z1+1)}
 scan=re.compile(r'QA_SEEP_SCANNED seed=(-?\d+) chunk=(-?\d+),(-?\d+) hits=\d+ freshEvent=(true|false)')
 def scans():return {(int(m[2]),int(m[3])) for l in events if (m:=scan.search(l)) and int(m[1])==seed and m[4]=='true'}
 try:
  wait(lambda:grep(r'Done \(.+\)! For help'),420)
  send('forceload add '+bounds);ticketed=True
  result=wait(lambda:grep(r'QA_SEEP_SWIM_(PASS|HOLD)'),110)
  assert 'QA_SEEP_SWIM_PASS' in result,result
  send('forceload remove '+bounds);wait(lambda:grep(r'Unmarked .* chunks? in minecraft:overworld'),30);closed=True
 except (RuntimeError,OSError,AssertionError) as e:failure=repr(e)
 finally:
  if p.poll() is None:
   if ticketed and not closed:send('forceload remove '+bounds)
   send('stop')
  try:p.wait(timeout=110)
  except subprocess.TimeoutExpired:
   p.terminate();failure='owned JVM force stopped'
   try:p.wait(timeout=15)
   except subprocess.TimeoutExpired:p.kill();p.wait()
  t.join(5)
hits=[l.strip() for l in events if 'QA_SEEP_NATURAL' in l]
receipt=dict(swim=[x.strip() for x in events if 'QA_SEEP_SWIM_' in x],arm=arm,seed=seed,wanted=len(wanted),confirmed=len(wanted&scans()),hits=hits,exit=p.returncode,stop_eof=not t.is_alive(),removed_tickets=closed,failure=failure,save_dimension_count=len({m[1] for l in events if (m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l))}),sha=hashlib.sha256(raw.read_bytes()).hexdigest())
(case/'receipt.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
assert not failure and p.returncode==0 and closed and receipt['save_dimension_count']==4 and receipt['stop_eof']
