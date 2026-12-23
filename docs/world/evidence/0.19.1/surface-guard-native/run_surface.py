import gzip, hashlib, json, re, shutil, subprocess, sys, threading, time
from pathlib import Path
W=Path('/workspace/scratch/8b668d397669')
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain,palette,read_chunk,nbt_lite
arm,product,artifact_sha,observer,observer_sha,port=sys.argv[1:]
assert arm in ('A','B') and 1024<int(port)<65536
jar,obs=(Path(product).resolve(strict=True),Path(observer).resolve(strict=True))
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)==artifact_sha and sha(obs)==observer_sha
home=Path(__file__).resolve().parent;case=home/('native-'+arm);common=W/'qa-common'
mother=W/'qa-wildlife-20261223/runtime-20261222-184606/Wild275Synthetic'
source_log=mother.parent/'native.log'
assert 'Stopping server' in source_log.read_text() and 'All dimensions are saved' in source_log.read_text()
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def seed(w):return nbt(w/'level.dat')['Data']['WorldGenSettings']['seed']
def forced(w):
 p=w/'data/chunks.dat'
 return nbt(p)['data'].get('Forced',[]) if p.exists() else []
assert seed(mother)==12001 and not forced(mother)
SITES=[('obsidian',370,124,5929,86,1991),('glade',-15,40,-234,64,647)]
def area(cx,cz):return {(x,z) for x in range(cx-1,cx+2) for z in range(cz-1,cz+2)}
def bounds(cx,cz):return f'{(cx-1)*16} {(cz-1)*16} {(cx+2)*16-1} {(cz+2)*16-1}'
for _,cx,cz,*_ in SITES:
 for folder in ('region','entities','poi'):
  assert all(read_chunk(mother/folder,x,z) is None for x,z in area(cx,cz)),(folder,cx,cz)
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert mem()>=3670016;case.mkdir();world=case/'Surface61Synthetic'
shutil.copytree(mother,world,ignore=shutil.ignore_patterns('session.lock'))
(case/'libraries').symlink_to(common/'forge-server/libraries')
(case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(jar);(case/'mods/PrivateIndices.jar').symlink_to(obs)
(case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
(case/'eula.txt').write_text('eula=true\n')
(case/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nlevel-name=Surface61Synthetic\nlevel-seed=12001\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
jdk=next((common/'jdk').glob('*/bin/java'));raw=case/'raw.log'
lines=[];guard=threading.Lock();failure=None;active=None;closed=[]
with raw.open('w',encoding='utf8',buffering=1) as f:
 p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','-Driftsurface61qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,errors='replace')
 def read():
  for line in p.stdout:
   with guard:f.write(line);lines.append(line)
 t=threading.Thread(target=read,daemon=True);t.start()
 def send(command):
  with guard:f.write('QA> '+command+'\n')
  p.stdin.write(command+'\n');p.stdin.flush()
 def wait(cond,seconds):
  until=time.monotonic()+seconds
  while time.monotonic()<until and p.poll() is None:
   if mem()<1572864:raise RuntimeError('available below 1.5GiB')
   if cond():return
   time.sleep(.5)
  raise RuntimeError('deadline or JVM exit')
 def seen(rx,after=0):return any(re.search(rx,l) for l in lines[after:])
 try:
  wait(lambda:seen(r'Done \(') and seen(r'S61_(GO|HOLD)'),420)
  assert seen(r'S61_GO possible=55') and not seen(r'S61_HOLD')
  keys=[m.groups() for l in lines if (m:=re.search(r'S61_INDEX (\d+) (\d+) (\S+)',l))]
  assert ('4','3','riftstrata:obsidian_rift') in keys and ('9','80','riftstrata:fluorescent_forest') in keys,keys
  if arm=='B':assert keys==[tuple(row) for row in json.loads((home/'native-A/indices.json').read_text())]
  (case/'indices.json').write_text(json.dumps(keys))
  for label,cx,cz,x,y,z in SITES:
   active=bounds(cx,cz);after=len(lines)
   send('forceload add '+active);wait(lambda:seen(r'Marked .*minecraft:overworld',after),150)
   needed=area(cx,cz);reached=set();end=time.monotonic()+360
   while reached!=needed:
    if time.monotonic()>end or mem()<1572864 or p.poll() is not None:raise RuntimeError('loading '+label)
    for u,v in sorted(needed-reached):send(f'execute if loaded {u*16+8} {y} {v*16+8} run say S61_READY_{label}_{u}_{v}')
    time.sleep(3)
    pat=rf'S61_READY_{label}_(-?\d+)_(-?\d+)'
    reached={tuple(map(int,m.groups())) for l in lines[after:] if (m:=re.search(pat,l))}
   idx=len(lines);send('save-all flush');wait(lambda:seen('Saved the game',idx),180)
   idx=len(lines);send('forceload remove '+active);wait(lambda:seen(r'Unmarked .*minecraft:overworld',idx),120)
   closed.append(label);active=None
 except Exception as exc:failure=repr(exc)
 finally:
  if p.poll() is None:
   if active:send('forceload remove '+active)
   send('stop')
  try:p.wait(timeout=120)
  except subprocess.TimeoutExpired:
   p.terminate();failure='forced termination'
   try:p.wait(timeout=15)
   except subprocess.TimeoutExpired:p.kill();p.wait()
  t.join(5)
dims=sorted({m[1] for l in lines if (m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l))})
receipt=dict(arm=arm,failure=failure,eof=not t.is_alive(),exit=p.returncode,dims=dims,closed=closed,jar=sha(jar),observer=sha(obs),raw=sha(raw))
(case/'receipt.json').write_text(json.dumps(receipt,indent=2))
assert p.returncode==0 and receipt['eof'] and len(dims)==4 and failure is None and closed==['obsidian','glade'],receipt
assert seed(world)==12001 and not forced(world)
exec(compile((home/'surface_cold.py').read_text(),str(home/'surface_cold.py'),'exec'))
