"""Build independently first. Default preflight only; explicit root-approved sole JVM."""
import argparse,hashlib,json,pathlib,gzip,re,shutil,socket,subprocess,threading,time,zipfile,sys
W=pathlib.Path('/workspace/scratch/8b668d397669');D=pathlib.Path(__file__).resolve().parent
A=pathlib.Path('/tmp/rift-hunter-miner-settle-build/PRIVATE-IMMERSION-aece1fb7-complete.jar')
ASHA='a5be27b229dfc2b96d84091bcc64a294a541a53badbea817bac18067d6e88eb6'
O=D/'build/NEVER-SHIP-ColdOwnerNative.jar'
BASE=W/'qa-events-20261223/r2-7504-native/transition-A-day1/ColdConflictNativeSynthetic'
BASE_TREE='8d8f2fbf486e7ec2191f7486ae11cd03caf2bf543ab762b3270fb556be24f848'
CHANGES={'dev/riftstrata/encounter/ColdFrontHint.class','dev/riftstrata/client/KingSlimeRenderer.class','dev/riftstrata/client/KingSlimeRenderer$Model.class'}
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
 p=argparse.ArgumentParser();p.add_argument('B',type=pathlib.Path);p.add_argument('Bsha');p.add_argument('observer_sha');p.add_argument('arm',choices=('A','B'));p.add_argument('--root-approved',action='store_true');q=p.parse_args()
 B=q.B.resolve();assert sha(A)==ASHA and sha(B)==q.Bsha and sha(O)==q.observer_sha
 aa,bb=entries(A),entries(B);assert aa.keys()==bb.keys();changed={n for n in aa if aa[n]!=bb[n]};assert changed==CHANGES,changed
 assert tree(BASE)==(42,BASE_TREE) and not force(BASE) and not (BASE/'data/riftstrata_world_events.dat').exists()
 print('PREFLIGHT same prior 42-file snowy donor',BASE_TREE,'changed',sorted(changed),flush=True)
 if not q.root_approved:return
 case=D/('native-'+q.arm);assert not case.exists();port=26981
 with socket.socket()as s:s.bind(('127.0.0.1',port))
 for _ in range(2):
  print('MEM_GATE',mem(),flush=True);assert mem()>=3670016 and min(shutil.disk_usage(W).free,shutil.disk_usage(case.parent).free)>=170*1024**2;time.sleep(2)
 case.mkdir();world=case/'ColdOwner68Synthetic';shutil.copytree(BASE,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==tree(BASE)==(42,BASE_TREE)
 common=W/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();production=A if q.arm=='A' else B;(case/'mods/complete.jar').symlink_to(production);(case/'mods/NEVER-SHIP.jar').symlink_to(O)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text('level-name=ColdOwner68Synthetic\nlevel-seed=-50119\nlevel-type=minecraft:normal\ngenerate-structures=true\ngamemode=survival\ndifficulty=normal\nonline-mode=true\nserver-ip=127.0.0.1\nserver-port=26981\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\nenable-rcon=false\nenable-query=false\n')
 (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
 (case/'input.json').write_text(json.dumps(dict(seed=-50119,arm=q.arm,prod=sha(production),donor=BASE_TREE,observer=sha(O),changes=sorted(changed),unrelated_audited_members='KingSlimeRenderer.class and KingSlimeRenderer$Model.class client-only; native probe has no rendering; mapped nested Model javap -p -c A/B identical SHA a825d076295467fbb777ecf0430af9d520d7fd3eda992562afa5f893bc3d8bd4 (root independent receipt)',scope='actual production pulse called by private probe at two true existing snowy stands; controlled initial placement and Forge sound cancellation; no scheduler/combat/natural-acquisition claim'),indent=2)+'\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-XX:-UsePerfData','-Xms192M','-Xmx1150M','-XX:ActiveProcessorCount=1','-Driftstrata.qa.coldowner=true','-Driftstrata.qa.coldowner.arm='+q.arm,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
    if 'Done (' in line and not sent:send('coldownerqa');sent=True
    if 'COLD68_' in line:
     marks.append(line.strip());print(line.strip(),flush=True)
     if 'COLD68_TERMINAL 'in line:stop('native-result')
    if 'Unknown or incomplete command' in line or 'Exception executing command' in line:stop('command-hold')
   eof=True
  finally:
   if proc.poll()is None:stop('finally')
   rc=proc.wait()
 log=raw.read_text();dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 clean=rc==0 and eof and reason==['native-result']and len(dims)==4 and 'All dimensions are saved' in log
 owner=[m for m in marks if 'COLD68_RECIPIENT NORMAL' in m and '68880000-0000-4000-8000-000000000001' in m]
 viewer=[m for m in marks if 'COLD68_RECIPIENT NORMAL' in m and '68880000-0000-4000-8000-000000000002' in m]
 positive=len(owner)==len(viewer)==1 and 'sound=1 'in owner[0] and ('sound='+('1'if q.arm=='A'else'0')+' ')in viewer[0] and sum('COLD68_RECIPIENT FORGE_CANCEL'in m for m in marks)==2 and any('COLD68_TERMINAL PASS 'in m for m in marks)
 untouched=tree(BASE)==(42,BASE_TREE);unforced=not force(world)
 receipt=dict(passed=clean and positive and untouched and unforced,clean=clean,rc=rc,eof=eof,dims=dims,stop=reason,markers=marks,old_donor_unchanged=untouched,forced=not unforced,raw_sha=sha(raw),production=sha(production),observer=sha(O),elapsed=time.monotonic()-started)
 (case/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2),flush=True)
 raise SystemExit(0 if receipt['passed']else 1)
if __name__=='__main__':main()
