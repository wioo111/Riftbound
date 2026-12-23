"""Private Forge #67 warm/cold runs. Only invoke in allocated slot. No release or main writes."""
from pathlib import Path
import gzip,json,hashlib,re,shutil,subprocess,sys,threading,time
D=Path(__file__).resolve().parent
W=D.parent.parent; shared=W/'qa-common'
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite
assert len(sys.argv)==5 and sys.argv[-1]=='--root-approved'
arm,phase,port=sys.argv[1:4]
assert arm in ('A','B') and phase in ('warm','cold') and 1024<int(port)<65536
M=json.loads((D/'manifest.json').read_text())
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
jar=Path(M['stock' if arm=='A' else 'candidate'])
observer=Path(M['observer'])
assert sha(jar)==M['stock_sha' if arm=='A' else 'candidate_sha'] and sha(observer)==M['observer_sha']
case=D/(arm+'-'+phase);warm=D/(arm+'-warm')
source=None;ids=[]
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def forced(p):
 f=p/'data/chunks.dat'
 return nbt(f)['data'].get('Forced',[]) if f.exists() else []
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
if phase=='cold':
 source=warm/'Respite67Synthetic';srcLog=warm/'runtime.log'
 receipt=json.loads((warm/'receipt.json').read_text())
 assert receipt['exit']==0 and not receipt['failure'] and len(receipt['dims'])==4
 ids=receipt['ids']; assert len(ids)==3 and 'All dimensions are saved' in srcLog.read_text() and not forced(source)
 assert nbt(source/'level.dat')['Data']['WorldGenSettings']['seed']==12001
def tree(p):
 return [(f.relative_to(p).as_posix(),sha(f)) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock']
before=tree(source) if source else []
free=shutil.disk_usage(D).free
assert free>=195*1024**2
m1=mem();time.sleep(2);m2=mem();assert min(m1,m2)>=3670016
import socket
with socket.socket()as sock:sock.bind(('127.0.0.1',int(port)))
case.mkdir();w=case/'Respite67Synthetic'
if source:shutil.copytree(source,w,ignore=shutil.ignore_patterns('session.lock'))
(case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(jar);(case/'mods/PrivateRespite.jar').symlink_to(observer)
(case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
(case/'libraries').symlink_to(shared/'forge-server/libraries');(case/'eula.txt').write_text('eula=true\n')
(case/'server.properties').write_text(f'level-name=Respite67Synthetic\nlevel-seed=12001\nlevel-type=minecraft:flat\ngenerate-structures=false\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\ndifficulty=normal\nmax-tick-time=180000\n')
jdk=next((shared/'jdk').glob('*/bin/java'));log=case/'runtime.log';lines=[];lock=threading.Lock();failure=None;active=False
args=[str(jdk),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','-Driftrespite67qa=true',f'-Driftrespite67qa.warm={str(phase=="warm").lower()}',f'-Driftrespite67qa.rejectOverlap={str(arm=="B").lower()}']
if ids:args+=['-Driftrespite67qa.first='+ids[0],'-Driftrespite67qa.second='+ids[1],'-Driftrespite67qa.third='+ids[2]]
args+=['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
with log.open('w',buffering=1) as f:
 p=subprocess.Popen(args,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
 def read():
  for l in p.stdout:
   with lock:lines.append(l);f.write(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def send(s):
  with lock:f.write('QA> '+s+'\n')
  p.stdin.write(s+'\n');p.stdin.flush()
 def wait(rx,n,off=0):
  end=time.monotonic()+n
  while time.monotonic()<end and p.poll() is None:
   if (case/'abort.flag').exists() or mem()<1572864 or shutil.disk_usage(D).free<100*1024**2:raise RuntimeError('owner abort or memory/disk safety: stop')
   for s in lines[off:]:
    if re.search(rx,s):return s
    if 'Respite67QA was slain by' in s or 'Respite67QA drowned' in s:raise RuntimeError('actor actual death: HOLD')
   time.sleep(.5)
  raise RuntimeError('deadline or JVM exit for '+rx)
 try:
  wait(r'Done \(',420)
  send('respite67qa')
  done=wait(r'RESPITE67_NATIVE (PASS|HOLD)',640 if phase=='warm' else 300)
  assert 'RESPITE67_NATIVE PASS' in done,done
  wait(r'RESPITE67_NATIVE COMPLETE_FOR_STOP',60)
  off=len(lines);send('save-all flush');wait(r'Saved the game',140,off)
 except Exception as e:failure=repr(e)
 finally:
  if p.poll() is None:
   try:
    send('stop')
   except (BrokenPipeError,OSError):pass
  try:p.wait(timeout=120)
  except subprocess.TimeoutExpired:
   p.terminate();failure='forced term: no acceptance'
   try:p.wait(timeout=20)
   except subprocess.TimeoutExpired:p.kill();p.wait()
  t.join(5)
dims=sorted({m[1] for line in lines if (m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line))})
warmRow=next((re.search(r'WARM_IDS (\S+) (\S+) (\S+) firstExpiry=(\d+)',l) for l in lines if 'WARM_IDS ' in l),None)
if warmRow:ids=list(warmRow.groups()[:3])
receipt=dict(arm=arm,phase=phase,ids=ids,expiry=int(warmRow[4]) if warmRow else None,failure=failure,exit=p.returncode,eof=not t.is_alive(),dims=dims,jar=sha(jar),observer=sha(observer),raw=sha(log))
(case/'receipt.json').write_text(json.dumps(receipt,indent=2));print(receipt)
assert p.returncode==0 and not failure and receipt['eof'] and len(dims)==4 and len(ids)==3 and not forced(w)
file=w/'data/riftstrata_underground_respite.dat'; zones=nbt(file)['data']['Zones']
clock=nbt(w/'level.dat')['Data']['Time']
# Source UUID in vanilla int array. Classifier uses two real root IDs captured by private observer.
import uuid
def decoded(v):
 q=0
 for n in v:q=(q<<32)|(n&0xffffffff)
 return str(uuid.UUID(int=q))
zones=[dict(row,Source=decoded(row['Source'])) for row in zones]
first=next(z for z in zones if z['Source']==ids[0])
assert (first['X'],first['Y'],first['Z'])==(0,20,0)
assert len(zones)==2
second=next((z for z in zones if z['Source']==ids[1]),None)
assert (second is None)==(arm=='B')
if second:assert (second['X'],second['Y'],second['Z'])==(25,20,0)
third=next((z for z in zones if z['Source']==ids[2]),None)
assert (third is not None)==(arm=='B')
if third:assert (third['X'],third['Y'],third['Z'])==(49,20,0)
if phase=='warm':
 assert first['Expiry']==receipt['expiry']>clock
else:
 ref=json.loads((warm/'cold.json').read_text())
 assert zones==ref['zones'] and clock>=first['Expiry']
(case/'cold.json').write_text(json.dumps(dict(zones=zones,game_time=clock,forced=0,phase=phase),indent=2))
assert not source or tree(source)==before
print('RESPITE67_COLD_OK',phase,arm,'expiry',first['Expiry'],'game_time',clock)

