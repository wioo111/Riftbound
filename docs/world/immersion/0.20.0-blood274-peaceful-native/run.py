"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('mode',choices=['peaceful'])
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
cold=False; run=D/a.mode; world=run/'ColdConflictNativeSynthetic'
donor=W/'qa-events-20261223/r2-7504-native/controlled/acquire-B-short-day10/ColdConflictNativeSynthetic'
port=25983
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())+PROD.stat().st_size+OB.stat().st_size
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(D).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 t=json.loads((donor.parent/'terminal.json').read_bytes());assert t['verdict']=='PASS' and t['exit']==0 and t['eof'] and not t['forced'] and len(t['dimensions'])==4 and t['donor_unchanged']
 assert sha(donor.parent/'native.log')=='62c30d69f09e849f295e1c0dc6c864de6f586c8da5ea3febe488f21d7ee13c25'
 assert sha(donor.parent/'terminal.json')=='16c7645d5fa6bffccc98e357f30da7134cbb8395db548d6cfa3d850a8f0aae00'
 original=tree(donor);assert len(original)==44 and hashlib.sha256(json.dumps(original,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='91a000d6981f348b3dbcac22c1c8a66495ff06ef3d7b00e93aeea4e1fc50fdc3'
 l=nbt(donor/'level.dat')['Data'];b=nbt(donor/'data/riftstrata_blood_night.dat')['data']
 assert l['WorldGenSettings']['seed']==-50119 and l['DayTime']==253301 and l['Time']==2001 and l['Difficulty']==2 and l['GameRules']['doMobSpawning']=='true' and l['GameRules']['doDaylightCycle']=='true' and b['Next']==11 and b['Manual']==1 and b['Expires']==2 and b['BloodClockOffset']==251300 and b['BloodClockMoving']==1
 p0=nbt(donor/'playerdata/f9b9d491-4e60-423c-9611-000000000159.dat');assert p0['Pos']==[5430.5,104.,3655.5] and p0['Health']==20 and p0['Inventory']==[] and p0['Dimension']=='minecraft:overworld' and p0['playerGameType']==0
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
 (run/'mods').mkdir();shutil.copyfile(OB,run/'mods/Observer.jar');shutil.copyfile(PROD,run/'mods/Riftstrata.jar')
 (run/'libraries').symlink_to(W/'qa-common/forge-server/libraries');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'eula.txt').write_text('eula=true\n')
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=ColdConflictNativeSynthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=normal\n')
 (run/'input.json').write_text(json.dumps(dict(archive=original,stock=sha(PROD),observer=sha(OB),next=nex,inventory=inv),indent=2)+'\n')
 print('STAGED',a.mode,len(original));raise SystemExit
pre=json.loads((run/'input.json').read_bytes());assert pre['archive']==tree(world)==tree(donor)
assert pre['stock']==sha(run/'mods/Riftstrata.jar') and pre['observer']==sha(run/'mods/Observer.jar')
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
m1=mem();time.sleep(2);m2=mem();assert min(m1,m2)>=a.single_slot,(m1,m2,a.single_slot)
with socket.socket() as sk:sk.bind(('127.0.0.1',port))
print('ARMED',a.mode,m1,m2,flush=True)
jdk=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
log=run/'native.log';assert not log.exists()
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.peaceful274=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if 'Done (' in line and not sent:send('peaceful274qa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'PEACE274_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('PEACE274_PASS','PEACE274_NO_SAMPLE','PEACE274_HOLD','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or mem()<1572864 or time.monotonic()-still>300):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)
match=any('PEACE274_PASS ' in x for x in marks) and sum('PEACE274_ACTIVE ' in x for x in marks)==1 and sum('PEACE274_ORDINARY_CLOCK ' in x for x in marks)==1 and sum('PEACE274_POLL ' in x for x in marks)>=2

r=dict(mode=a.mode,
 no_sample=any('PEACE274_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
