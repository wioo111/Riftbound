"""Private exact Forge worldgen diagnostics: no /place, never edits source save."""
import hashlib,json,re,shutil,subprocess,sys,threading,time,zipfile,copy
from pathlib import Path
d=Path(__file__).resolve().parent
tool=Path('/workspace/scratch/8b668d397669/qa-common')
source=d/('natural-scout-'+sys.argv[1])
receipt=json.loads((source/'receipt.json').read_bytes())
assert receipt['eof'] and receipt['exit']==0 and receipt['dims']==4,'source must be shut down'
archive=source/'FanWorld'
jar=(d/'stale-light'/'fallback-fan-route-NEVER-SHIP.jar' if receipt.get('variant')=='stale-light' else d/'fan-route-NEVER-SHIP.jar')
assert jar.is_file()
cold=json.loads((source/'cold.json').read_bytes())
results=[]
for hit in cold['hits']:
 if hit['variant']!='fan' or hit['geometry_status']!=0: continue
 a=subprocess.run([sys.executable,str(d/'fan-route-cold.py'),str(archive),*[str(hit[k]) for k in ('x','y','z','facing')]],text=True,capture_output=True)
 if a.returncode==0:results.append((hit,json.loads(a.stdout)))
assert results,'No strict saved FULL fan with a conservative flat reciprocal route'
hit,route=results[0]
points=route['route'];anchor=hit['geometry']['anchor']
seed=hit['geometry']['seed'];assert seed==2029
coords=';'.join(','.join(map(str,r)) for r in points)
xyza=','.join(map(str,anchor))
cx=min(r[0] for r in points)>>4;cz=min(r[2] for r in points)>>4
CX=max(r[0] for r in points)>>4;CZ=max(r[2] for r in points)>>4
bounds=f'{cx*16} {cz*16} {CX*16+15} {CZ*16+15}'

def available():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert available()>=3670016,'startup RAM minimum 3.5GiB'
assert re.fullmatch(r'[a-zA-Z0-9_-]{1,27}',sys.argv[1])
case=d/('natural-route-'+sys.argv[1]);case.mkdir()
(case/'planned.json').write_text(json.dumps({'geometry':hit['geometry'],'route':route},indent=2))
shutil.copytree(archive,case/'FanWorld',ignore=shutil.ignore_patterns('session.lock'))
(case/'archive-source.txt').write_text(str(archive)+'\n')
(case/'libraries').symlink_to(tool/'forge-server/libraries')
(case/'mods').mkdir();(case/'mods'/'Riftstrata-EXACT-NATIVE-OBSERVER.jar').symlink_to(jar)
(case/'eula.txt').write_text('eula=true\n')
(case/'config').mkdir();(case/'config'/'fml.toml').write_text('versionCheck=false\n')
(case/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26651\nlevel-seed=2029\nlevel-name=FanWorld\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nenable-query=false\n')
j=next((tool/'jdk').glob('*/bin/java'))
raw=case/'raw.log';lines=[];active=None;closed=[];failure=None;snapshots=[]
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
with raw.open('w',buffering=1) as f:
 proc=subprocess.Popen([str(j),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','-Dqa.fan.route=true',f'-Dqa.fan.seed={seed}',f'-Dqa.fan.anchor={xyza}',f'-Dqa.fan.points={coords}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
 def read():
  for l in proc.stdout:f.write(l);lines.append(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def send(c):
  f.write('QA> '+c+'\n');proc.stdin.write(c+'\n');proc.stdin.flush()
 def wait(fun,n):
  deadline=time.monotonic()+n
  while time.monotonic()<deadline and proc.poll() is None:
   if available()<1572864:raise RuntimeError('available<1.5GiB; safe STOP')
   hit=fun()
   if hit:return hit
   time.sleep(.55)
  raise RuntimeError('timeout or not running '+str(proc.poll()))
 def grep(q):return next((l for l in lines if re.search(q,l)),None)
 def seen(wanted):
  st=set()
  for line in lines:
   m=re.search(r'QA_FAN_NATIVE_FULL (-?\d+),(-?\d+) new=true',line)
   if m:
    pt=tuple(map(int,m.groups()))
    if pt in wanted:st.add(pt)
  return st
 try:
  wait(lambda:grep(r'Done \(.+\)! For help'),420)
  active=bounds;send('forceload add '+bounds)
  outcome=wait(lambda:grep(r'QA_FAN_ROUTE_(PASS|HOLD)'),100)
  assert 'QA_FAN_ROUTE_PASS' in outcome,outcome
  send('forceload remove '+bounds)
  q=rf'Unmarked (?:chunk \[[-0-9]+, [-0-9]+\]|\[[-0-9]+, [-0-9]+\] chunks) in minecraft:overworld'
  wait(lambda:grep(q),30)
  closed.append([cx,cz,CX,CZ]);active=None
  snapshots.append(dict(outcome=outcome.strip()))
 except (RuntimeError,OSError,AssertionError) as exc:failure=repr(exc)
 finally:
  if proc.poll() is None:
   if active:send('forceload remove '+active)
   send('stop')
  try:proc.wait(timeout=105)
  except subprocess.TimeoutExpired:
   proc.terminate();failure='owned JVM force stopped'
   try:proc.wait(timeout=15)
   except subprocess.TimeoutExpired:proc.kill();proc.wait()
  t.join(5)
receipt=dict(exit=proc.returncode,eof=not t.is_alive(),closed=closed,snapshots=snapshots,failure=failure,
             index=[l.strip() for l in lines if 'QA_FAN_ROUTE' in l],
             dims=len({m[1] for l in lines if(m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l))}),
             jar=sha(jar),raw_sha=sha(raw))
(case/'receipt.json').write_text(json.dumps(receipt,indent=2))
print(json.dumps(receipt,indent=2))
assert not failure and proc.returncode==0 and receipt['eof'] and receipt['dims']==4 and len(closed)==1
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
import gzip
from collect_saved_population import nbt_lite
saved_data=(case/'FanWorld'/'data')
p=saved_data/'riftstrata_wayfinding_directory.dat'
rows=nbt_lite(gzip.decompress(p.read_bytes()))['data']['Entries']
x,y,z=anchor
packed=(x&0x3ffffff)<<38|(z&0x3ffffff)<<12|(y&0xfff)
if packed>=2**63:packed-=2**64
cert=[row for row in rows if row['Target']=='riftstrata:crystal_cavern' and row['Anchor']==packed and not row['Ruined']]
assert len(cert)==1 and cert[0]['Evidence']=='verified_crystal_mouth',cert
p=saved_data/'chunks.dat'
assert not p.exists() or not nbt_lite(gzip.decompress(p.read_bytes()))['data'].get('Forced',[])
(case/'cold.json').write_text(json.dumps(dict(cold_witness=cert,forced=0),indent=2))
print((case/'cold.json').read_text())
