from pathlib import Path
import argparse, gzip, hashlib, json, os, shutil, socket, subprocess, sys, threading, time
D=Path(__file__).resolve().parent;R=D.parent.parent
def sha(p):
 h=hashlib.sha256()
 with open(p,'rb') as f:
  for x in iter(lambda:f.read(1024*1024),b''):h.update(x)
 return h.hexdigest()
def memory():return int(next(k.split()[1] for k in Path('/proc/meminfo').read_text().splitlines() if k.startswith('MemAvailable:')))
DONOR=R/'qa-immersion-independent-review/deer302-native/fresh-a4ddaa1f/Deer302FreshSynthetic'
DONOR_TREE=(49,'a78537b770822a38a9e458f471e46398bcc4aead4539df6651e7e8a923deaac2')
DONOR_LOG='cc24e5fa3982d07e75f238bf3ac1104da8a5795f5065ae4a93ed9873c19057b4'
def tree(p):
 files=[q for q in sorted(p.rglob('*')) if q.is_file() and q.name!='session.lock']
 return (len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(p).as_posix()+'\n' for q in files).encode()).hexdigest())
def donor_check(p):
 assert tree(p)==DONOR_TREE and sha(p.parent/'raw.log')==DONOR_LOG
 data=json.loads((p.parent/'cold-readback.json').read_text())
 assert sha(p.parent/'cold-readback.json')=='d15e71b9af6596fc8c2f5af65d09249cc356fc6ada84ec653bb056eea837f6f9'
 assert data['water_state']=={'Properties':{'level':'0'},'Name':'minecraft:water'}
 assert any(x['uuid']=='a42978ba-882e-446e-8ac5-795f25d3e21c' and x['tracked'] for x in data['tracked_deer'])
 return dict(tree=DONOR_TREE,source_log_sha=DONOR_LOG,seed=12001,source=[259,77,-126],natural_deer='a42978ba-882e-446e-8ac5-795f25d3e21c')
p=argparse.ArgumentParser();p.add_argument('--jar',required=True);p.add_argument('--sha',required=True);p.add_argument('--observer-sha',required=True);p.add_argument('--port',type=int,required=True);p.add_argument('--confirmed-slot',action='store_true');a=p.parse_args()
J=Path(a.jar).resolve(); F=D/('build-'+a.sha[:8]+'-r4')/'NEVER-SHIP-DeerBank302.jar'
assert a.confirmed_slot and 1024<a.port<65536 and sha(J)==a.sha and sha(F)==a.observer_sha
donor_report=donor_check(DONOR)
print('PREPARED_ORIGIN', 'controlled-new-deer-artificial-platform-native-source',donor_report,flush=True)
with socket.socket() as ss:ss.bind(('127.0.0.1',a.port))
for _ in range(2):
 m=memory();print('MEM_GATE',m,flush=True);assert m>=3670016;time.sleep(2)
free=shutil.disk_usage(D).free
print('DISK_GATE_MIB',free//(1024*1024),flush=True)
assert free>=180*1024*1024
folder=D/('bank-'+a.sha[:8]+'-r4');folder.mkdir()
assert not (folder/'Deer302BankSynthetic').exists()
if donor_report:
 shutil.copytree(DONOR,folder/'Deer302BankSynthetic',ignore=shutil.ignore_patterns('session.lock'))
 assert tree(folder/'Deer302BankSynthetic')==DONOR_TREE and tree(DONOR)==DONOR_TREE
 (folder/'donor-preflight.json').write_text(json.dumps(donor_report,indent=2)+'\n')
(folder/'private-deerbank302.sentinel').write_text(a.sha+'\n')
(folder/'mods').mkdir()
for f in (J,F):os.link(f,folder/'mods'/f.name)
common=R/'qa-common';(folder/'libraries').symlink_to(common/'forge-server/libraries')
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=Deer302BankSynthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nnetwork-compression-threshold=-1\nmax-tick-time=-1\n')
java=next((common/'jdk').glob('jdk-17*/bin/java'))
cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivatedeerbank302=true','-Dprivatedeerbank302.pin='+a.sha,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
   if memory()<1536*1024 or shutil.disk_usage(D).free<110*1024*1024 or (folder/'abort.flag').exists() or time.monotonic()-start>420:stop('safety');return
   time.sleep(1)
 threading.Thread(target=watchdog,daemon=True).start()
 try:
  for l in q.stdout:
   f.write(l);f.flush()
   if 'DEERBANK302 ' in l:
    terms.append(l.rstrip());print(l.rstrip(),flush=True)
    if 'COMPLETE_FOR_STOP' in l:stop('observed-terminal')
  rc=q.wait()
 finally:
  if q.poll() is None:stop('finally');q.wait()
t=raw.read_text(errors='replace');summary=[s for s in terms if ' SUMMARY ' in s]
receipt=dict(prod_sha=a.sha,observer_sha=a.observer_sha,raw_sha=sha(raw),java_exit=rc,stop=reason,all_dimensions_saved='All dimensions are saved' in t,summary=summary,platform=[s for s in terms if 'CONTROLLED_PLATFORM_BUILT' in s],forecast=[s for s in terms if 'FORECAST_SELECTED' in s],observed_probe=[s for s in terms if 'FORECAST_OBSERVED' in s],path=[s for s in terms if 'NATIVE_DRINK_GOAL_PATH_TO_REAL_BANK' in s],drinks=[s for s in terms if 'DRINK_ACTUAL' in s],completed=[s for s in terms if 'FULL_DRINK_STOP' in s],placement=[s for s in terms if 'PLACED_ONCE' in s],identity=[s for s in terms if 'CONTROLLED_ENTITY_CREATED' in s],initial_mode='controlled-new-deer-artificial-platform-native-source',donor=donor_report,source_unchanged=tree(DONOR)==DONOR_TREE)
if not receipt['source_unchanged'] or rc!=0 or reason!=['observed-terminal'] or not receipt['all_dimensions_saved'] or len(summary)!=1 or 'reason=complete' not in summary[0]:
 state='HOLD-execution'
elif any(len(receipt[k])!=1 for k in ('platform','forecast','observed_probe','path','drinks','completed','placement','identity')):state='HOLD-incomplete-native-mechanism'
else:state='PASS-controlled-platform-native-bank-mechanism'
receipt['classification']=state;(folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
print(state,flush=True)
if state.startswith('HOLD'):raise SystemExit(1)
