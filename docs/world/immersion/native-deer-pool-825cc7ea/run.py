from pathlib import Path
import argparse, gzip, hashlib, json, os, shutil, socket, subprocess, sys, threading, time
D=Path(__file__).resolve().parent;R=D.parent.parent
def sha(p):
 h=hashlib.sha256()
 with open(p,'rb') as f:
  for x in iter(lambda:f.read(1024*1024),b''):h.update(x)
 return h.hexdigest()
def memory():return int(next(k.split()[1] for k in Path('/proc/meminfo').read_text().splitlines() if k.startswith('MemAvailable:')))
DONOR=R/'qa-wreck-pocket109/runtime-20261223-102950/Wild275Synthetic'
DONOR_TREE=(33,'4adf0bf7c68d14c1b54c02f4f4b162139e0a802f597af68a2aa0ce66e81d3283')
DONOR_LOG='d08653e77739dd57b0fd13ecf6fda01a216935e5e08eb8f41275fea68eeabd3f'
def tree(p):
 files=[q for q in sorted(p.rglob('*')) if q.is_file() and q.name!='session.lock']
 return (len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(p).as_posix()+'\n' for q in files).encode()).hexdigest())
def donor_check(p):
 sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
 from collect_saved_population import nbt_lite,read_chunk,DIMENSION
 assert tree(p)==DONOR_TREE
 log=p.parent/'native.log'
 assert sha(log)==DONOR_LOG and 'All dimensions are saved' in log.read_text()
 level=nbt_lite(gzip.decompress((p/'level.dat').read_bytes()))
 assert level['Data']['WorldGenSettings']['seed']==12001
 region=p/DIMENSION/'region'
 assert not list(region.glob('*.mca'))
 for cx,cz in [(16,-8),(17,-9),(17,-8),(19,-9)]:
  assert read_chunk(region,cx,cz) is None
 return dict(tree=DONOR_TREE,source_log_sha=DONOR_LOG,seed=12001,far_rift_region_files=0,target_chunks_absent=4)

p=argparse.ArgumentParser();p.add_argument('--jar',required=True);p.add_argument('--sha',required=True);p.add_argument('--observer-sha',required=True);p.add_argument('--port',type=int,required=True);p.add_argument('--confirmed-slot',action='store_true');p.add_argument('--all-fresh',action='store_true');a=p.parse_args()
J=Path(a.jar).resolve(); F=D/('build-'+a.sha[:8])/'NEVER-SHIP-Deer302.jar'
assert a.confirmed_slot and 1024<a.port<65536 and sha(J)==a.sha and sha(F)==a.observer_sha
donor_report=None if a.all_fresh else donor_check(DONOR)
print('PREPARED_ORIGIN', 'fresh-world' if a.all_fresh else 'cold-world-new-far-terrain',donor_report,flush=True)
with socket.socket() as ss:ss.bind(('127.0.0.1',a.port))
for _ in range(2):
 m=memory();print('MEM_GATE',m,flush=True);assert m>=3670016;time.sleep(2)
free=shutil.disk_usage(D).free
print('DISK_GATE_MIB',free//(1024*1024),flush=True)
assert free>=180*1024*1024
folder=D/('fresh-'+a.sha[:8]);folder.mkdir()
assert not (folder/'Deer302FreshSynthetic').exists()
if donor_report:
 shutil.copytree(DONOR,folder/'Deer302FreshSynthetic',ignore=shutil.ignore_patterns('session.lock'))
 assert tree(folder/'Deer302FreshSynthetic')==DONOR_TREE and tree(DONOR)==DONOR_TREE
 (folder/'donor-preflight.json').write_text(json.dumps(donor_report,indent=2)+'\n')
(folder/'private-deer302.sentinel').write_text(a.sha+'\n')
(folder/'mods').mkdir()
for f in (J,F):os.link(f,folder/'mods'/f.name)
common=R/'qa-common';(folder/'libraries').symlink_to(common/'forge-server/libraries')
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=Deer302FreshSynthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nnetwork-compression-threshold=-1\nmax-tick-time=-1\n')
java=next((common/'jdk').glob('jdk-17*/bin/java'))
cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivatedeer302=true','-Dprivatedeer302.pin='+a.sha,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
raw=folder/'raw.log';reason=[];terms=[]
with raw.open('w') as f:
 q=subprocess.Popen(cmd,cwd=folder,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
 lock=threading.Lock()
 def stop(why):
  with lock:
   if reason or q.poll() is not None:return
   reason.append(why)
   try:q.stdin.write('stop\n');q.stdin.flush()
   except OSError:pass
 def watchdog():
  start=time.monotonic()
  while q.poll() is None:
   if memory()<1536*1024 or shutil.disk_usage(D).free<110*1024*1024 or (folder/'abort.flag').exists() or time.monotonic()-start>680:stop('safety');return
   time.sleep(1)
 threading.Thread(target=watchdog,daemon=True).start()
 try:
  for l in q.stdout:
   f.write(l);f.flush()
   if 'DEER302 ' in l:
    terms.append(l.rstrip());print(l.rstrip(),flush=True)
    if 'COMPLETE_FOR_STOP' in l:stop('observed-terminal')
  rc=q.wait()
 finally:
  if q.poll() is None:stop('finally');q.wait()
t=raw.read_text(errors='replace');summary=[s for s in terms if ' SUMMARY ' in s]
receipt=dict(prod_sha=a.sha,observer_sha=a.observer_sha,raw_sha=sha(raw),java_exit=rc,stop=reason,all_dimensions_saved='All dimensions are saved' in t,summary=summary,pools=[s for s in terms if 'POOL_NATURAL_SOURCE' in s],drinks=[s for s in terms if 'DRINK_NATURAL_ACTUAL' in s],natural=[s for s in terms if 'NATURAL_JOIN' in s],initial_mode='fresh-world' if a.all_fresh else 'cold-world-new-far-terrain',donor=donor_report,source_unchanged=True if a.all_fresh else tree(DONOR)==DONOR_TREE)
if not receipt['source_unchanged'] or rc!=0 or reason!=['observed-terminal'] or not receipt['all_dimensions_saved'] or len(summary)!=1 or 'reason=window-complete' not in summary[0]:
 state='HOLD-execution'
elif not receipt['pools']:state='VALID-window-no-pool'
elif not receipt['natural']:state='VALID-window-pool-no-natural-deer'
elif not receipt['drinks']:state='VALID-window-pool-and-deer-no-drink-observed'
else:state='PASS-observed-natural-pool-and-drink'
receipt['classification']=state;(folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
print(state,flush=True)
if state.startswith('HOLD'):raise SystemExit(1)
