"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('--warm-raw',required=True)
p.add_argument('--single-slot',type=int,choices=[3670016,4400000],default=3670016);a=p.parse_args()
PROD=Path('/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar')
OB=D/'NEVER-SHIP-Observer.jar'
def sha(path):
 with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
P=Path("/tmp/rift107-button-echo-r2");receipt=json.loads((P/'build-receipt.json').read_bytes()); assert sha(PROD)==receipt['stock']=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
PROD=P/'PRIVATE-107-B-complete.jar'; assert sha(PROD)==receipt['candidate']=='afefe4e0d21e3dfabdf6c1e855fcfde97cfc5d3a87251ad2046fcccdf7464af0'
assert sha(OB)==(D/'observer.sha256').read_text().strip() and sha(D/'RailButton107.java')==(D/'source.sha256').read_text().strip() and sha(D/'RailButton107.java')=='cc5f6f8b0e09f87a2165d84e079f0a94cd2f7356249b1d02ffa886746b17e37e'
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite,read_chunk,Terrain
def nbt(path):return nbt_lite(gzip.decompress(path.read_bytes()))
def tree(root):
 files={}
 for f in root.rglob('*'):
  assert not f.is_symlink()
  if f.is_file() and f.name!='session.lock':files[f.relative_to(root).as_posix()]=sha(f)
 return files
run=D/'cold';world=run/'RailButton107Synthetic'
old=P/'B';donor=old/'RailButton107Synthetic';original=W/'close-crafts/brush/run-brush-12001/CloseBrushSynthetic'
warm=json.loads((old/'terminal.json').read_text())
assert warm['passed'] and warm['exit']==0 and warm['eof'] and warm['dimensions']==4 and not warm['forced'] and warm['source_untouched']
assert warm['raw_sha']==a.warm_raw==sha(old/'native.log')=='4ced63b150ac3ae36659d82e529ed6f7ef29f67fb2787358392f779f4fac1ec1' and sha(old/'independent-cold.json')=='48636f39f60f72d8abfb46edc4de295c1c816118ef70d2a86e13fd46824e71d2' and tree(donor)==warm['world_after']
assert any('RAIL107_PASS fixed=true buttonSounds=4 sparks=4' in l for l in warm['markers'])
assert hashlib.sha256(json.dumps(tree(original),sort_keys=True,separators=(',',':')).encode()).hexdigest()=='2ee4ebbbd9a3d2921c60122c6945b33219dd2a18520f7c5a3c4b13efface944d'
port=25993
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(D).free>=128*1024**2+required and shutil.disk_usage(W).free>=128*1024**2
 
 pinned=tree(donor); assert pinned==warm['world_after']
 l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==12001 and l['Difficulty']==1
 c=read_chunk(donor/'region',0,191);t=Terrain(c);u=Terrain(read_chunk(donor/'region',1,191))
 root=c['structures']['starts']['riftstrata:ancient_waystation']['Children'][0]
 assert t.full and u.full and root['PosX']==0 and root['PosY']==88 and root['PosZ']==3056 and root['rotation']=='NONE' and root['pool_element']['location']=='riftstrata:ancient/waystation_living_railway'
 assert t.block(11,90,3063)=='minecraft:rail' and t.block(11,90,3062)=='minecraft:redstone_torch' and t.block(2,90,3064)=='minecraft:stone_button' and u.block(22,90,3064)=='minecraft:stone_button'
 actor=nbt(donor/'playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea107.dat')
 assert all(abs(x-y)<.06 for x,y in zip(actor['Pos'],(3.5,90,3065.5))) and actor['Health']>=9 and actor['Dimension']=='minecraft:overworld'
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
 assert tree(world)==tree(donor)==pinned
 (run/'mods').mkdir();(run/'mods/Observer.jar').symlink_to(OB);(run/'mods/Riftstrata.jar').symlink_to(PROD)
 (run/'libraries').symlink_to(W/'qa-common/forge-server/libraries');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'eula.txt').write_text('eula=true\n')
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=RailButton107Synthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\n')
 (run/'input.json').write_text(json.dumps(dict(archive=pinned,stock=sha(PROD),observer=sha(OB),next=nex,inventory=inv),indent=2)+'\n')
 print('STAGED cold',len(pinned));raise SystemExit
pre=json.loads((run/'input.json').read_bytes());assert pre['archive']==tree(world)==tree(donor)
assert pre['stock']==sha(run/'mods/Riftstrata.jar') and pre['observer']==sha(run/'mods/Observer.jar')
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
m1=mem();time.sleep(2);m2=mem();assert min(m1,m2)>=a.single_slot,(m1,m2,a.single_slot)
for proc in Path('/proc').iterdir():
 if proc.name.isdigit():
  try:assert (proc/'comm').read_text().strip() not in ('java','javaw','Xorg'),'sole heavy process guard'
  except (FileNotFoundError,PermissionError,ProcessLookupError):pass
with socket.socket() as sk:sk.bind(('127.0.0.1',port))
print('ARMED cold',m1,m2,flush=True)
jdk=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
log=run/'native.log';assert not log.exists()
assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.rail107=true','-Driftstrata.qa.rail107.fixed=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
activation=re.findall(r'Boolean.getBoolean\("([^"]+)"\)',(D/'RailButton107.java').read_text())
assert set(activation)=={'riftstrata.qa.rail107'} and '-Driftstrata.qa.rail107=true' in cmd
q=queue.Queue();proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
def read():
 try:
  for line in proc.stdout:q.put(line)
 finally:q.put(None)
t=threading.Thread(target=read);t.start()
def send(c):
 try:proc.stdin.write(c+'\n');proc.stdin.flush()
 except BrokenPipeError:pass
marks=[];dims=set();eof=False;forced=False;stop=None;sent=False;admitted=False;sent_at=None;still=time.monotonic()
with log.open('x') as f:
 while True:
  try:line=q.get(timeout=.5)
  except queue.Empty:line=''
  if line is None:eof=True;break
  if line:
   f.write(line);f.flush()
   if 'Done (' in line and not sent:send('rail107qa');sent=True;sent_at=time.monotonic()
   if 'RAIL107_ADMISSION ' in line:admitted=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'RAIL107_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('RAIL107_PASS','RAIL107_NO_SAMPLE','RAIL107_HOLD','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or (sent_at is not None and not admitted and time.monotonic()-sent_at>20) or mem()<1572864 or time.monotonic()-still>300):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)==warm['world_after'] and hashlib.sha256(json.dumps(tree(original),sort_keys=True,separators=(',',':')).encode()).hexdigest()=='2ee4ebbbd9a3d2921c60122c6945b33219dd2a18520f7c5a3c4b13efface944d'
match=admitted and sum('RAIL107_READY ' in x for x in marks)==1 and any('RAIL107_PASS ' in x for x in marks) and sum('RAIL107_CASE_PASS ' in x for x in marks)==3 and sum('RAIL107_COLD_QUIET ' in x for x in marks)==1

r=dict(mode='cold',
 no_sample=any('RAIL107_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
