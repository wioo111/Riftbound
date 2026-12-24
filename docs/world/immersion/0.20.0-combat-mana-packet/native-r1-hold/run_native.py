"""Build independently first. Default preflight only; explicit root-approved sole JVM."""
import argparse,hashlib,json,pathlib,gzip,re,shutil,socket,subprocess,threading,time,zipfile,sys
W=pathlib.Path('/workspace/scratch/8b668d397669');D=pathlib.Path(__file__).resolve().parent
A=pathlib.Path('/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar')
ASHA='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
O=D/'build/NEVER-SHIP-ManaNative.jar'
BASE=W/'qa-events-20261223/r2-7504-native/transition-A-day1/ColdConflictNativeSynthetic'
BASE_TREE='8d8f2fbf486e7ec2191f7486ae11cd03caf2bf543ab762b3270fb556be24f848'
def sha(f):
 with f.open('rb') as s:return hashlib.file_digest(s,'sha256').hexdigest()
def tree(w):
 m={str(f.relative_to(w)):sha(f) for f in sorted(w.rglob('*'))if f.is_file()and f.name!='session.lock'}
 return len(m),hashlib.sha256(json.dumps(m,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def entries(p):
 with zipfile.ZipFile(p)as z:
  assert z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
  return {n:hashlib.sha256(z.read(n)).hexdigest()for n in z.namelist()}
def mem():return int(next(l.split()[1]for l in pathlib.Path('/proc/meminfo').read_text().splitlines()if l.startswith('MemAvailable:')))
def force(world):
 p=world/'data/chunks.dat'
 if not p.exists():return []
 sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
 from collect_saved_population import nbt_lite
 return nbt_lite(gzip.decompress(p.read_bytes()))['data'].get('Forced',[])
def main():
 p=argparse.ArgumentParser();p.add_argument('observer_sha');p.add_argument('--root-approved',action='store_true');q=p.parse_args()
 assert sha(A)==ASHA and sha(O)==q.observer_sha
 assert entries(A) and entries(O)
 assert tree(BASE)==(42,BASE_TREE) and not force(BASE) and not (BASE/'data/riftstrata_world_events.dat').exists()
 print('PREFLIGHT exact sealed 42-file snowy donor',BASE_TREE,flush=True)
 if not q.root_approved:return
 case=D/'native-exact9231';assert not case.exists();port=26983
 with socket.socket()as s:s.bind(('127.0.0.1',port))
 for _ in range(2):
  print('MEM_GATE',mem(),flush=True);assert mem()>=3670016 and min(shutil.disk_usage(W).free,shutil.disk_usage(case.parent).free)>=170*1024**2;time.sleep(2)
 case.mkdir();world=case/'Mana65Synthetic';shutil.copytree(BASE,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==tree(BASE)==(42,BASE_TREE)
 common=W/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();production=A;(case/'mods/complete.jar').symlink_to(production);(case/'mods/NEVER-SHIP.jar').symlink_to(O)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text('level-name=Mana65Synthetic\nlevel-seed=-50119\nlevel-type=minecraft:normal\ngenerate-structures=true\ngamemode=survival\ndifficulty=normal\nonline-mode=true\nserver-ip=127.0.0.1\nserver-port=26983\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\nenable-rcon=false\nenable-query=false\n')
 (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
 (case/'input.json').write_text(json.dumps(dict(seed=-50119,prod=sha(production),donor=BASE_TREE,observer=sha(O),scope='controlled survival actors with existing real natural stands, three initially provided ordinary unenchanted staffs, real registered use, real native inventory packets and two recipients; no mana/cooldown resets or natural acquisition claim; not GUI'),indent=2)+'\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-XX:-UsePerfData','-Xms192M','-Xmx1150M','-XX:ActiveProcessorCount=1','-Driftstrata.qa.mana65=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=case/'native.log';reason=[];eof=False;started=time.monotonic();lock=threading.Lock();marks=[];sent=False
 with raw.open('x')as out:
  proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  print('PID',proc.pid,flush=True)
  def send(command):
   with lock:
    if proc.poll()is None:proc.stdin.write(command+'\n');proc.stdin.flush()
  def stop(why):
   with lock:
    if reason or proc.poll() is not None:return
    reason.append(why)
    try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
    except OSError:pass
  def watchdog():
   while proc.poll()is None:
    if mem()<1572864 or min(shutil.disk_usage(W).free,shutil.disk_usage(case).free)<100*1024**2 or time.monotonic()-started>420 or (case/'request-stop').exists():stop('safety');return
    time.sleep(1)
  threading.Thread(target=watchdog,daemon=True).start()
  try:
   for line in proc.stdout:
    out.write(line);out.flush()
    if 'Done (' in line and not sent:send('mana65qa');sent=True
    if 'MANA65_' in line:
     marks.append(line.strip());print(line.strip(),flush=True)
     if 'MANA65_TERMINAL 'in line:stop('native-result')
    if 'Unknown or incomplete command' in line or 'Exception executing command' in line:stop('command-hold')
   eof=True
  finally:
   if proc.poll()is None:stop('finally')
   rc=proc.wait()
 log=raw.read_text();dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 clean=rc==0 and eof and reason==['native-result']and len(dims)==4 and 'All dimensions are saved' in log
 labels=['MAIN_AMETHYST','COPY_OFFHAND_LOCKED','OFFHAND_STARLIGHT','DENY_FIRST','DENY_SPAM','DENY_SWITCH_11','DENY_BOUNDARY_12']
 positive=all(sum('MANA65_CASE '+l+' ' in m for m in marks)==2 for l in labels) and any('MANA65_TERMINAL PASS cases=7 recipients=14' in m for m in marks)
 untouched=tree(BASE)==(42,BASE_TREE);unforced=not force(world)
 receipt=dict(passed=clean and positive and untouched and unforced,clean=clean,rc=rc,eof=eof,dims=dims,stop=reason,markers=marks,old_donor_unchanged=untouched,forced=not unforced,raw_sha=sha(raw),production=sha(production),observer=sha(O),elapsed=time.monotonic()-started)
 (case/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2),flush=True)
 raise SystemExit(0 if receipt['passed']else 1)
if __name__=='__main__':main()
