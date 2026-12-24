"""Private old official natural generation and exact current converted-old native button disproof. No launch without exclusive root lease."""
from pathlib import Path
import argparse,hashlib,json,gzip,re,shutil,socket,subprocess,time,queue,threading,sys,fcntl
from zipfile import ZipFile
D=Path(__file__).resolve().parent; W=Path('/workspace/scratch/8b668d397669')
p=argparse.ArgumentParser();p.add_argument('action',choices=('stage','run'));p.add_argument('mode',choices=('old','current'));p.add_argument('--slot',required=True,choices=('root-alone-3670016',));a=p.parse_args()
OLD=W/'close-crafts/offline-build/frozen-history-9c46ddda/artifacts/riftbound-0.12.0-complete.jar';NEW=Path('/tmp/rift107-button-echo-r2/PRIVATE-107-B-complete.jar');OB=D/'NEVER-SHIP-Observer.jar'
H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert H(OLD)=='10935785719739f890c215ed6c6ff909d0532041239a3f2b5e34f74cb91ddd06';assert H(NEW)=='afefe4e0d21e3dfabdf6c1e855fcfde97cfc5d3a87251ad2046fcccdf7464af0'
assert H(OB)==(D/'observer.sha256').read_text().strip() and H(D/'RailButton107.java')==(D/'source.sha256').read_text().strip()
with ZipFile(OLD) as z:
 assert 'modId="riftbound"' in z.read('META-INF/mods.toml').decode() and 'version="0.12.0"' in z.read('META-INF/mods.toml').decode()
 assert json.loads(z.read('data/riftbound/worldgen/template_pool/ancient/start.json'))['elements'][0]['element']['location']=='riftbound:ancient/waystation'
jar=OLD if a.mode=='old' else NEW
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'));from collect_saved_population import nbt_lite,read_chunk,palette
sys.path.insert(0,str(W/'qa-repo/tools/authoring'));from migrate_save_copy import migrate
from verify_save_registry import check as check_registry
r1=Path('/tmp/rift107-old-natural/old');r1world=r1/'RailOld107Synthetic';oldrun=D/'old';oldworld=oldrun/'RailOld107Synthetic';run=D/a.mode;world=run/'RailOld107Synthetic';port=25998 if a.mode=='old' else 25999
def tree(w):
 d={}
 for f in sorted(w.rglob('*')):
  assert not f.is_symlink()
  if f.is_file() and f.name!='session.lock':d[f.relative_to(w).as_posix()]=H(f)
 return d
