#!/usr/bin/env python3
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,argparse,json,socket
p=argparse.ArgumentParser();p.add_argument('product');p.add_argument('product_sha');p.add_argument('fixture_sha');p.add_argument('--controlled',action='store_true');p.add_argument('--port',type=int,default=25749);p.add_argument('--root-approved',action='store_true');p.add_argument('--verify-only',action='store_true');args=p.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
donor=workspace/'qa-farrift63-spawn-worker/clean-r2/ordinary-7f941a-seed12001/Whale63Synthetic';expected=(98,'de8b2cfc2d08786b267fc9c424564bcdfb49d9d3810c5ec57648720c5d61ded8')
raw=donor.parent/'raw.log';assert sha(raw)=='54d1f88c042e74889a87347210fa9582bc5fe89e15bbe1dc587e3bde08bdc3b2' and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
 files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
 return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
size=sum(q.stat().st_size for q in donor.rglob('*') if q.is_file());free=shutil.disk_usage(workspace).free;required=max(195*1024**2,size+130*1024**2)
print('DONOR_TREE',expected,'BYTES',size,'DISK_FREE',free,'DISK_REQUIRED',required,flush=True)
if args.verify_only:sys.exit(0)
assert args.root_approved,'Only explicitly scheduled sole JVM'
prod=Path(args.product).resolve(strict=True);fixture=root/'NEVER-SHIP-whale-follow8-r2.jar'
assert prod==workspace/'immersion-spec-20261224/qa-fc9acca0/PRIVATE-IMMERSION-fc9acca0-complete.jar'
assert sha(prod)==args.product_sha and sha(fixture)==args.fixture_sha
assert free>=required, 'Insufficient safe disk margin'
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
m1=mem();time.sleep(2);m2=mem();print('MEM_GATE',m1,m2,flush=True)
assert min(m1,m2)>=3670016
with socket.socket()as s:s.bind(('127.0.0.1',args.port))
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):os.link(f,folder/'mods'/f.name)
shared=workspace/'qa-common';(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=WhaleFollow8Synthetic\nlevel-seed=12001\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
shutil.copytree(donor,folder/'WhaleFollow8Synthetic',ignore=shutil.ignore_patterns('session.lock'))
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Dwhale.follow.controlled='+str(args.controlled).lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',folder,'PRODUCT',sha(prod),'FIXTURE',sha(fixture),'RUN',cmd,flush=True)
stop_reason=[];result=[];eof=False
with (folder/'native.log').open('w',encoding='utf-8')as output:
 proc=subprocess.Popen(cmd,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
 lock=threading.Lock()
 def stop(reason):
  with lock:
   if stop_reason or proc.poll() is not None:return
   stop_reason.append(reason)
   try:proc.stdin.write('stop\n');proc.stdin.flush();print('GRACEFUL_STOP',reason,flush=True)
   except (OSError,BrokenPipeError):pass
 def guard():
  start=time.monotonic()
  while proc.poll() is None:
   if (folder/'abort.flag').exists() or mem()<1536*1024 or shutil.disk_usage(workspace).free<100*1024**2 or time.monotonic()-start>300:
    stop('safety-or-wall-time');return
   time.sleep(1)
 threading.Thread(target=guard,daemon=True).start()
 for line in proc.stdout:
  output.write(line);output.flush()
  if 'WHALE_FOLLOW8' in line or 'Stopping server' in line or 'Saving' in line or 'Done (' in line:print(line.rstrip(),flush=True)
  if 'WHALE_FOLLOW8 RESULT ' in line:result.append(line.strip())
  if 'WHALE_FOLLOW8 COMPLETE_FOR_STOP' in line:stop('native-result')
 eof=True;rc=proc.wait()
rawtext=(folder/'native.log').read_text()
assert tree()==expected
dimension_ids=('minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift')
saved_rows=[d for d in dimension_ids if any('Saving chunks for level' in line and line.rstrip().endswith('/'+d) for line in rawtext.splitlines())]
saved='All dimensions are saved' in rawtext and 'Stopping server' in rawtext and len(saved_rows)==4
passed=rc==0 and eof and saved and stop_reason==['native-result'] and len(result)==1 and 'RESULT pass=true ' in result[0]
receipt={'passed':passed,'rc':rc,'eof':eof,'four_dimensions_saved':saved,'saved_dimension_ids':saved_rows,'stop':stop_reason,'result':result,'source_before_after':expected,'raw_sha':sha(folder/'native.log'),'controlled_initial_placement_requested':args.controlled}
(folder/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print('TERMINAL',json.dumps(receipt),flush=True);sys.exit(0 if passed else 1)
