"""Private two-process actual active-investigation shutdown and same UUID cold recovery."""
from pathlib import Path
import argparse,gzip,hashlib,json,math,queue,re,shutil,socket,subprocess,sys,threading,time,uuid,zipfile
p=argparse.ArgumentParser();p.add_argument('--confirmed-slot',action='store_true');p.add_argument('--prod',type=Path,default=Path('/tmp/rift271-firsttrail-veto/PRIVATE-271-B-complete.jar'));p.add_argument('--sha',default='775c2508dcc27d019680bc04596f13844e4095b2c127826d4ba0c3363d6eef58');p.add_argument('--port',type=int,default=25996);a=p.parse_args()
assert a.confirmed_slot and 1024<a.port<65536
D=Path(__file__).resolve().parent;R=Path.cwd();B=D/'build'
base=Path('/tmp/rift271-firsttrail-veto/PRIVATE-271-B-complete.jar');prod=a.prod.resolve();observer=B/'observer-srg.jar';root=D/'world-run';world=root/'Stealth254Synthetic';donor=R/'qa-wildweapon258-rest/run/WildRestSynthetic'
def sha(f):
 with f.open('rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
assert sha(base)=='775c2508dcc27d019680bc04596f13844e4095b2c127826d4ba0c3363d6eef58' and sha(prod)==a.sha and sha(observer)==(B/'observer.sha256').read_text().strip()
# Optional newer exact package is eligible only when all relevant implementation and resources match current stock.
with zipfile.ZipFile(base) as f,zipfile.ZipFile(prod) as g:
 paths=[n for n in f.namelist() if n.startswith('dev/riftstrata/world/stealth/') or n.startswith('dev/riftstrata/world/wildlife/SilentMiner') or 'silent_miner' in n]
 assert paths and all(n in g.namelist() and f.read(n)==g.read(n) for n in paths)
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite,read_chunk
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
(root/'private-miner254.sentinel').write_text(f'MINER254_PRIVATE_UNLOAD\n{world.resolve()}\n12001\n')
(root/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(root/'mods').mkdir();(root/'mods/Riftstrata.jar').symlink_to(prod);(root/'mods/NEVER-SHIP.jar').symlink_to(observer);(root/'eula.txt').write_text('eula=true\n')
(root/'server.properties').write_text(f'level-name=Stealth254Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\ngamemode=survival\nview-distance=3\nsimulation-distance=3\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=-1\n')
def native(arm,entity=None):
 gate();raw=D/f'{arm}.log';assert not raw.exists()
 java=next((R/'qa-common/jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1',f'-Dprivate254.unloadArm={arm}']
 if entity:cmd.append(f'-Dprivate254.minerId={entity}')
 cmd+=['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 events=[];reason=[];launched=time.monotonic();started=False
 with raw.open('x') as f:
  proc=subprocess.Popen(cmd,cwd=root,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1);lock=threading.Lock()
  def send(s):
   with lock:
    if proc.poll() is None:
     try:proc.stdin.write(s+'\n');proc.stdin.flush()
     except OSError:pass
  def stop(why):
   if reason:return
   reason.append(why);send('stop')
  def watchdog():
   while proc.poll() is None:
    if mem()<1572864 or disk()<100*1024**2 or time.monotonic()-launched>180 or (root/'abort.flag').exists():stop('safety');return
    time.sleep(1)
  threading.Thread(target=watchdog,daemon=True).start()
  try:
   for line in proc.stdout:
    f.write(line);f.flush()
    if not started and 'Done (' in line:started=True;send('miner254unload')
    if 'MINER_UNLOAD_' in line or 'STEALTH254_ASSERT' in line:events.append(line.strip());print(line.strip(),flush=True)
    if 'MINER_UNLOAD_HOLD' in line:stop('hold')
    if (arm=='warm' and 'MINER_UNLOAD_WARM_ACTIVE' in line) or (arm=='cold' and 'MINER_UNLOAD_COLD_PASS' in line):stop('observer-terminal')
  finally:
   if proc.poll() is None:stop('finally')
   rc=proc.wait()
 dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())))
 clean=rc==0 and len(dims)==4 and reason==['observer-terminal'] and tree(donor)==before and not any(v for _,v in force(world))
 rec=dict(arm=arm,production_sha=sha(prod),observer_sha=sha(observer),raw_sha=sha(raw),exit=rc,dimensions=dims,stop=reason,donor_unchanged=tree(donor)==before,zero_force=not any(v for _,v in force(world)),clean=clean,events=events)
 (D/f'{arm}-receipt.json').write_text(json.dumps(rec,indent=2)+'\n');return rec
def entity_record(entity,pos):
 # Real disk region read at actual recorded position plus adjacent chunk margin.
 target=uuid.UUID(entity);cx,cz=math.floor(pos[0]/16),math.floor(pos[2]/16)
 found=[]
 for x in range(cx-1,cx+2):
  for z in range(cz-1,cz+2):
   ch=read_chunk(world/'entities',x,z) or {}
   for e in ch.get('Entities',[]):
    arr=e.get('UUID')
    if arr is None:continue
    raw=b''.join((n&0xffffffff).to_bytes(4,'big') for n in arr)
    if uuid.UUID(bytes=raw)==target:found.append(dict(chunk=[x,z],id=e.get('id'),uuid=entity,pos=e.get('Pos'),health=e.get('Health'),tag_keys=sorted(e)))
 assert len(found)==1 and found[0]['id']=='riftstrata:silent_miner' and found[0]['health']>0,found
 return found[0]
warm=native('warm')
assert warm['clean']
m=[s for s in warm['events'] if 'MINER_UNLOAD_WARM_ACTIVE' in s];st=[s for s in warm['events'] if 'MINER_UNLOAD_WARM_STOP' in s]
assert len(m)==len(st)==1 and 'actualActive=true' in st[0] and 'phase=APPROACH' in st[0]
match=re.search(r'uuid=([0-9a-f-]+) pos=\(([^)]+)\)',m[0]);assert match
entity=match[1];pos=tuple(map(float,match[2].split(',')));assert f'uuid={entity}' in st[0]
warm_disk=entity_record(entity,pos);(D/'warm-disk.json').write_text(json.dumps(warm_disk,indent=2)+'\n')
cold=native('cold',entity)
assert cold['clean']
m=[s for s in cold['events'] if 'MINER_UNLOAD_COLD_ID' in s];q=[s for s in cold['events'] if 'MINER_UNLOAD_COLD_PASS' in s]
assert len(m)==len(q)==1 and all(f'uuid={entity}' in s for s in m+q)
match=re.search(r'pos=\(([^)]+)\)',m[0]);assert match
cold_disk=entity_record(entity,tuple(map(float,match[1].split(','))))
(D/'cold-disk.json').write_text(json.dumps(cold_disk,indent=2)+'\n')
print('MINER_UNLOAD_SERIAL_PASS',entity,'warm',warm['raw_sha'],'cold',cold['raw_sha'],'same actual native entity cold disk',flush=True)
