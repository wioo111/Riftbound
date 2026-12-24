"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time,zipfile
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('mode',choices=['warm','cold']);p.add_argument('--controlled',type=Path,required=True);p.add_argument('--stock',type=Path,required=True);p.add_argument('--controlled-sha',required=True);p.add_argument('--stock-sha',required=True)
p.add_argument('--single-slot',type=int,choices=[3670016,4400000],default=3670016);a=p.parse_args()
PROD=(a.stock if a.mode=='cold' else a.controlled).resolve()
OB=D/'NEVER-SHIP-Observer.jar'
def sha(path):
 with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
assert sha(a.stock)==a.stock_sha and sha(a.controlled)==a.controlled_sha and a.stock_sha!=a.controlled_sha
with zipfile.ZipFile(a.stock) as z,zipfile.ZipFile(a.controlled) as q:
 zn={n for n in z.namelist() if not n.endswith('/')}; qn={n for n in q.namelist() if not n.endswith('/')}
 assert zn==qn and len(zn)==len([n for n in z.namelist() if not n.endswith('/')])
 assert {n for n in zn if z.read(n)!=q.read(n)}=={'dev/riftstrata/encounter/WorldEvents.class'}
 assert z.testzip() is None and q.testzip() is None
assert sha(OB)==(D/'observer.sha256').read_text().strip()
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite,read_chunk,Terrain
def nbt(path):return nbt_lite(gzip.decompress(path.read_bytes()))
def tree(root):
 files={}
 for f in root.rglob('*'):
  assert not f.is_symlink()
  if f.is_file() and f.name!='session.lock':files[f.relative_to(root).as_posix()]=sha(f)
 return files
cold=a.mode=='cold'; run=(Path('/tmp/rift59-crossdim-cold-runtime') if cold else D/a.mode); world=run/'Rift62Synthetic'
original_donor=W/'qa-farrift62/run-cold-warm-v1/Rift62Synthetic'
donor=D/'warm/Rift62Synthetic' if cold else original_donor
port=25990
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())+PROD.stat().st_size+OB.stat().st_size
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(run.parent).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 if cold:
  warm=json.loads((D/'warm/terminal.json').read_bytes())
  assert warm['passed'] and warm['exit']==0 and warm['dimensions']==4 and warm['eof'] and not warm['forced']
  original=tree(donor);assert original==warm['world_after']
  assert sha(D/'warm/native.log')==warm['raw_sha']
  orig=tree(original_donor)
  assert len(orig)==87 and hashlib.sha256(json.dumps(orig,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='0130a4cdd4c2a70ebafac8fbeb83ec4569bb5055f4ef86533d3aa5439758d3bf'
  l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==735
  bstate=nbt(donor/'data/riftstrata_world_events.dat')['data'];nex=bstate['Next'];inv=2
  assert nex>l['Time'] and bstate['Due']==bstate['Expires']==0 and not any(k in bstate for k in ('Owner','Site','TideChest'))
  p0=nbt(donor/'playerdata/788f03bf-0f1f-48de-a543-dadc6248434f.dat')
  assert p0['Dimension']=='riftstrata:far_rift' and p0['Pos']==[.5,124.,.5] and p0['Health']>=9 and p0['Inventory']==[{'Slot':0,'id':'minecraft:amethyst_shard','Count':2}]
 else:
  l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==735 and (l['SpawnX'],l['SpawnZ'])==(-16,-96) and l['GameRules']['keepInventory']=='false' and l['WorldGenSettings']['seed']==735 and l['DayTime']==14855 and l['Time']==3006 and l['Difficulty']==1 and l['GameRules']['doDaylightCycle']=='true'
  terrain=Terrain(read_chunk(donor/'dimensions/riftstrata/far_rift/region',0,0))
  assert terrain.full and all(terrain.block(0,y,0) in {'minecraft:air','minecraft:cave_air'} for y in (124,125)) and terrain.block(0,123,0)=='minecraft:stone' and terrain.block(3,75,0)=='minecraft:moss_block' and all(terrain.block(3,y,0) in {'minecraft:air','minecraft:cave_air'} for y in range(76,126))
  forced=donor/'data/chunks.dat';assert not forced.exists() or not nbt(forced)['data'].get('Forced',[])
  original=tree(donor)
  assert len(original)==87 and hashlib.sha256(json.dumps(original,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='0130a4cdd4c2a70ebafac8fbeb83ec4569bb5055f4ef86533d3aa5439758d3bf'
  assert not (donor/'data/riftstrata_world_events.dat').exists()
  nex,inv=0,0
  p0=nbt(donor/'playerdata/788f03bf-0f1f-48de-a543-dadc6248434f.dat'); assert p0['Pos']==[.5,124.,.5] and p0['Dimension']=='riftstrata:far_rift' and p0['Health']==20. and p0['Inventory']==[{'Slot':0,'id':'minecraft:amethyst_shard','Count':2}] and p0['ForgeData']['riftstrata_far_rift']['pair']==1 and not p0['ForgeData']['riftstrata_far_rift'].get('pending',0)
  for dim in ('DIM-1','DIM1','dimensions/riftstrata/far_rift'):
   q=donor/dim/'data/chunks.dat'; assert not q.exists() or not nbt(q)['data'].get('Forced',[])
 run.mkdir()
 (run/'cancel59-private-sentinel').write_text("isolated copied donor; no direct event mutation\n")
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
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=Rift62Synthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\n')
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
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.cancel59=true',*(['-Driftstrata.qa.cancel59cold=true','-Driftstrata.qa.cancel59next='+str(pre['next'])] if cold else ['-Driftstrata.qa.controlledCancel59=true']),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if 'Done (' in line and not sent:send('cancel59qa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'CANCEL59_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('CANCEL59_PASS','CANCEL59_COLD_PASS','CANCEL59_NO_SAMPLE','CANCEL59_HOLD','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or mem()<1572864 or time.monotonic()-still>520):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)
match=(sum('CANCEL59_COLD_PASS ' in x for x in marks)==1 and not any('CANCEL59_CONTROL_ROLL ' in x or 'CANCEL59_CUE ' in x for x in marks)) if cold else (any('CANCEL59_PASS ' in x for x in marks) and sum('CANCEL59_ACTIVE ' in x for x in marks)==1 and sum('CANCEL59_FORGE_DIMENSION ' in x for x in marks)==1 and sum('CANCEL59_RETURN ' in x for x in marks)==1 and sum('CANCEL59_CONTROL_ROLL ' in x for x in marks)==1)

r=dict(mode=a.mode,
 no_sample=any('CANCEL59_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
