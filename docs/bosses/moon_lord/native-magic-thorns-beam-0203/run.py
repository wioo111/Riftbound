"""Exact Far Rift original same-player native fall and respawn checks."""
import argparse,gzip,hashlib,json,queue,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent; W=Path.cwd().resolve()
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('mode',choices=['natural'])
p.add_argument('--arm',choices=['warm','cold'],required=True);p.add_argument('--single-slot',type=int,choices=[3670016,4400000],default=3670016);p.add_argument('--runtime-root',type=Path,required=True);a=p.parse_args();assert a.runtime_root.resolve().is_relative_to(Path('/tmp')) and a.runtime_root.resolve()!=Path('/tmp');a.runtime_root.mkdir(parents=True,exist_ok=True)
PROD=Path('/tmp/rift-final-0203-build/67929c86effe50d61ca017f30e7913b14fe1bb7110130f9cecf02601a9a4a902/riftstrata-0.20.3-complete.jar')
OB=D/'NEVER-SHIP-Observer.jar'
def sha(path):
 with path.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
assert sha(PROD)=='b0cf07bd642e8babb062be4f8161cf6e81685a21a2a9331e71563528be12b51e'
assert sha(OB)==(D/'observer.sha256').read_text().strip()
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite,read_chunk,Terrain
def nbt(path):return nbt_lite(gzip.decompress(path.read_bytes()))
def tree(root):
 files={}
 for f in root.rglob('*'):
  assert not f.is_symlink()
  if f.is_file() and f.name!='session.lock':files[f.relative_to(root).as_posix()]=sha(f)
 return files
cold=False; run=a.runtime_root.resolve()/a.arm; world=run/'Moon15MagicSynthetic'
original_donor=Path('/tmp/rift15-blast-r2/run-resume/Moon15BlastSynthetic');donor=original_donor if a.arm=='warm' else a.runtime_root.resolve()/'warm/Moon15MagicSynthetic'
port=25994
if a.action=='stage':
 required=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())
 def free():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
 gate=a.single_slot+(required+1023)//1024
 m=[free()];time.sleep(2);m.append(free());assert min(m)>=gate,('preclone gate',m,gate)
 assert shutil.disk_usage(run.parent).free>=170*1024**2+required and shutil.disk_usage(W).free>=170*1024**2
 
 original=tree(donor)
 if a.arm=='warm':
  assert len(original)==41 and hashlib.sha256(''.join(original[k]+'  '+k+'\n' for k in sorted(original)).encode()).hexdigest()=='1a688af81ff839fdf8665e6a238cb2f68300baf316369886a7f04de16139af40'
  assert sha(original_donor.parent/'terminal.raw.log')=='0c72dfb3cdf928f283c9cc306655eec55e7a60b402e1805815d2157668cfdc64'
 else:
  warm=json.loads((run.parent/'warm/terminal.json').read_text());assert warm['passed'] and warm['source_untouched'] and warm['world_after']==original and warm['raw_sha']==sha(run.parent/'warm/native.log')
 l=nbt(donor/'level.dat')['Data'];assert l['WorldGenSettings']['seed']==2029 
 rows=[]
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=donor/dim/'data/chunks.dat';assert not q.exists() or not nbt(q)['data'].get('Forced',[])
 nex,inv=0,0
 run.mkdir()
 (run/"candidate-chunks.tsv").write_text("".join(f"{x}\t{z}\t{s}\n" for x,z,s in rows))
 from contextlib import nullcontext
 import fcntl
 lock=donor/'session.lock'
 with lock.open('rb') if lock.exists() else nullcontext() as f:
  if f:fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB)
  shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==tree(donor)==original
 if a.arm=='cold':
  proof=run.parent/'warm/observed-moon-checkpoint.properties'
  assert proof.is_file() and warm.get('checkpoint_sha')==sha(proof);shutil.copyfile(proof,run/'observed-moon-checkpoint.properties')
 (run/'mods').mkdir();(run/'mods/Observer.jar').symlink_to(OB);(run/'mods/Riftstrata.jar').symlink_to(PROD)
 (run/'libraries').symlink_to(W/'qa-common/forge-server/libraries');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
 (run/'eula.txt').write_text('eula=true\n')
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=Moon15MagicSynthetic\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\n')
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
cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dqa.moon15magic=true','-Dqa.moon15magic.cold='+str(a.arm=='cold').lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if 'Done (' in line:sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'MOON15MAGIC_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('MOON15MAGIC_COMPLETE_FOR_STOP','Unknown or incomplete command','An unexpected error occurred trying to execute that command','Exception executing command'))
      or mem()<1572864 or shutil.disk_usage(run.parent).free<100*1024**2 or shutil.disk_usage(W).free<100*1024**2 or time.monotonic()-still>480):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
  if stop is not None and time.monotonic()-stop>140 and proc.poll() is None:proc.kill()
code=proc.wait();t.join(4);untouched=pre['archive']==tree(donor)
match=any(('MOON15MAGIC_END PASS_'+a.arm.upper()) in x for x in marks)
if a.arm=='warm': match=match and any('MOON15MAGIC_NATIVE_MAGIC_DAMAGE' in x for x in marks) and any('MOON15MAGIC_NATIVE_THORNS' in x for x in marks) and any('MOON15MAGIC_ACTIVE_BEAM_CHECKPOINT' in x for x in marks) and (run/'observed-moon-checkpoint.properties').is_file()
else: match=match and any('MOON15MAGIC_COLD_RECOVERY' in x for x in marks)

r=dict(mode=a.mode, predictor_reject=any('CRATER59_PREDICT_REJECT' in k for k in marks),
 no_sample=any('CRATER59_NO_SAMPLE' in k for k in marks),passed=bool(match and eof and not code and len(dims)==4 and untouched and not forced),
 exit=code,eof=eof,dimensions=len(dims),forced=forced,world_after=tree(world),source_untouched=untouched,raw_sha=sha(log),markers=marks)
if a.arm=='warm' and (run/'observed-moon-checkpoint.properties').is_file():r['checkpoint_sha']=sha(run/'observed-moon-checkpoint.properties')
(run/'terminal.json').write_text(json.dumps(r,indent=2)+'\n')
archive=D/('raw-'+str(int(time.time())));archive.mkdir();shutil.copyfile(log,archive/'native.log');shutil.copyfile(run/'terminal.json',archive/'terminal.json');assert sha(archive/'native.log')==r['raw_sha']
print({k:r[k] for k in ['passed','no_sample','exit','eof','dimensions','source_untouched','raw_sha']},flush=True)
raise SystemExit(0 if r['passed'] else 2)
