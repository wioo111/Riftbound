from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import argparse,json,queue,re,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument('mode',choices=['warm','cold','legacy']);p.add_argument('arm',choices=['base','fixed'])
p.add_argument('--production',type=Path,required=True);p.add_argument('--sha',required=True)
p.add_argument('--observer',type=Path,required=True);p.add_argument('--observer-sha',required=True)
p.add_argument('--existing',type=Path);p.add_argument('--slot-allocated',action='store_true')
a=p.parse_args()
if not a.slot_allocated:p.error('an active unique native slot is required')
if (a.mode=='warm')!=(a.existing is None):p.error('cold/legacy must reuse a verified saved run')
if a.mode=='legacy' and a.arm!='fixed':p.error('legacy arm uses patched runtime on BASE warm snapshot')
r=Path(__file__).resolve().parent;ws=r.parent.parent
def h(f):return sha256(f.read_bytes()).hexdigest()
def mem():return int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
def gate():
 x=mem();time.sleep(2); y=mem()
 if min(x,y)<4400000:raise SystemExit('HOLD startup memory below 4,400,000 KiB: '+str((x,y)))
 return [x,y]
gate()
prod=a.production.resolve(strict=True);obs=a.observer.resolve(strict=True)
assert h(prod)==a.sha and h(obs)==a.observer_sha
world='BloodClock59Synthetic';stamp=datetime.now(timezone.utc).strftime('%Y%m%d-%H%M%S-%f')
manifest={'productionSHA256':a.sha,'observerSHA256':a.observer_sha,'arm':a.arm,'seed':2029}
if a.mode in ('warm','legacy'):
 tmp=r/'runs'/(stamp+'-'+a.arm+'-'+a.mode);tmp.mkdir(parents=True)
 if a.mode=='warm':
  donor=ws/'close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic'
  skip=shutil.ignore_patterns('playerdata','stats','advancements','session.lock')
 else:
  base=a.existing.resolve(strict=True);assert base.parent==r/'runs' and (base/'warm-clean.json').is_file()
  assert json.loads((base/'manifest.json').read_text())['arm']=='base'
  saved=json.loads((base/'warm-clean.json').read_text())['cold_inputs']
  assert all(h(base/world/name)==digest for name,digest in saved.items())
  donor=base/world;skip=shutil.ignore_patterns('session.lock');manifest['masked_legacy_origin']=h(base/'warm-clean.json')
 shutil.copytree(donor,tmp/world,ignore=skip)
 (tmp/'libraries').symlink_to(ws/'qa-common/forge-server/libraries',target_is_directory=True)
 (tmp/'eula.txt').write_text('eula=true\n')
 (tmp/'server.properties').write_text(f'online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name={world}\nview-distance=4\nsimulation-distance=4\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n')
 mods=tmp/'mods';mods.mkdir();shutil.copyfile(prod,mods/'riftstrata.jar');shutil.copyfile(obs,mods/'observer.jar')
 (tmp/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
else:
 tmp=a.existing.resolve(strict=True);assert tmp.parent==r/'runs'
 assert json.loads((tmp/'manifest.json').read_text())==manifest and (tmp/'warm-clean.json').is_file()
 assert h(tmp/'mods/riftstrata.jar')==a.sha and h(tmp/'mods/observer.jar')==a.observer_sha
 saved=json.loads((tmp/'warm-clean.json').read_text())['cold_inputs']
 assert all(h(tmp/world/name)==digest for name,digest in saved.items())
f=tmp/(a.mode+'-native.log');stop_request=tmp/('request-stop-'+a.mode)
assert not f.exists() and not stop_request.exists()
java=next((ws/'qa-common/jdk').glob('*/bin/java'))
cmd=[str(java),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.bloodclock=true',
 f'-Driftstrata.qa.bloodclock.fixed={str(a.arm=="fixed").lower()}',f'-Driftstrata.qa.bloodclock.mode={a.mode}',
 '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
allowed=gate();print('BLOOD_CLOCK_LAUNCH',tmp,a.mode,manifest,allowed,flush=True)
proc=subprocess.Popen(cmd,cwd=tmp,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def capture():
 with f.open('x') as raw:
  for line in proc.stdout:raw.write(line);raw.flush();q.put(line)
reader=threading.Thread(target=capture,daemon=True);reader.start()
def send(s):proc.stdin.write(s+'\n');proc.stdin.flush()
started=False;result='HOLD without native acceptance';deadline=time.monotonic()+250
try:
 while proc.poll() is None and time.monotonic()<deadline:
  if mem()<1572864:result='HOLD low memory, request normal save';break
  if stop_request.exists():result='HOLD root requested normal stop';break
  try:line=q.get(timeout=.3)
  except queue.Empty:continue
  if 'Done (' in line and not started:send('bloodclocknativeqa');started=True
  if 'BLOOD_CLOCK_NATIVE_CASE' in line:print(line.strip(),flush=True)
  if 'BLOOD_CLOCK_NATIVE_PASS' in line or 'BLOOD_CLOCK_NATIVE_HOLD' in line:result=line.strip();break
  if 'Unknown or incomplete command' in line or 'Exception executing command' in line:result='HOLD fixture command not registered';break
finally:
 if proc.poll() is None:
  send('save-all flush');send('stop')
  try:proc.wait(timeout=130)
  except subprocess.TimeoutExpired:raise SystemExit(f'HOLD normal save still running PID {proc.pid}, no forced kill')
reader.join(6);raw=f.read_text()
dims=set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw))
expected={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
inputs=['level.dat','data/riftstrata_blood_night.dat','playerdata/f9b9d491-4e60-423c-9611-0000000059a7.dat']
saved={name:h(tmp/world/name) for name in inputs if (tmp/world/name).is_file()}
ok=not reader.is_alive() and proc.returncode==0 and 'All dimensions are saved' in raw and 'BLOOD_CLOCK_NATIVE_PASS' in result and 'BLOOD_CLOCK_NATIVE_HOLD' not in raw and expected<=dims and len(saved)==len(inputs)
summary=dict(dimensions=sorted(dims),cold_inputs=saved,EOF=not reader.is_alive(),exit=proc.returncode,passed=ok,log_SHA256=h(f),result=result)
if ok:(tmp/(a.mode+'-clean.json')).write_text(json.dumps(summary,indent=2)+'\n')
print('BLOOD_CLOCK_EXIT',json.dumps(summary),flush=True)
raise SystemExit(0 if ok else 2)
