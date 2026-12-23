"""Private integration-only Forge smoke. Explicit slot; never launches more than one JVM."""
from pathlib import Path
import argparse,hashlib,json,queue,re,shutil,socket,subprocess,threading,time,zipfile
p=argparse.ArgumentParser()
p.add_argument('production',type=Path); p.add_argument('production_sha')
p.add_argument('build',type=Path);p.add_argument('run',type=Path)
p.add_argument('--port',type=int,required=True);p.add_argument('--slot',choices=['root-assigned'],required=True)
a=p.parse_args(); d=Path(__file__).resolve().parent; w=d.parents[1]
prod=a.production.resolve(strict=True); b=a.build.resolve(strict=True); r=a.run.resolve()
assert b.is_relative_to(d) and r.is_relative_to(d) and b!=r and not r.exists()
obs=b/'NEVER-SHIP-CRAFTS280-OBSERVER.jar'; receipt=json.loads((b/'receipt.json').read_text())
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
assert H(prod)==a.production_sha==receipt['production_sha'] and H(obs)==receipt['observer_sha']
expected=(d/'expected-105.txt').read_text().splitlines()
assert H(d/'expected-105.txt')==receipt['expected_sha'] and len(expected)==receipt['expected_count']==105
assert H(d/'FinalRecipes.java')==receipt['source_sha']
with zipfile.ZipFile(prod) as z: assert z.testzip() is None and not any(n.startswith('privateqa/') for n in z.namelist())
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate():
 first=mem();time.sleep(2);second=mem()
 assert min(first,second)>=4400000,('HOLD startup precheck; no JVM',first,second)
 return first,second
gate()
with socket.socket() as sock: sock.bind(('127.0.0.1',a.port))
r.mkdir();(r/'mods').mkdir();(r/'config').mkdir()
for q in (prod,obs):shutil.copy2(q,r/'mods'/q.name)
(r/'libraries').symlink_to(w/'qa-common/forge-server/libraries',target_is_directory=True)
(r/'eula.txt').write_text('eula=true\n');(r/'config/fml.toml').write_text('versionCheck=false\n')
(r/'server.properties').write_text(f'level-name=Crafts280FinalSynthetic\nlevel-seed=2029\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=true\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\nmax-tick-time=180000\n')
startup=gate()
with (r/'launch-reserved').open('x') as q:q.write(str(startup)+'\n')
assert {q.name:H(q) for q in (r/'mods').iterdir()}=={prod.name:a.production_sha,obs.name:receipt['observer_sha']}
print('CRAFTS280_NATIVE_START',r,startup,flush=True)
java=w/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
cmd=[str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Driftstrata.private.crafts280=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
proc=subprocess.Popen(cmd,cwd=r,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
lines=queue.Queue()
def pump():
 for line in proc.stdout:lines.put(line)
 lines.put(None)
threading.Thread(target=pump,daemon=True).start()
started=time.monotonic();stop=None;eof=False;zeros=False;dims=set();rows=[];passed=False;holds=[]
raw=r/'terminal.raw.log'
with raw.open('x') as writer:
 def request(reason):
  global stop
  if stop is not None:return
  stop=time.monotonic();writer.write('STOP_REQUEST '+reason+'\n'); writer.flush()
  if proc.poll() is None:
   try:proc.stdin.write('forceload query\nsave-all flush\nstop\n');proc.stdin.flush()
   except BrokenPipeError:pass
 while True:
  if stop is None and (mem()<1572864 or time.monotonic()-started>270 or (r/'request-stop').exists()):
   request('runtime safety gate, timeout or operator request')
  if stop is not None and time.monotonic()-stop>120:
   if proc.poll() is None:raise SystemExit(f'HOLD normal save still running, slot not released (pid {proc.pid})')
   break
  try:line=lines.get(timeout=.45)
  except queue.Empty:continue
  if line is None:eof=True;break
  writer.write(line);writer.flush()
  if 'No force loaded chunks' in line or 'No chunks are force loaded' in line:zeros=True
  if 'PRIVATE_CRAFTS280_RECIPE ' in line:rows.append(line.split('PRIVATE_CRAFTS280_RECIPE ',1)[1].strip())
  if 'PRIVATE_CRAFTS280_PASS approved-loaded-recipe-metadata=105' in line:passed=True
  if 'PRIVATE_CRAFTS280_HOLD ' in line:holds.append(line.strip().split('PRIVATE_CRAFTS280_HOLD ',1)[1])
  if 'PRIVATE_CRAFTS280_STOP_READY' in line:request('completed metadata observer')
  if match:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line):dims.add(match[1])
exit_code=proc.wait(timeout=20)
final=dict(production_sha=H(prod),observer_sha=H(obs),source_commit=receipt['source_commit'],expected_count=105,
 loaded_count=len(rows),matched=rows==expected,passed_marker=passed,holds=holds,startup_kib=startup,dimensions=sorted(dims),no_forceload=zeros,
 eof=eof,exit=exit_code,raw_sha=H(raw),scope='Actual Forge recipe loading, serializers, product metadata/count. No station, recipe unlock, brewing or interaction execution.')
(r/'receipt.json').write_text(json.dumps(final,indent=2)+'\n');print(json.dumps(final))
raise SystemExit(0 if exit_code==0 and eof and zeros and len(dims)==4 and passed and not holds and rows==expected else 2)
