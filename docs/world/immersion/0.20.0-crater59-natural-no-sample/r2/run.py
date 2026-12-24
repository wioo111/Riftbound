"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('mode',choices=['natural'])
p.add_argument('--single-slot',type=int,choices=[3670016,4400000],default=3670016);a=p.parse_args()
PROD=Path('/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar')
OB=D/'NEVER-SHIP-Observer.jar'
def sha(path):
 with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
assert sha(PROD)=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
assert sha(OB)==(D/'observer.sha256').read_text().strip()
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite,read_chunk,Terrain
def nbt(path):return nbt_lite(gzip.decompress(path.read_bytes()))
def tree(root):
 files={}
 for f in root.rglob('*'):
  assert not f.is_symlink()
  if f.is_file() and f.name!='session.lock':files[f.relative_to(root).as_posix()]=sha(f)
 return files
cold=False; run=D/a.mode; world=run/'Crater59Synthetic'
original_donor=W/'qa-route271-gui/Route271-R8-GUI-ThirdFresh'
r1=Path('/tmp/rift59-crater-92311/natural');old=r1/'Crater59Synthetic';donor=old
t1=json.loads((r1/'terminal.json').read_text())
assert sha(r1/'terminal.json')=='8d638349108883d365eeb5730b7e5e065023a21b3b9ffdf62f156dc42dc73cc8' and sha(r1/'native.log')=='8088ce9237a0f9da9c978f5864f9f3d9edbdb5e8fb92f28ca04ad9d0de65384e'
origin=json.loads((r1/'input.json').read_text())['archive'];assert origin==tree(original_donor) and len(origin)==54 and hashlib.sha256(json.dumps(origin,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='925e3b4cf320b478b4e5f08d1f20818016e9426ba0aeacd0ae496bb181ac2ef1'
assert t1['exit']==0 and t1['eof'] and t1['dimensions']==4 and t1['source_untouched'] and not t1['forced'] and not t1['passed'] and t1['raw_sha']==sha(r1/'native.log') and t1['world_after']==tree(old)
assert not any('CRATER59_NEW_FULL' in l or 'CRATER59_REAL_TYPED' in l or 'CRATER59_PASS' in l for l in t1['markers'])
# Refuse a replay if any of the fixed target 27 chunks completed FEATURES or advanced individual status in R1.
for x in range(-3,6):
 for z,status in ((13,'minecraft:carvers'),(14,'minecraft:biomes'),(15,'minecraft:structure_starts')):
  a0=read_chunk(original_donor/'region',x,z);a1=read_chunk(old/'region',x,z)
  assert a0['Status']==status and a1['Status']==status and a0.get('structures')==a1.get('structures') and a0.get('sections')==a1.get('sections') and all(a0.get(k)==a1.get(k) for k in set(a0)|set(a1) if k not in ('LastUpdate','Heightmaps')),(x,z,a0['Status'],a1['Status'],'prior natural progress; do not reroll')

port=25990
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(D).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 original=tree(donor);assert original==t1['world_after']
 actor=nbt(donor/'playerdata/f9b9d491-4e60-423c-9611-0000000059c7.dat');assert actor['Pos']==[24.5,85,190.5] and actor['Health']==20 and actor['OnGround']==1 and actor['Dimension']=='minecraft:overworld' and actor['playerGameType']==0 and actor['Inventory']==[]
 l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==2029 and l['Difficulty']==2
 t=Terrain(read_chunk(donor/'region',1,11));assert t.full and t.block(24,84,190)=='minecraft:grass_block' and t.block(24,85,190)=='minecraft:air' and t.block(24,86,190)=='minecraft:air' and t.biome(24,85,190)=='minecraft:plains'
 for x in range(-3,6):
  for z,status in ((13,'minecraft:carvers'),(14,'minecraft:biomes'),(15,'minecraft:structure_starts')):
   c=read_chunk(donor/'region',x,z);assert c['Status']==status and not c.get('structures',{}).get('starts')
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=donor/dim/'data/chunks.dat';assert not q.exists() or not nbt(q)['data'].get('Forced',[])
 nex,inv=0,0
 run.mkdir()
 from contextlib import nullcontext
 import fcntl
 lock=donor/'session.lock'
 with lock.open('rb') if lock.exists() else nullcontext() as f:
  if f:fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB)
  shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==tree(donor)==original
 (run/'mods').mkdir();(run/'mods/Observer.jar').symlink_to(OB);(run/'mods/Riftstrata.jar').symlink_to(PROD)
 (run/'libraries').symlink_to(W/'qa-common/forge-server/libraries');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'eula.txt').write_text('eula=true\n')
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=Crater59Synthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=normal\n')
 (run/'input.json').write_text(json.dumps(dict(archive=original,stock=sha(PROD),observer=sha(OB),next=nex,inventory=inv),indent=2)+'\n')
 print('STAGED',a.mode,len(original));raise SystemExit
pre=json.loads((run/'input.json').read_bytes());assert pre['archive']==tree(world)==tree(donor)
assert pre['stock']==sha(run/'mods/Riftstrata.jar') and pre['observer']==sha(run/'mods/Observer.jar')
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
m1=mem();time.sleep(2);m2=mem();assert min(m1,m2)>=a.single_slot,(m1,m2,a.single_slot)
assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
with socket.socket() as sk:sk.bind(('127.0.0.1',port))
print('ARMED',a.mode,m1,m2,flush=True)
jdk=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
log=run/'native.log';assert not log.exists()
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.crater59=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
q=queue.Queue();proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
def read():
 try:
  for line in proc.stdout:q.put(line)
 finally:q.put(None)
t=threading.Thread(target=read);t.start()
def send(c):
 try:proc.stdin.write(c+'\n');proc.stdin.flush()
 except BrokenPipeError:pass
marks=[];dims=set();eof=False;forced=False;stop=None;sent=False;still=time.monotonic()
with log.open('x') as f:
 while True:
  try:line=q.get(timeout=.5)
  except queue.Empty:line=''
  if line is None:eof=True;break
  if line:
   f.write(line);f.flush()
   if 'Done (' in line and not sent:send('crater59qa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'CRATER59_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('CRATER59_PASS','CRATER59_NO_SAMPLE','CRATER59_HOLD','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or mem()<1572864 or time.monotonic()-still>300):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor) and t1['world_after']==tree(old) and origin==tree(original_donor)
match=any('CRATER59_PASS ' in x for x in marks) and any('CRATER59_REAL_TYPED ' in x for x in marks) and any('CRATER59_NEW_FULL ' in x for x in marks)

r=dict(mode=a.mode,
 no_sample=any('CRATER59_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
