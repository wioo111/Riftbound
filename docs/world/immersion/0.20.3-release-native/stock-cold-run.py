from pathlib import Path
import hashlib,shutil,subprocess,os,time,sys,socket,json,queue,threading
D=Path(__file__).resolve().parent; W=Path('/workspace/scratch/8b668d397669'); H='67929c86effe50d61ca017f30e7913b14fe1bb7110130f9cecf02601a9a4a902'
J=Path('/tmp/rift-final-0203-build')/H/'riftstrata-0.20.3-complete.jar'; S=sys.argv[2];assert len(S)==64
OLD=Path('/tmp/rift133-full-ice-r10-design/resume/run-arm1-alt948123-cold/Full133RouteSynthetic')
OLD_RECEIPT=OLD.parent/'saved-manifest.json'
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(d):return {str(f.relative_to(d)):sha(f) for f in sorted(d.rglob('*')) if f.is_file() and f.name!='session.lock'}
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def gate():
 assert not any(p.read_text().strip() in ('java','javaw','Xorg','Xvfb') for p in Path('/proc').glob('[0-9]*/comm') if p.exists())
 m=mem();assert m>=3670016,m;time.sleep(1);assert mem()>=3670016
 print('GATE',m,mem(),flush=True)
assert len(sys.argv)==3 and sys.argv[1]=='--root-approved' and sha(J)==S
for port in [26006]:
 with socket.socket() as s:s.bind(('127.0.0.1',port))
gate();r=D/'run';assert not r.exists();r.mkdir();(r/'mods').mkdir();(r/'mods'/J.name).symlink_to(J);assert sha(r/'mods'/J.name)==S and len(list((r/'mods').iterdir()))==1
before=manifest(OLD);assert before==json.loads(OLD_RECEIPT.read_text()) and any('region/' in f for f in before)
shutil.copytree(OLD,r/'IceStock0203',ignore=shutil.ignore_patterns('session.lock'));assert manifest(r/'IceStock0203')==before
os.symlink(W/'qa-common/forge-server/libraries',r/'libraries');(r/'eula.txt').write_text('eula=true\n')
(r/'server.properties').write_text('level-name=IceStock0203\nlevel-seed=948123\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=26006\nonline-mode=false\nwhite-list=true\nenable-status=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=300000\n')
gate()
jdk=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'; cmd=[str(jdk),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Djava.awt.headless=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
p=subprocess.Popen(cmd,cwd=r,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
q=queue.Queue()
def pump():
 for line in p.stdout:q.put(line)
 q.put(None)
threading.Thread(target=pump,daemon=True).start()
start=time.monotonic();done=False;stop=False;eof=False;raw=r/'native.log'
def sendstop():
 global stop
 if stop:return
 stop=True
 if p.poll()is None:
  try:p.stdin.write('execute in minecraft:overworld run forceload query\nexecute in minecraft:the_nether run forceload query\nexecute in minecraft:the_end run forceload query\nexecute in riftstrata:far_rift run forceload query\nsave-all flush\nstop\n');p.stdin.flush()
  except BrokenPipeError:pass
with raw.open('x') as out:
 while True:
  if not stop and (time.monotonic()-start>180 or mem()<1572864):sendstop()
  try:line=q.get(timeout=.5)
  except queue.Empty:
   if time.monotonic()-start>300 and p.poll() is None:raise RuntimeError('HOLD actual stop pending; do not start another JVM')
   continue
  if line is None:eof=True;break
  out.write(line);out.flush()
  if 'Done (' in line and 'DedicatedServer' in line:done=True;print(line.strip(),flush=True);sendstop()
rc=p.wait();log=raw.read_text();dims=['minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift']
passed=bool(done and stop and eof and rc==0 and all('No force loaded chunks were found in '+d in log for d in dims) and 'All dimensions are saved' in log and manifest(OLD)==before and not (r/'crash-reports').exists())
receipt={'passed':passed,'actual_final_sha':S,'sole_jar':True,'actual_r10_cold_world_donor':str(OLD),'source_files':len(before),'source_tree_sha':hashlib.sha256(json.dumps(before,sort_keys=True).encode()).hexdigest(),'source_unchanged':manifest(OLD)==before,'real_forge_started':done,'exit':rc,'eof':eof,'no_forceload_all4':all('No force loaded chunks were found in '+d in log for d in dims),'four_dimensions_saved':'All dimensions are saved' in log,'raw_sha':sha(raw),'scope':'real exact sole jar stock dedicated server cold startup on isolated older native stock-derived newly generated R10 ice and mineshaft test save; no new route or GUI claim'}
(r/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2));sys.exit(0 if passed else 2)
