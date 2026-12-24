import argparse,gzip,hashlib,json,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
R=Path.cwd();D=Path(__file__).resolve().parent;T=Path('/tmp/rift254-miner-recovery')
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite
P=argparse.ArgumentParser();P.add_argument('arm',choices=['base','fixed']);P.add_argument('--prod',required=True,type=Path);P.add_argument('--sha',required=True);P.add_argument('--observer-sha',required=True);P.add_argument('--trial',default='r1');P.add_argument('--port',type=int,default=26972);P.add_argument('--confirmed-slot',action='store_true');P.add_argument('--base-continuation',action='store_true');a=P.parse_args();assert not a.base_continuation or a.arm=='base'
assert re.fullmatch('[a-z0-9]{1,16}',a.trial) and 1024<a.port<65536
prod=a.prod.resolve();obs=D/'build/NEVER-SHIP-Miner254Recovery.jar';donor=R/'qa-wildweapon258-rest/run/WildRestSynthetic'
def sha(f):
 with f.open('rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def nbt(f):return nbt_lite(gzip.decompress(f.read_bytes()))
def force(w):return [(str(f.relative_to(w)),nbt(f)['data'].get('Forced',[])) for f in w.rglob('chunks.dat')]
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def disk():return min(shutil.disk_usage(R).free,shutil.disk_usage(T).free)
before=tree(donor);digest=hashlib.sha256(json.dumps(before,sort_keys=True,separators=(',',':')).encode()).hexdigest();assert len(before)==26 and digest=='932eb295ea4272603c7c278e16732107c84be807ad1199f288de20909aef2b3c';assert nbt(donor/'level.dat')['Data']['WorldGenSettings']['seed']==12001 and not any(x[1] for x in force(donor));assert sha(prod)==a.sha and sha(obs)==a.observer_sha
print('MINER254_PREFLIGHT',a.arm,'donor',digest,'prod',a.sha,'observer',a.observer_sha,flush=True)
prior=None
if a.base_continuation:
 p=T/'native-base-r1';prior=json.loads((p/'receipt.json').read_text());assert prior['clean'] and prior['exit']==0 and not prior['pass'] and prior['raw_sha']=='b540af61b064dd435c3b610c67b7247de50dd0ebee395a1764e55b16eba07d3c'==sha(p/'native-console.log') and prior['production_sha']==a.sha and prior['donor_unchanged']
 oldraw=(p/'native-console.log').read_text();assert 'MINER254_ACTUAL_IMPACT' in oldraw and 'MINER254_NATIVE_CROSSED arm=0' in oldraw and 'MINER254_SAMPLE arm=0 t=420' in oldraw and 'currentWall=Optional.empty phase=IDLE navDone=true target=null' in oldraw
 print('BASE_CONTINUATION_VERIFIED_PRIOR_ARM0_HOLD',prior['raw_sha'],flush=True)
if not a.confirmed_slot:sys.exit(0)
assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
with socket.socket() as s:s.bind(('127.0.0.1',a.port))
for _ in range(2):
 assert mem()>=3670016 and disk()>=170*1024**2;print('MEM_GATE',mem(),disk(),flush=True);time.sleep(1)
case=T/f'native-{a.arm}-{a.trial}';world=case/'Stealth254Synthetic';assert not (case/'native-console.log').exists()
if not case.exists():
 case.mkdir();shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 (case/'private-miner254.sentinel').write_text(f'MINER254_PRIVATE_RECOVERY\n{world.resolve()}\n12001\n')
 (case/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(prod);(case/'mods/NEVER-SHIP.jar').symlink_to(obs);(case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text(f'level-name=Stealth254Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\ngamemode=survival\nview-distance=3\nsimulation-distance=3\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=-1\n')
assert tree(world)==before and sha(case/'mods/Riftstrata.jar')==a.sha and sha(case/'mods/NEVER-SHIP.jar')==a.observer_sha
java=next((R/'qa-common/jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1180m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.stealth=true',f'-Driftstrata.qa.stealth.fixed={str(a.arm=="fixed").lower()}',f'-Dprivate254.startArm={1 if a.base_continuation else 0}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'];assert mem()>=3670016 and disk()>=170*1024**2
raw=case/'native-console.log';events=[];reason=[];launched=time.monotonic();started=False
with raw.open('x') as f:
 proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1);lock=threading.Lock()
 def send(s):
  with lock:
   if proc.poll() is None:
    try:proc.stdin.write(s+'\n');proc.stdin.flush()
    except OSError:pass
 def stop(why):
  if reason:return
  reason.append(why);send('save-all flush\nstop')
 def watchdog():
  while proc.poll() is None:
   if mem()<1572864 or disk()<100*1024**2 or time.monotonic()-launched>660 or (case/'abort.flag').exists():stop('safety');return
   time.sleep(1)
 threading.Thread(target=watchdog,daemon=True).start()
 try:
  for line in proc.stdout:
   f.write(line);f.flush()
   if not started and 'Done (' in line:started=True;send('miner254recovery')
   if 'MINER254_' in line or 'STEALTH254_' in line:events.append(line.strip());print(line.strip(),flush=True)
   if 'STEALTH254_PASS ' in line or 'STEALTH254_HOLD ' in line:stop('observer-terminal')
 finally:
  if proc.poll() is None:stop('finally')
  rc=proc.wait()
dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())));after=tree(donor);fc=force(world);actors={}
for name,uuid in [('main','c1e38343-ae96-48d1-b7d8-2e8e1945bd11'),('rival','c1e38343-ae96-48d1-b7d8-2e8e1945bd12')]:
 q=world/'playerdata'/f'{uuid}.dat'
 if q.exists():
  n=nbt(q);actors[name]={'Pos':n.get('Pos'),'Health':n.get('Health'),'mode':n.get('playerGameType'),'sha':sha(q)}
checks={'unblocked':bool(prior) if a.base_continuation else any('MINER254_UNBLOCKED_PASS ' in e for e in events),'blocked':any(('MINER254_BLOCKED_BASE_REPRO ' if a.arm=='base' else 'MINER254_BLOCKED_FIXED_PASS ') in e for e in events),'mode':any(('MINER254_MODE_BASE ' if a.arm=='base' else 'MINER254_MODE_CLEARED ' ) in e for e in events),'terminal':any('STEALTH254_PASS ' in e for e in events),'two_actual_impacts':sum('MINER254_ACTUAL_IMPACT ' in e for e in events)==(1 if a.base_continuation else 2),'partition':sum('MINER254_CONTROLLED_PARTITION ' in e for e in events)==1}
clean=rc==0 and len(dims)==4 and reason==['observer-terminal'] and after==before and not any(x[1] for x in fc)
passed=clean and all(checks.values()) and len(actors)==2
receipt={'arm':a.arm,'production_sha':a.sha,'observer_sha':a.observer_sha,'raw_sha':sha(raw),'exit':rc,'dimensions':dims,'stop':reason,'donor_unchanged':after==before,'force':fc,'actors_cold':actors,'checks':checks,'events':events,'clean':clean,'pass':passed,'base_prior_unblocked_raw':prior['raw_sha'] if prior else None,'base_unblocked_functionality_pass':False if prior else checks['unblocked'],'boundary':'controlled private hall, native actual snowball + AI movement + legitimate mode switch, no fixture assignment of target or miner movement after creation'};(case/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps({k:v for k,v in receipt.items() if k!='events'},indent=2));raise SystemExit(0 if passed else 1)
