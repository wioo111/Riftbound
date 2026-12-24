"""Exact stock Tremor single genuine eligible window, then same saved actor cold replay check."""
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
cold=a.mode=='cold'; run=D/a.mode; world=run/'ColdNativeSynthetic'
donor=Path('/tmp/rift59-cold-92311/warm/ColdNativeSynthetic')
port=25986
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())+PROD.stat().st_size+OB.stat().st_size
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(D).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==-50119 and l['Difficulty']==1 and l['GameRules']['doDaylightCycle']=='true'
 terrain=Terrain(read_chunk(donor/'region',5430>>4,3655>>4));shelter=Terrain(read_chunk(donor/'region',5439>>4,3655>>4))
 assert terrain.full and shelter.full and terrain.block(5430,103,3655)=='minecraft:snow_block' and terrain.block(5430,105,3655)=='minecraft:air' and shelter.block(5439,103,3655)=='minecraft:stone' and shelter.block(5439,104,3655)=='minecraft:air' and shelter.block(5439,105,3655)=='minecraft:air'
 forced=donor/'data/chunks.dat';assert not forced.exists() or not nbt(forced)['data'].get('Forced',[])
 original=tree(donor)
 if not cold: assert len(original)==32 and hashlib.sha256(json.dumps(original,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='dd31de348c6bf5e87cba70b339d9cfafac9116daf491d3f3ea8655fac88d22cb'
 rec=json.loads((donor.parent/'terminal.json').read_bytes());assert not rec['passed'] and rec['exit']==0 and rec['eof'] and rec['dimensions']==4 and not rec['forced'] and rec['source_untouched']
 assert sha(donor.parent/'native.log')=='116cedfa063f77b397853ac7ff265bef5d366c2ac73dde3388dea01dffc44123' and sha(donor.parent/'terminal.json')=='82854357741b206c8faaa418e5525b47a4d54a8f9f92ac9fbda16c3dab2e447b'
 assert original==rec['world_after'] and len(original)==43 and hashlib.sha256(json.dumps(original,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='fbaa37e7bdc6792036633149763c6adec60affc250dec316f6db9e2d996df856'
 assert l['Time']==1221 and l['DayTime']==1221 and l['raining']==0
 s=nbt(donor/'data/riftstrata_world_events.dat')['data'];assert s=={'Due':0,'Expires':0,'Next':49220,'Manual':0}
 a0=nbt(donor/'playerdata/f9b9d491-4e60-423c-9611-000000000159.dat');assert a0['Health']==20 and a0['Pos']==[5430.5,104.,3655.5] and a0['Inventory']==[] and a0['OnGround']==1
 nex,inv=49220,0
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
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=ColdNativeSynthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\n')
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
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.worldevents=true',f'-Driftstrata.qa.worldevents.cold={str(cold).lower()}',f'-Driftstrata.qa.worldevents.expectedNext={pre["next"]}',f'-Driftstrata.qa.worldevents.expectedInventory={pre["inventory"]}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if 'Done (' in line and not sent:send('coldnativeqa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'COLD_NATIVE_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('COLD_NATIVE_PASS','COLD_NATIVE_NO_SAMPLE','COLD_NATIVE_HOLD','Unknown or incomplete command'))
      or mem()<1572864 or time.monotonic()-still>785):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)
match=next((re.search(r'COLD_NATIVE_PASS (?:WARM|COLD) next=(\d+) inventory=(\d+)',x) for x in marks if 'COLD_NATIVE_PASS' in x),None)
r=dict(mode=a.mode,next=int(match[1]) if match else None,inventory=int(match[2]) if match else None,
 no_sample=any('COLD_NATIVE_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','next','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
