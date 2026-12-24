from pathlib import Path
import argparse,hashlib,shutil,time,datetime,subprocess,threading,queue,re,json,os
p=argparse.ArgumentParser();p.add_argument('--slot-allocated',action='store_true');p.add_argument('--observer-sha',required=True);a=p.parse_args()
assert a.slot_allocated
W=Path.cwd();D=Path(__file__).resolve().parent
prod=Path('/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar')
watch=D/'build/NEVER-SHIP-Vibration318Current.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
assert sha(watch)==a.observer_sha
donor=W/'qa-wildlife-20261223/runtime-20261222-165133/Wild275Synthetic'
def tree():
 files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
 return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
expected=(46,'1487d3c263f24b6ba84c165252deccc496f3f75d7011567c0c8fbf66ab14f25d');assert tree()==expected
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def space():return min(shutil.disk_usage('/tmp').free,shutil.disk_usage(W).free)
def gate():
 m1=mem();time.sleep(2);m2=mem()
 if min(m1,m2)<3670016 or space()<170*1024**2:raise SystemExit(f'HOLD dual resource {m1}/{m2} disk={space()}')
 print('RESOURCE_GATE',m1,m2,space(),flush=True)
gate()
root=D/('run-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));root.mkdir();world=root/'Wild275Synthetic'
shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
mods=root/'mods';mods.mkdir()
for f in (prod,watch):(mods/f.name).symlink_to(f.resolve())
shared=W/'qa-common';(root/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(root/'eula.txt').write_text('eula=true\n')
(root/'server.properties').write_text('level-name=Wild275Synthetic\nlevel-seed=-50119\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\n')
java=next((shared/'jdk').glob('jdk-17*/bin/java'))
def run(arm,ids):
 gate();raw=root/(arm+'.raw.log')
 cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Dvibration.uuid='+ids[0],'-Dvibration.miner='+ids[1],'-Dvibration.shell='+ids[2],'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 proc=subprocess.Popen(cmd,cwd=root,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
 q=queue.Queue()
 def reader():
  with raw.open('w') as f:
   for line in proc.stdout:f.write(line);f.flush();q.put(line)
 thread=threading.Thread(target=reader,daemon=True);thread.start()
 def send(s):proc.stdin.write(s+'\n');proc.stdin.flush()
 result='HOLD missing result';limit=time.monotonic()+300
 try:
  while proc.poll() is None and time.monotonic()<limit:
   if mem()<1536*1024 or space()<100*1024**2:result='HOLD resource stop';break
   try:line=q.get(timeout=.5)
   except queue.Empty:continue
   if 'WILD275_NATIVE' in line:print(line.rstrip(),flush=True)
   if ' VIBRATION RESULT ' in line:result=line.strip()
   if 'COMPLETE_FOR_STOP' in line:break
 finally:
  if proc.poll() is None:
   send('forceload query');send('save-all flush');send('stop')
   try:proc.wait(timeout=110)
   except subprocess.TimeoutExpired:raise SystemExit('HOLD saving still pending; do not force kill')
 thread.join(timeout=10)
 assert not thread.is_alive()
 log=raw.read_text(errors='replace');dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 zero=any(t in log for t in ('No force loaded chunks','No chunks are force loaded'))
 ok=proc.returncode==0 and len(dims)==4 and zero and tree()==expected
 receipt=dict(arm=arm,prod_sha=sha(prod),observer_sha=sha(watch),raw_sha=sha(raw),result=result,exit=proc.returncode,dimensions=dims,no_force=zero,donor_unchanged=tree()==expected,clean=ok)
 (root/(arm+'.receipt.json')).write_text(json.dumps(receipt,indent=2)+'\n');print(receipt,flush=True)
 return ok,result,log
ok,r,log=run('warm',('','',''))
if not(ok and 'WARM_PASS' in r):raise SystemExit(2)
m=re.search(r'WARM_IDS bug=([0-9a-f-]+) miner=([0-9a-f-]+) shell=([0-9a-f-]+)',log);assert m
ok,r,log=run('cold',m.groups())
raise SystemExit(0 if ok and 'COLD_PASS' in r else 2)
