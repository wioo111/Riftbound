"""Private fresh-seed Forge generation A/B; no structure placement, one process."""
import subprocess,sys,time,threading,json,hashlib,re,os
from pathlib import Path
d=Path(__file__).resolve().parent; common=d.parent/'qa-common'
arm=sys.argv[1];assert arm in ('A','B')
case=d/('native-'+arm)
jar=d.parent/'qa-integrated-20261223/offline-a70d958e-full/riftstrata-0.19.1-candidate-complete.jar' if arm=='A' else d/'PRIVATE-palace-B.jar'
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert mem()>3670016
case.mkdir()
(case/'libraries').symlink_to(common/'forge-server/libraries')
(case/'mods').mkdir();(case/'mods'/'Riftstrata.jar').symlink_to(jar)
(case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
(case/'eula.txt').write_text('eula=true\n');(case/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26652\nlevel-name=PalaceSynthetic\nlevel-seed=2029\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
jdk=next((common/'jdk').glob('*/bin/java'))
raw=case/'raw.log';lines=[];failure=None;active=False
with raw.open('w',buffering=1) as f:
 p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
 def read():
  for l in p.stdout:f.write(l);lines.append(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def send(c):f.write('QA> '+c+'\n');p.stdin.write(c+'\n');p.stdin.flush()
 def wait(cond,seconds):
  until=time.monotonic()+seconds
  while time.monotonic()<until and p.poll() is None:
   if mem()<1572864:raise RuntimeError('memory guard')
   if cond():return
   time.sleep(.4)
  raise RuntimeError('deadline or JVM exit')
 try:
  wait(lambda:any('Done (' in x for x in lines),420)
  send('forceload add -2720 -2480 -2641 -2417');active=True
  wait(lambda:any('Marked [' in x for x in lines),30)
  wanted={(x,z) for x in range(-170,-165) for z in range(-155,-151)}
  ready=set();until=time.monotonic()+180
  while ready!=wanted:
   if time.monotonic()>until or mem()<1572864:raise RuntimeError('FULL visibility wait')
   for x,z in sorted(wanted-ready):
    send(f'execute if loaded {x*16+8} 50 {z*16+8} run say PALACE_READY_{x}_{z}')
   time.sleep(3)
   for line in lines:
    if line.startswith('QA>'):continue
    m=re.search(r'PALACE_READY_(-?\d+)_(-?\d+)',line)
    if m:ready.add(tuple(map(int,m.groups())))
  # Let the natural fluids settle briefly, while no players inhabit this disposable world.
  time.sleep(4)
  send('save-all flush');wait(lambda:any('Saved the game' in x for x in lines),60)
 except (RuntimeError,OSError,AssertionError) as e:failure=repr(e)
 finally:
  if p.poll() is None:
   if active:send('forceload remove -2720 -2480 -2641 -2417')
   send('stop')
  try:p.wait(timeout=120)
  except subprocess.TimeoutExpired:
   p.terminate();failure='owned JVM forced stop';p.wait(timeout=20)
  t.join(10)
receipt={'arm':arm,'exit':p.returncode,'eof':not t.is_alive(),'failure':failure,'candidate':hashlib.sha256(jar.read_bytes()).hexdigest(),'raw':hashlib.sha256(raw.read_bytes()).hexdigest(),'four_dims':any('All dimensions are saved' in x for x in lines)}
(case/'receipt.json').write_text(json.dumps(receipt,indent=2));print(receipt)
assert receipt['exit']==0 and receipt['eof'] and not failure and receipt['four_dims']
sys.path.insert(0,str(d.parent/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk
root=case/'PalaceSynthetic';chunks={}
for x in range(-170,-165):
 for z in range(-155,-151):
  c=read_chunk(root/'region',x,z);assert c and c['Status'] in ('full','minecraft:full'),(x,z)
  chunks[f'{x},{z}']=c
start=chunks['-168,-154'].get('structures',{}).get('starts',{}).get('riftstrata:expansion_sunken_palace')
def jsonsafe(x): return x.hex() if isinstance(x,bytes) else str(x)
(case/'cold.json').write_text(json.dumps({'full':len(chunks),'start':start},indent=2,default=jsonsafe))
print('actual FULL',len(chunks),'native start',start is not None and start.get('id')!='INVALID')
assert bool(start and start.get('id')!='INVALID')==(arm=='B')
