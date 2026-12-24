"""Build independently first. Default preflight only; explicit root-approved sole JVM."""
import argparse,hashlib,json,pathlib,gzip,re,shutil,socket,subprocess,threading,time,zipfile,sys
W=pathlib.Path('/workspace/scratch/8b668d397669');D=pathlib.Path(__file__).resolve().parent
A=pathlib.Path('/tmp/rift-final-production-build/8f4f4d9b9d6a791e559667c99647e45e3472562d9a2401449c72d75d3a35923c/riftstrata-0.20.0-complete.jar')
ASHA='54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf'
O=D/'build/observer-remapped.jar'
B=D.parent/'qa/build/PRIVATE-hound-alarm-complete.jar'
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
 p=argparse.ArgumentParser();p.add_argument('candidate_sha');p.add_argument('observer_sha');p.add_argument('arm',choices=('A','B'));p.add_argument('--root-approved',action='store_true');q=p.parse_args()
 assert sha(A)==ASHA and sha(B)==q.candidate_sha and sha(O)==q.observer_sha
 aa,bb=entries(A),entries(B);assert aa.keys()==bb.keys()
 changed={n for n in aa if aa[n]!=bb[n]}
 assets={'assets/riftstrata/geo/rift_hound.geo.json','assets/riftstrata/geo/rift_hound_alt.geo.json','assets/riftstrata/animations/rift_hound.animation.json'}
 classes={'dev/riftstrata/world/riftlife/RiftHound.class','dev/riftstrata/world/riftlife/RiftHound$RiftPounceGoal.class'}
 assert 'dev/riftstrata/world/riftlife/RiftHound.class' in changed and assets<=changed<=assets|classes
 print('PREFLIGHT exact fresh controlled stock/overlay',ASHA,q.candidate_sha,q.observer_sha,sorted(changed),flush=True)
 if not q.root_approved:return
 case=D/('native-hound-'+q.arm);assert not case.exists();port=26989
 with socket.socket()as s:s.bind(('127.0.0.1',port))
 for _ in range(2):
  print('MEM_GATE',mem(),flush=True);assert mem()>=3670016 and min(shutil.disk_usage(W).free,shutil.disk_usage(case.parent).free)>=170*1024**2;time.sleep(2)
 case.mkdir();world=case/'HoundAlarm68Synthetic';assert not world.exists()
 common=W/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();production=A if q.arm=='A' else B;(case/'mods/complete.jar').symlink_to(production);(case/'mods/NEVER-SHIP.jar').symlink_to(O)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text('level-name=HoundAlarm68Synthetic\nlevel-seed=2029\nlevel-type=minecraft:flat\ngenerate-structures=false\ngamemode=survival\ndifficulty=normal\nonline-mode=true\nserver-ip=127.0.0.1\nserver-port=26989\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\nenable-rcon=false\nenable-query=false\n')
 (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
 (case/'input.json').write_text(json.dumps(dict(seed=2029,prod=sha(production),observer=sha(O),scope='fresh flat native world, controlled registered hound spawns and stone partition, actual tracked GeckoLib receiver, spectator only before initial real Survival attack, no natural spawn or GUI claim'),indent=2)+'\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-XX:-UsePerfData','-Xms192M','-Xmx1150M','-XX:ActiveProcessorCount=1','-Driftstrata.qa.hound68=true','-Driftstrata.qa.hound68.patched='+str(q.arm=='B').lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
    if 'Done (' in line and not sent:send('hound68qa');sent=True
    if 'HOUND68_' in line:
     marks.append(line.strip());print(line.strip(),flush=True)
     if 'HOUND68_TERMINAL 'in line:stop('native-result')
    if 'Unknown or incomplete command' in line or 'Exception executing command' in line:stop('command-hold')
   eof=True
  finally:
   if proc.poll()is None:stop('finally')
   rc=proc.wait()
 log=raw.read_text();dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 clean=rc==0 and eof and reason==['native-result']and len(dims)==4 and 'All dimensions are saved' in log
 positive=all(sum(k in m for m in marks)==n for k,n in [('HOUND68_RELAY',1),('HOUND68_REPEAT',1),('HOUND68_PACKET',2 if q.arm=='B' else 0)]) and any('HOUND68_TERMINAL PASS' in m for m in marks)
 unforced=not force(world)
 receipt=dict(passed=clean and positive and unforced,clean=clean,rc=rc,eof=eof,dims=dims,stop=reason,markers=marks,forced=not unforced,raw_sha=sha(raw),production=sha(production),observer=sha(O),elapsed=time.monotonic()-started)
 (case/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2),flush=True)
 raise SystemExit(0 if receipt['passed']else 1)
if __name__=='__main__':main()
