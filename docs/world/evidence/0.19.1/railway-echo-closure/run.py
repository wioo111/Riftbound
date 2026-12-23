from pathlib import Path
import re, subprocess, sys, time, threading, json, hashlib, shutil
d=Path(__file__).resolve().parent
s=Path('/workspace/scratch/8b668d397669/qa-common')
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert mem()>=3670016,'startup RAM <3.5GiB'
arm=sys.argv[1]
assert arm in ('A','B') and re.fullmatch(r'[a-zA-Z0-9_-]{1,28}',sys.argv[2])
case=d/f'native-{arm}-{sys.argv[2]}'
case.mkdir();(case/'mods').mkdir()
archive=Path('/tmp/rift271-boss-worker/native-14/Route271')
if arm=='B' or len(sys.argv)>3 and sys.argv[3]=='archived':
 # Exact frontier already observed naturally in a clean prior case; copy only own project QA save.
 assert archive.is_dir()
 shutil.copytree(archive,case/'FreshRailQA',ignore=shutil.ignore_patterns('session.lock'))
 (case/'archive-source.txt').write_text(str(archive)+'\n')
jpath=d/f'{arm}-observer-NEVER-SHIP.jar'
(case/'mods'/'Rail-PRIVATE-QA.jar').symlink_to(jpath)
(case/'libraries').symlink_to(s/'forge-server/libraries')
(case/'eula.txt').write_text('eula=true\n')
(case/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26650\nlevel-seed=12001\nlevel-name=FreshRailQA\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nenable-query=false\n')
(case/'config').mkdir();(case/'config'/'fml.toml').write_text('versionCheck=false\n')
j=next((s/'jdk').glob('*/bin/java'))
events=[]; raw=case/'server.raw.log'; ticketed=False; removed=False; failure=None
with raw.open('w',buffering=1) as f:
 p=subprocess.Popen([str(j),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','-Dqa.rail.native=true','-Dqa.rail.candidate='+str(arm=='B').lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
 def read():
  for l in p.stdout:f.write(l);events.append(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def wait(q,limit):
  end=time.monotonic()+limit
  while time.monotonic()<end and p.poll() is None:
   if mem()<1572864:raise RuntimeError('RAM <1.5GiB; safe STOP')
   for l in events:
    if re.search(q,l):return l
   time.sleep(.35)
  raise RuntimeError('timeout or exit '+str(p.poll())+' '+q)
 def send(c):
  f.write('QA> '+c+'\n');p.stdin.write(c+'\n');p.stdin.flush()
 bounds='0 3056 31 3071'
 try:
  wait(r'Done \(.+\)! For help',420)
  send('forceload add '+bounds);ticketed=True
  result=wait(r'QA_RAIL_(PASS|HOLD)',120)
  assert 'QA_RAIL_PASS' in result,result
  send('forceload remove '+bounds)
  wait(r'Unmarked .* chunks? in minecraft:overworld',30);removed=True
 except (RuntimeError,OSError,AssertionError) as e:failure=repr(e)
 finally:
  if p.poll() is None:
   if ticketed and not removed:send('forceload remove '+bounds)
   send('stop')
  try:p.wait(timeout=110)
  except subprocess.TimeoutExpired:
   p.terminate();failure='owned JVM force stopped'
   try:p.wait(timeout=15)
   except subprocess.TimeoutExpired:p.kill();p.wait()
  t.join(5)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
receipt=dict(test=[x.strip() for x in events if 'QA_RAIL_' in x],arm=arm,jar=sha(jpath),exit=p.returncode,stop_eof=not t.is_alive(),removed_tickets=removed,failure=failure,save_dimension_count=len({m[1] for l in events if (m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l))}),sha=sha(raw))
(case/'receipt.json').write_text(json.dumps(receipt,indent=2));print(json.dumps(receipt,indent=2))
assert not failure and p.returncode==0 and removed and receipt['save_dimension_count']==4 and receipt['stop_eof']
with (case/'cold.json').open('w') as o:subprocess.run([sys.executable,str(d/'rail-cold.py'),str(case/'FreshRailQA')],check=True,stdout=o)
