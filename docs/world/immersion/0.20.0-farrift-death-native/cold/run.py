"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('mode',choices=['cold'])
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
cold=True; run=D/a.mode; world=run/'Rift62DeathSynthetic'
donor=Path('/tmp/rift62-death-92311/warm/Rift62DeathSynthetic')
port=25982
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())+PROD.stat().st_size+OB.stat().st_size
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(D).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 t=json.loads((donor.parent/'terminal.json').read_bytes())
 assert t['exit']==0 and t['eof'] and t['dimensions']==4 and t['source_untouched'] and not t['forced']
 assert sha(donor.parent/'native.log')=='57dae2cbaec5c7c3aeff9fc376896b247d9f41c8e40170addbc47604bd0a5c9b'
 assert sha(donor.parent/'terminal.json')=='0d911cf36a7dda5f800c504d1f564f2ee0a6c27152e055f17b9886f93bfa75f5'
 original=tree(donor);assert original==t['world_after'] and len(original)==87
 assert hashlib.sha256(json.dumps(original,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='21176ef7df322a3885c74bc2682711bf62b402095d12bf57e4196f8bc9f2cf1b'
 p0=nbt(donor/'playerdata/788f03bf-0f1f-48de-a543-dadc6248434f.dat')
 assert p0['Pos']==[3.5,76.,.5] and p0['Dimension']=='riftstrata:far_rift' and p0['Health']==0 and p0['DeathTime']==26 and p0['Inventory']==[] and p0['ForgeData']['riftstrata_far_rift']['pair']==1 and not p0['ForgeData']['riftstrata_far_rift'].get('pending',0)
 import uuid,struct
 ids={'b0fafaa0-e36a-413e-a898-04478616368b':('minecraft:shield',1,3),'1b601a37-b93d-4172-a7bd-d2599476ffbc':('minecraft:amethyst_shard',2,0),'6f3e9fe9-8d6d-4e9c-a6fc-b9eb92e4a1b5':('minecraft:iron_helmet',1,7)}
 found={}
 for x in (-1,0,1):
  for z in (-1,0,1):
   c=read_chunk(donor/'dimensions/riftstrata/far_rift/entities',x,z)
   for ent in (c or {}).get('Entities',[]):
    if not ent.get('UUID'):continue
    i=str(uuid.UUID(bytes=struct.pack('>iiii',*ent['UUID'])))
    if i in ids:
     assert i not in found and ent['id']=='minecraft:item'
     item=ent['Item'];found[i]=(item['id'],item['Count'],item.get('tag',{}).get('Damage',0))
 assert found==ids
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
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=Rift62DeathSynthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\n')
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
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.death62=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if 'Done (' in line and not sent:send('rift62deathqa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'DEATH62_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('DEATH62_PASS','DEATH62_NO_SAMPLE','DEATH62_HOLD','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or mem()<1572864 or time.monotonic()-still>300):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)
match=any('DEATH62_PASS ' in x for x in marks) and sum('DEATH62_COLD_DEAD ' in x for x in marks)==1 and sum('DEATH62_DEATH ' in x for x in marks)==0 and sum('DEATH62_CLONE ' in x for x in marks)==1 and sum('DEATH62_RESPAWN_EVENT ' in x for x in marks)==1 and sum('DEATH62_DROP ' in x for x in marks)==0
r=dict(mode=a.mode,
 no_sample=any('DEATH62_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
