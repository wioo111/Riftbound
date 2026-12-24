from pathlib import Path
import hashlib, json, time, queue, threading, subprocess, shutil, sys, socket, re
ws=Path.cwd();d=Path(__file__).resolve().parent;arm=sys.argv[1];assert arm in ('A','B');port=int(sys.argv[2]);prod=Path('/tmp/rift19-yard-build/PRIVATE-IMMERSION-e3d5ca3a-complete.jar' if arm=='A' else '/tmp/rift-next-combined-build/PRIVATE-IMMERSION-3b5062f0-complete.jar');psha='942303e69643d272caf5f0667fbbdb1dad8b196c2d99eb54852bb4183efe8715' if arm=='A' else 'd40db99aac15ea9b872ab80454bd47aabe22e07c0c79d9e4b42c18a3b9742294';obs=d/'build/NEVER-SHIP-Fire281.jar';H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest();assert H(prod)==psha and H(obs)=='3e75164028a523bc076599ba65116413a22c0b755ed598b716e6fe9bd1c11562';donor=ws/'close-crafts/run-food-potions-v2/CloseCraftsSynthetic';manifest=lambda w:{str(f.relative_to(w)):H(f) for f in sorted(w.rglob('*')) if f.is_file() and f.name!='session.lock'};pin=json.loads((d/'donor-manifest.json').read_text());assert manifest(donor)==pin

def mem():return int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
def gate():
 a=mem();time.sleep(1);b=mem();print('MEM_GATE',a,b,flush=True);assert min(a,b)>=3670016 and min(shutil.disk_usage(ws).free,shutil.disk_usage(d).free)>=170*1024**2
with socket.socket() as s:s.bind(('127.0.0.1',port))
gate();run=d/('run-'+arm);world=run/'Fire281Synthetic';assert not (run/'raw.log').exists()
if not run.exists():
 run.mkdir();shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'));(run/'mods').mkdir();(run/'mods'/prod.name).symlink_to(prod);(run/'mods'/obs.name).symlink_to(obs);(run/'libraries').symlink_to(ws/'qa-common/forge-server/libraries');(run/'eula.txt').write_text('eula=true\n');(run/'server.properties').write_text(f'level-name=Fire281Synthetic\nlevel-seed=282287\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nview-distance=2\nsimulation-distance=2\nmax-tick-time=180000\nspawn-protection=0\n');(run/'staged').write_text('private clone only')
assert (run/'staged').is_file() and manifest(world)==pin and manifest(donor)==pin;assert {f.name:H(f) for f in (run/'mods').iterdir()}=={prod.name:psha,obs.name:H(obs)};gate();j=ws/'qa-common/jdk/jdk-17.0.21.1+2/bin/java';cmd=[str(j),'-Xms256m','-Xmx1100m','-XX:ActiveProcessorCount=1','-Dprivate281.enable=true',f'-Dprivate281.old={str(arm=="A").lower()}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'];p=subprocess.Popen(cmd,cwd=run,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True);q=queue.Queue();
def pump():
 for l in p.stdout:q.put(l)
 q.put(None)
threading.Thread(target=pump,daemon=True).start();start=time.monotonic();stop=None;ready=False;proof=[];dims=set();eof=False
with (run/'raw.log').open('x') as out:
 def command(s):
  out.write('QA> '+s);out.flush();p.stdin.write(s);p.stdin.flush()
 def graceful(reason):
  global stop
  if stop is not None:return
  stop=time.monotonic();print('STOP',reason,flush=True)
  if p.poll() is None:
   try:command('save-all flush\nstop\n')
   except BrokenPipeError:pass
 while True:
  if stop is None and (mem()<1536*1024 or min(shutil.disk_usage(ws).free,shutil.disk_usage(d).free)<100*1024**2 or time.monotonic()-start>220):graceful('safety')
  if stop is not None and time.monotonic()-stop>120 and p.poll() is None:raise SystemExit('HOLD save still running, exclusive slot must remain held')
  try:l=q.get(timeout=.5)
  except queue.Empty:continue
  if l is None:eof=True;break
  out.write(l);out.flush()
  if not ready and 'Done (' in l and 'For help' in l:ready=True;print(l.strip(),flush=True);command('ecologyfire\n')
  if 'FIRE281_' in l:
   proof.append(l.strip());print(l.strip(),flush=True)
   if 'COMPLETE_FOR_STOP' in l:graceful('native end')
  if m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l):dims.add(m[1])
rc=p.wait(timeout=30);assert manifest(donor)==pin;rec={'arm':arm,'package':psha,'observer':H(obs),'source':H(d/'FireClosure.java'),'donor_unchanged':True,'raw':H(run/'raw.log'),'exit':rc,'eof':eof,'dims':sorted(dims),'pass':any('FIRE281_NATIVE_PASS' in x for x in proof) and not any('FIRE281_HOLD' in x for x in proof),'proof':proof};(run/'receipt.json').write_text(json.dumps(rec,indent=2)+'\n');print('RECEIPT',rec['pass'],rc,len(dims),rec['raw'],flush=True);sys.exit(0 if rec['pass'] and rc==0 and len(dims)==4 else 1)
