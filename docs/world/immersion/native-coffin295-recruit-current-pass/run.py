"""Single controlled actual positive recruitment on exact stock; no natural claim."""
from pathlib import Path
import argparse,gzip,hashlib,json,re,shutil,socket,subprocess,sys,threading,time
p=argparse.ArgumentParser();p.add_argument('--confirmed-slot',action='store_true');p.add_argument('--port',type=int,default=25998);a=p.parse_args();assert a.confirmed_slot
D=Path(__file__).resolve().parent;R=Path.cwd();B=D/'build'
stock=Path('/tmp/rift-final-production-build/8f4f4d9b9d6a791e559667c99647e45e3472562d9a2401449c72d75d3a35923c/riftstrata-0.20.0-complete.jar')
observer=B/'observer-srg.jar';root=D/'world-run';world=root/'Arena295Synthetic';donor=R/'qa-wildweapon258-rest/run/WildRestSynthetic'
def sha(f):
 with f.open('rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
assert sha(stock)=='54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf' and sha(observer)==(B/'observer.sha256').read_text().strip()
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite
def tree(p):return {str(f.relative_to(p)):sha(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def nbt(f):return nbt_lite(gzip.decompress(f.read_bytes()))
def force(w):return [(str(f.relative_to(w)),nbt(f)['data'].get('Forced',[])) for f in w.rglob('chunks.dat')]
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def disk():return min(shutil.disk_usage(R).free,shutil.disk_usage(D).free)
before=tree(donor);manifest=hashlib.sha256(json.dumps(before,sort_keys=True,separators=(',',':')).encode()).hexdigest()
assert len(before)==26 and manifest=='932eb295ea4272603c7c278e16732107c84be807ad1199f288de20909aef2b3c'
assert nbt(donor/'level.dat')['Data']['WorldGenSettings']['seed']==12001 and not any(v for _,v in force(donor))
def gate(extra=0):
 assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
 for i in range(2):
  m=mem();assert m>=3670016+extra and disk()>=128*1024**2;print('MEM_GATE',m,flush=True);time.sleep(1)
 with socket.socket() as s:s.bind(('127.0.0.1',a.port))
extra=sum(f.stat().st_size for f in donor.rglob('*') if f.is_file())
gate((extra+1023)//1024);assert disk()>=128*1024**2+extra
root.mkdir();shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(world)==before==tree(donor)
(root/'arena295.sentinel').write_text(f'ARENA295_PRIVATE\n{world.resolve()}\n12001\n')
(root/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(root/'mods').mkdir();(root/'mods/Riftstrata.jar').symlink_to(stock);(root/'mods/NEVER-SHIP.jar').symlink_to(observer);(root/'eula.txt').write_text('eula=true\n');(root/'config').mkdir();(root/'config/fml.toml').write_text('versionCheck=false\n')
(root/'server.properties').write_text(f'level-name=Arena295Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\ngamemode=survival\nview-distance=3\nsimulation-distance=3\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=-1\n')
gate();raw=D/'native.log';java=next((R/'qa-common/jdk').glob('jdk-17*/bin/java'))
cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dqa.night293294295=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
events=[];reason=[];launched=time.monotonic()
with raw.open('x') as f:
 proc=subprocess.Popen(cmd,cwd=root,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1);lock=threading.Lock()
 def stop(why):
  with lock:
   if reason or proc.poll() is not None:return
   reason.append(why)
   try:proc.stdin.write('stop\n');proc.stdin.flush()
   except OSError:pass
 def watchdog():
  while proc.poll() is None:
   if mem()<1572864 or disk()<100*1024**2 or time.monotonic()-launched>180 or (root/'abort.flag').exists():stop('safety');return
   time.sleep(1)
 threading.Thread(target=watchdog,daemon=True).start()
 try:
  for line in proc.stdout:
   f.write(line);f.flush()
   if 'ARENA295_' in line:events.append(line.strip());print(line.strip(),flush=True)
   if 'ARENA295_COMPLETE_FOR_STOP' in line:stop('observer-terminal')
 finally:
  if proc.poll() is None:stop('finally')
  rc=proc.wait()
dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())))
clean=rc==0 and len(dims)==4 and reason==['observer-terminal'] and tree(donor)==before and not any(v for _,v in force(world))
actual=[s for s in events if 'ARENA295_PASS nativeCoffin=' in s]
passed=clean and len(actual)==1 and len([s for s in events if 'ARENA295_SPAWN type=' in s])==3 and len([s for s in events if 'ARENA295_SETUP ' in s])==1 and not any('HOLD' in s for s in events)
rec=dict(package=sha(stock),observer=sha(observer),source_sha=sha(D/'Arena295.java'),donor_manifest=manifest,raw_sha=sha(raw),exit=rc,dimensions=dims,stop=reason,donor_unchanged=tree(donor)==before,zero_force=not any(v for _,v in force(world)),clean=clean,passed=passed,events=events,scope='controlled native sterile sky arena, explicit one initial actor positioning, three actual mobs original AI, not natural spawn or full ecology')
(D/'receipt.json').write_text(json.dumps(rec,indent=2)+'\n');print(json.dumps(rec,indent=2),flush=True);raise SystemExit(0 if passed else 2)
