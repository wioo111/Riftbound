#!/usr/bin/env python3
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,argparse,json,socket
p=argparse.ArgumentParser();p.add_argument('product');p.add_argument('product_sha');p.add_argument('fixture_sha');p.add_argument('--port',type=int,default=25757);p.add_argument('--root-approved',action='store_true');p.add_argument('--verify-only',action='store_true');args=p.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
manifest=json.loads((root/'donor.json').read_text());donor=Path(manifest['path'])
def tree():
 return [[p.relative_to(donor).as_posix(),p.stat().st_size,sha(p)] for p in sorted(donor.rglob('*')) if p.is_file() and p.name!='session.lock']
assert tree()==manifest['tree'] and sha(donor.parent/'terminal.raw.log')==manifest['raw_sha']
donor_sha=hashlib.sha256(json.dumps(manifest['tree'],separators=(',',':')).encode()).hexdigest()
free=shutil.disk_usage(workspace).free;required=max(195*1024**2,manifest['bytes']+130*1024**2)
print('COURT168_SEALED_NATURAL_DONOR DISK_FREE',free,'DISK_REQUIRED',required,flush=True)
if args.verify_only:sys.exit(0)
assert args.root_approved,'Only explicitly scheduled sole JVM'
prod=Path(args.product).resolve(strict=True);fixture=root/'NEVER-SHIP-court168-reprise.jar'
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
(folder/'server.properties').write_text(f'level-name=Court168Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
shutil.copytree(donor,folder/'Court168Synthetic',ignore=shutil.ignore_patterns('session.lock'))
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',folder,'PRODUCT',sha(prod),'FIXTURE',sha(fixture),'RUN',cmd,flush=True)
stop_reason=[];result=[];eof=False;started=False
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
   if (folder/'abort.flag').exists() or mem()<1536*1024 or shutil.disk_usage(workspace).free<100*1024**2 or time.monotonic()-start>420:
    stop('safety-or-wall-time');return
   time.sleep(1)
 threading.Thread(target=guard,daemon=True).start()
 for line in proc.stdout:
  output.write(line);output.flush()
  if 'COURT168' in line or 'Stopping server' in line or 'Saving' in line or 'Done (' in line:print(line.rstrip(),flush=True)
  if 'Done (' in line and not started:
   proc.stdin.write('court168qa\n');proc.stdin.flush();started=True
  if 'COURT168_END ' in line:
   result.append(line.strip());stop('native-result')
 eof=True;rc=proc.wait()
rawtext=(folder/'native.log').read_text()
assert tree()==manifest['tree']
dimension_ids=('minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift')
saved_rows=[d for d in dimension_ids if any('Saving chunks for level' in line and line.rstrip().endswith('/'+d) for line in rawtext.splitlines())]
saved='All dimensions are saved' in rawtext and 'Stopping server' in rawtext and len(saved_rows)==4
passed=rc==0 and eof and saved and stop_reason==['native-result'] and len(result)==1 and 'END PASS ' in result[0] and sum('COURT168_RECIPIENT ' in l for l in rawtext.splitlines())==2
receipt={'passed':passed,'rc':rc,'eof':eof,'four_dimensions_saved':saved,'saved_dimension_ids':saved_rows,'stop':stop_reason,'result':result,'same_natural_palace':True,'mother_before_after_sha':donor_sha,'raw_sha':sha(folder/'native.log')}
(folder/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print('TERMINAL',json.dumps(receipt),flush=True);sys.exit(0 if passed else 1)
