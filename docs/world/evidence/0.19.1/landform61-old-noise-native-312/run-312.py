#!/usr/bin/env python3
"""Actual registered production guard A/B. Fresh disposable worlds, no actors or world edits."""
from pathlib import Path
import argparse, hashlib, json, shutil, socket, subprocess, threading, time
a=argparse.ArgumentParser()
a.add_argument('arm',choices=['A','B'])
a.add_argument('--confirmed-slot',action='store_true')
a.add_argument('--port',type=int,default=26972)
a.add_argument('--donor-copy',action='store_true')
q=a.parse_args(); assert q.confirmed_slot and 1024<q.port<65536
d=Path(__file__).resolve().parent; root=Path.cwd()
build=d/'build-312'
pins={Path(p).name:s for s,p in (line.split(maxsplit=1) for line in (build/'SHA256SUMS').read_text().splitlines())}
base=root/'qa-integrated-20261223/offline-312eca18-full/riftstrata-0.19.1-candidate-complete.jar'
prod=base if q.arm=='A' else build/'PRIVATE-312-old-noise-B.jar'
side=build/'observer-srg.jar'
def sha(p):return hashlib.file_digest(p.open('rb'),'sha256').hexdigest()
assert sha(base)=='0a8a6c0b003cc45023a2745eccf3b8085cfa247bab735d641da30bc3e1dcf729'
assert sha(prod)==pins[prod.name] and sha(side)==pins[side.name]
with socket.socket() as s:s.bind(('127.0.0.1',q.port))
def memory():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
for _ in range(2):
 m=memory();print('MEM_GATE',m,flush=True);assert m>=3670016;time.sleep(1)
out=d/('native-312-'+q.arm+('-donor' if q.donor_copy else ''))
out.mkdir()
def tree(path):
 return {str(f.relative_to(path)):sha(f) for f in sorted(path.rglob('*'))
         if f.is_file() and f.name!='session.lock'}
original=old=None
if q.donor_copy:
 original=root/'qa-events-20261223/tremor/run/TremorNativeSynthetic'
 assert (original/'level.dat').is_file()
 old=tree(original)
 shutil.copytree(original,out/'OldNoise61Private',ignore=shutil.ignore_patterns('session.lock'))
 assert old==tree(out/'OldNoise61Private')
(out/'mods').mkdir()
for jar in (prod,side):shutil.copy2(jar,out/'mods'/jar.name)
common=root/'qa-common'
(out/'libraries').symlink_to(common/'forge-server/libraries')
(out/'eula.txt').write_text('eula=true\n')
(out/'server.properties').write_text(f'''level-name=OldNoise61Private
level-seed=2029
server-ip=127.0.0.1
server-port={q.port}
online-mode=false
view-distance=3
simulation-distance=3
max-players=1
spawn-protection=0
max-tick-time=-1
''')
java=next((common/'jdk').glob('jdk-17*/bin/java'))
command=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivateoldnoise61.arm='+q.arm,
         '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
raw=out/'raw.log'; started=time.monotonic(); reason=[]; cases=[]; terminal=[]
with raw.open('w') as handle:
 p=subprocess.Popen(command,cwd=out,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
                    text=True,errors='replace',bufsize=1)
 mutex=threading.Lock()
 def stop(why):
  with mutex:
   if reason or p.poll() is not None:return
   reason.append(why)
   try:p.stdin.write('stop\n');p.stdin.flush()
   except OSError:pass
 def safety():
  while p.poll() is None:
   if memory()<1572864 or time.monotonic()-started>400 or (out/'abort.flag').exists():stop('safety');return
   time.sleep(1)
 threading.Thread(target=safety,daemon=True).start()
 try:
  for line in p.stdout:
   handle.write(line);handle.flush()
   if 'OLDNOISE61 ' not in line:continue
   print(line.rstrip(),flush=True)
   if 'OLDNOISE61 CHECK ' in line:cases.append(line.rstrip())
   if 'OLDNOISE61 PASS ' in line or 'OLDNOISE61 FAIL ' in line:
    terminal.append(line.rstrip());stop('observer-terminal')
 finally:
  if p.poll() is None:stop('finally')
  rc=p.wait()
worldlog=raw.read_text()
checks=len(cases)==16 and len(set(cases))==16 and len(terminal)==1 and f'PASS arm={q.arm} cases=16 ' in terminal[0]
receipt=dict(arm=q.arm,production_sha=sha(prod),observer_sha=sha(side),raw_sha=sha(raw),java_exit=rc,
             four_save='All dimensions are saved' in worldlog, stop=reason, cases=cases, terminal=terminal)
receipt['donor_unchanged']=tree(original)==old if original is not None else None
receipt['donor_manifest_sha']=hashlib.sha256(json.dumps(old,sort_keys=True).encode()).hexdigest() if old else None
receipt['pass']=checks and receipt['donor_unchanged'] is not False and rc==0 and receipt['four_save'] and reason==['observer-terminal']
(out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
raise SystemExit(0 if receipt['pass'] else 1)