r1rec=json.loads((r1/'terminal.json').read_text());assert H(r1/'terminal.json')=='565597158abce4ef6b13a74f00cab48c9294b94240a3ac574feb474fe5f6c144' and H(r1/'native.log')=='653b451523096b5010c0c50a725421a3baba6b1b13efbaf100c028485e150813'
assert r1rec['exit']==0 and r1rec['eof'] and r1rec['dimensions']==3 and not r1rec['passed'] and any('ordinary survival standing actual floor' in v for v in r1rec['markers']) and any('RAIL107_READY native old start=' in v for v in r1rec['markers'])
r1pin=tree(r1world);assert len(r1pin)==32 and r1pin==r1rec['world_after']
old_actor='playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea108.dat';fresh_actor='playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea109.dat'
assert old_actor in r1pin and fresh_actor not in r1pin
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def gate(extra=0):
 x=mem();time.sleep(2);y=mem();assert min(x,y)>=3670016+(extra+1023)//1024,('sole gate',x,y,extra)
 for proc in Path('/proc').iterdir():
  if proc.name.isdigit():
   try:assert (proc/'comm').read_text().strip() not in ('java','javaw','Xorg'),'sole heavy process guard'
   except (FileNotFoundError,PermissionError,ProcessLookupError):pass
 return (x,y)
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def snapshot(w,ns):
 c=read_chunk(w/'region',0,191);assert c['Status']=='minecraft:full'
 q=c['structures']['starts'][ns+':ancient_waystation'];assert q['id']==ns+':ancient_waystation';children=q['Children'];root=children[0]
 assert (root['PosX'],root['PosY'],root['PosZ'],root['rotation'],root['pool_element']['location'])==(0,98,3056,'NONE',ns+':ancient/waystation')
 assert root['BB']==[0,98,3056,24,122,3070]
 def block(p):
  x,y,z=p;sec=next(a for a in c['sections'] if a['Y']==y//16);return palette(sec['block_states'],(y%16)*256+(z%16)*16+x%16,4)
 states={str(p):block(p) for p in [(2,98,3064),(2,99,3064),(2,100,3064),(3,98,3065)]}
 assert states[str((2,98,3064))]['Name']=='minecraft:deepslate_tiles'
 assert states[str((2,99,3064))]['Name']=='minecraft:stone'
 assert states[str((2,100,3064))]['Name']=='minecraft:stone_button' and states[str((2,100,3064))]['Properties']['powered']=='false'
 player=nbt(w/'playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea109.dat')
 assert player['Health']>=9 and player['playerGameType']==0 and player['Inventory']==[] and player['Dimension']=='minecraft:overworld'
 assert all(abs(x-y)<.06 for x,y in zip(player['Pos'],[3.5,99,3065.5]))
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  f=w/dim/'data/chunks.dat';assert not f.exists() or not nbt(f)['data'].get('Forced',[])
 return dict(pieces=[dict(id=p['pool_element']['location'].replace(ns+':','riftstrata:'),bb=p['BB'],rotation=p['rotation']) for p in children],states=states,player={k:player[k] for k in ('UUID','Pos','Inventory','Health','playerGameType')})
if a.action=='stage':
 assert not run.exists()
 extra=0;before={}
 if a.mode=='old':before=r1pin;extra=sum(f.stat().st_size for f in r1world.rglob('*') if f.is_file())
 if a.mode=='current':
  t=json.loads((oldrun/'terminal.json').read_text());assert t['passed'] and t['exit']==0 and t['eof'] and t['dimensions']==3 and t['raw_sha']==H(oldrun/'native.log')
  before=tree(oldworld);assert before==t['world_after'];extra=sum(f.stat().st_size for f in oldworld.rglob('*') if f.is_file())
 gate(extra)
 assert shutil.disk_usage(D).free>=128*1024**2+extra and shutil.disk_usage(W).free>=128*1024**2
 run.mkdir()
 if a.mode=='old':
  with (r1world/'session.lock').open('rb') as lock:
   fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
   shutil.copytree(r1world,world,ignore=shutil.ignore_patterns('session.lock'))
   assert tree(world)==tree(r1world)==r1pin
   player=nbt(world/'playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea108.dat')
   assert player['Pos']==[3.5,98.96875,3065.5] and player['OnGround']==0 and player['playerGameType']==0 and player['Inventory']==[]
   assert player['abilities']['mayfly']==player['abilities']['flying']==player['abilities']['invulnerable']==player['abilities']['instabuild']==0
   c=read_chunk(world/'region',0,191);assert c['Status']=='minecraft:full'
   root=c['structures']['starts']['riftbound:ancient_waystation']['Children'][0];assert root['BB']==[0,98,3056,24,122,3070] and root['pool_element']['location']=='riftbound:ancient/waystation'
   for x,y,z,expected in [(3,98,3065,'minecraft:deepslate_tiles'),(2,98,3064,'minecraft:deepslate_tiles'),(2,99,3064,'minecraft:air'),(2,100,3064,'minecraft:air')]:
    sec=next(v for v in c['sections'] if v['Y']==y//16);assert palette(sec['block_states'],(y%16)*256+(z%16)*16+x%16,4)['Name']==expected
 if a.mode=='current':
  assert tree(oldworld).get(old_actor)==r1pin[old_actor] and (oldworld/fresh_actor).is_file()
  with (oldworld/'session.lock').open('rb') as lock:
   fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
   oldstate=snapshot(oldworld,'riftbound')
   conv=migrate(oldworld,world,'riftbound')
   converted=snapshot(world,'riftstrata');assert oldstate==converted
   assert tree(oldworld)==before
   report=check_registry(oldworld,world,'riftbound')
   (run/'offline-conversion.json').write_text(json.dumps(dict(conversion=conv,registry=report,old=oldstate,converted=converted,source_untouched=True),indent=2)+'\n')
 (run/'mods').mkdir();(run/'mods/Production.jar').symlink_to(jar);(run/'mods/Observer.jar').symlink_to(OB)
 (run/'libraries').symlink_to(W/'qa-common/forge-server/libraries');(run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n');(run/'eula.txt').write_text('eula=true\n')
 (run/'server.properties').write_text('server-ip=127.0.0.1\nserver-port='+str(port)+'\nonline-mode=false\nlevel-name=RailOld107Synthetic\nlevel-seed=12001\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\nenable-rcon=false\nenable-query=false\ndifficulty=easy\nmax-tick-time=180000\n')
 (run/'input.json').write_text(json.dumps(dict(package=H(jar),observer=H(OB),source=before,staged=tree(world) if world.exists() else {}),indent=2)+'\n')
 print('STAGED',a.mode,'no game launched');raise SystemExit
r=json.loads((run/'input.json').read_text());assert r['package']==H(jar)==H(run/'mods/Production.jar') and r['observer']==H(OB)==H(run/'mods/Observer.jar')
if a.mode=='old':assert tree(world)==r['staged']==r['source']==r1pin==tree(r1world)
else:assert tree(world)==r['staged'] and tree(oldworld)==r['source']
startup=gate()
with socket.socket() as sk:sk.bind(('127.0.0.1',port))
log=run/'native.log';assert not log.exists()
J=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
cmd=[str(J),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.rail107=true',f'-Driftstrata.qa.rail107.old={str(a.mode=="old").lower()}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('ARMED',a.mode,startup,flush=True)
q=queue.Queue();proc=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
def read():
 try:
  for line in proc.stdout:q.put(line)
 finally:q.put(None)
threading.Thread(target=read,daemon=True).start()
def send(c):
 try:proc.stdin.write(c+'\n');proc.stdin.flush()
 except BrokenPipeError:pass
marks=[];dims=set();eof=False;stop=None;sent=False;born=time.monotonic();deadline=420
with log.open('x') as f:
 while True:
  try:line=q.get(timeout=.5)
  except queue.Empty:line=''
  if line is None:eof=True;break
  if line:
   f.write(line);f.flush()
   if 'Done (' in line and not sent:send('rail107qa');sent=True
   dm=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
   if dm:dims.add(dm[1])
   if 'RAIL107_' in line:marks.append(line.strip());print(line.strip(),flush=True)
  if stop is None and (any(k in line for k in ('RAIL107_OLD_GENERATED_PASS','RAIL107_OLD_CURRENT_PASS','RAIL107_HOLD','Unknown or incomplete command','Exception executing command')) or mem()<1572864 or time.monotonic()-born>deadline):
   send('save-all flush');send('stop');stop=time.monotonic()
  if stop and time.monotonic()-stop>150 and proc.poll() is None:raise SystemExit(f'HOLD owned process pending graceful save, slot NOT released PID={proc.pid}')
code=proc.wait();positive='RAIL107_OLD_GENERATED_PASS' if a.mode=='old' else 'RAIL107_OLD_CURRENT_PASS'
match=any(positive in x for x in marks) and not any('RAIL107_HOLD' in x for x in marks) and len(dims)==(3 if a.mode=='old' else 4)
untouched=tree(r1world)==r1pin and (a.mode=='old' or tree(oldworld)==r['source'])
if a.mode=='old':untouched=untouched and tree(world).get(old_actor)==r1pin[old_actor]
else:untouched=untouched and tree(world).get(old_actor)==r['staged'].get(old_actor)
receipt=dict(mode=a.mode,passed=bool(match and untouched and eof and code==0),exit=code,eof=eof,dimensions=len(dims),source_untouched=untouched,package=H(jar),observer=H(OB),raw_sha=H(log),world_after=tree(world) if code==0 and eof and world.exists() else {},markers=marks)
(run/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n')
if receipt['passed']:
 stat=snapshot(world,'riftbound' if a.mode=='old' else 'riftstrata')
 if a.mode=='current':
  offline=json.loads((run/'offline-conversion.json').read_text());assert stat['pieces']==offline['converted']['pieces'] and stat['states']==offline['converted']['states'] and stat['player']['UUID']==offline['converted']['player']['UUID']
  # Strict separate compatibility evidence; no registry change claim if actual old IDs not preserved.
  from verify_save_registry import registry_maps,convert_key
  prior=registry_maps(oldworld);after=registry_maps(world)
  missing=[(k,convert_key(n,'riftbound')) for k,v in prior.items() for n in v if convert_key(n,'riftbound') not in after.get(k,{})]
  shifts=[(k,convert_key(n,'riftbound'),i,after[k][convert_key(n,'riftbound')]) for k,v in prior.items() for n,i in v.items() if convert_key(n,'riftbound') in after.get(k,{}) and after[k][convert_key(n,'riftbound')]!=i]
  stat['registry_after']={'old_total':sum(map(len,prior.values())),'missing':missing,'numeric_shifts':shifts}
  # Preserve a runtime PASS separately from any independently detected migration problem.
  if missing or shifts:
   receipt['native_button_pass']=True;receipt['passed']=False;receipt['registry_compatibility_hold']=stat['registry_after']
   (run/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n')
 (run/'independent-cold.json').write_text(json.dumps(stat,indent=2)+'\n')
print({k:receipt[k] for k in ('passed','exit','eof','dimensions','raw_sha')},flush=True)
raise SystemExit(0 if receipt['passed'] else 2)
