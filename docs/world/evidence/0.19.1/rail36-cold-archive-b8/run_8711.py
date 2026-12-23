from pathlib import Path
import subprocess, hashlib, sys, queue, threading, time, shutil, re, socket
here=Path(__file__).resolve().parent
shared=Path('/workspace/scratch/8b668d397669')
jar=shared/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
java=shared/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
observer=here/'NEVER-SHIP-Rail36ColdArchive.jar'
run=here/('native-rail36-'+sys.argv[1])
assert len(sys.argv)==3 and sys.argv[2] in ("--check","--root-approved")
jar=shared/"qa-integrated-20261223/offline-8711bfb3-full/riftstrata-0.19.1-candidate-complete.jar"
source=shared/"qa-railcurrent/run/RailCurrentSynthetic"
sha=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
assert sha(jar)=="b8a8af496813d41cbafeb87b3e4330a74abb2bc1f49d2d9c9af87ffafbbedcbb"
assert sha(source/"level.dat")=="ac9713821103773ccd1225f7b3f9e841df7318ecd7780d02992d70d0feb0ed9f"
assert sha(jar.parent/"mapped.jar")=="ef1932f721de053b60b857742800cd4becc4c5cb2303eb31798c84edd2c134d7"
if sys.argv[2]!="--check":assert sha(observer)==(here/"observer.sha256").read_text().split()[0]
def world_manifest():
 return {str(p.relative_to(source)):sha(p) for p in source.rglob("*") if p.is_file() and p.name!="session.lock"}
def receipt(manifest):return hashlib.sha256(repr(sorted(manifest.items())).encode()).hexdigest()
original=world_manifest()
assert receipt(original)==(here/"donor.sha256").read_text().strip()
from read_entity import nbt,scan
import zlib
with (source/'region/r.0.5.mca').open('rb') as f:
 f.seek(4*(1+32*(191%32))); o=int.from_bytes(f.read(3),'big')
 assert o>0; f.seek(o*4096); length=int.from_bytes(f.read(4),'big');assert f.read(1)==b'\x02'
 ch=nbt(zlib.decompress(f.read(length-1)))
 assert ch['Status']=='minecraft:full'
 [barrel]=[b for b in ch['block_entities'] if (b['x'],b['y'],b['z'])==(22,99,3063)]
 assert barrel['id']=='minecraft:barrel' and barrel['LootTable']=='riftstrata:chests/ancient/archive' and 'Items' not in barrel
[cold_cart]=scan(source/'entities','4dfbaca5-c2e1-4b85-969f-67d8e2a7e0ce')
assert cold_cart['id']=='minecraft:minecart' and cold_cart['Pos'][0]<3
print('GENUINE_INPUT cold cart',cold_cart,'untouched barrel',barrel,'full donor',len(original),receipt(original),flush=True)
if sys.argv[2]=='--check':sys.exit(0)
avail=lambda:int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
for _ in range(2):
 assert avail()>=4400000,'memory guard'
 time.sleep(1)
with socket.socket() as s:s.bind(('127.0.0.1',25742))
run.mkdir();(run/'libraries').symlink_to(shared/'qa-common/forge-server/libraries',target_is_directory=True)
shutil.copytree(source,run/"Route271",ignore=shutil.ignore_patterns("session.lock"))
(run/'mods').mkdir()
for f in (jar,observer):shutil.copy2(f,run/'mods'/f.name)
(run/'eula.txt').write_text('eula=true\n')
(run/'server.properties').write_text('level-seed=12001\nlevel-name=Route271\nserver-ip=127.0.0.1\nserver-port=25742\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\nenable-status=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nmax-tick-time=180000\n')
(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
print('PIN',hashlib.sha256(jar.read_bytes()).hexdigest(),hashlib.sha256(observer.read_bytes()).hexdigest(),flush=True)
p=subprocess.Popen([java,'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','-Driftstrata.qa.rail36=true', '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def reader():
 for line in p.stdout:q.put(line)
 q.put(None)
threading.Thread(target=reader,daemon=True).start()
t=time.monotonic();started=stopped=passed=eof=forced=False;saves=set()
def cmd(x):p.stdin.write(x+'\n');p.stdin.flush()
with (run/'terminal.raw.log').open('x') as f:
 while True:
  if (avail()<1536*1024 or time.monotonic()-t>420) and not stopped: cmd('stop');stopped=True
  if time.monotonic()-t>550 and p.poll() is None:forced=True;p.terminate();break
  try:x=q.get(timeout=1)
  except queue.Empty:continue
  if x is None:eof=True;break
  f.write(x);f.flush()
  if 'Done (' in x and not started:cmd('rail36qa');started=True
  if 'RAIL36_' in x:print(x.strip(),flush=True)
  if 'RAIL36_END' in x and not stopped:
   passed='RAIL36_END PASS' in x;cmd('save-all flush');cmd('stop');stopped=True
  m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",x)
  if m:saves.add(m[1])
rc=p.wait(timeout=20)
assert original==world_manifest(),"HOLD: frozen donor diverged"
print('DONOR_UNCHANGED',len(original),hashlib.sha256(repr(sorted(original.items())).encode()).hexdigest(),flush=True)
print('TERMINAL' ,dict(passed=passed,rc=rc,eof=eof,dimensions=sorted(saves)),flush=True)
valid=saves=={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
import json
out=dict(passed=passed and eof and rc==0 and not forced and valid,rc=rc,eof=eof,forced=forced,dimensions=sorted(saves),donor=receipt(original),production=sha(jar),observer=sha(observer))
(run/'terminal.json').write_text(json.dumps(out,indent=2)+'\n')
sys.exit(0 if out['passed'] else 2)
