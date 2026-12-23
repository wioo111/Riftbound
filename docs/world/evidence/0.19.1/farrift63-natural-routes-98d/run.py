#!/usr/bin/env python3
"""Native Far Rift private QA in isolated clones. --verify starts no process."""
from pathlib import Path
import argparse,hashlib,json,os,re,shutil,subprocess,threading,time,gzip,uuid,zipfile
import cold_plan as cp
n=cp.n
D=Path(__file__).resolve().parent;ROOT=D.parent
DATA=json.loads((D/'cold-route-plan.json').read_text())
FIX=D/'build/NEVER-SHIP-FarRift63.jar'
def sha(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(p):
 files=[(x.relative_to(p).as_posix(),sha(x)) for x in sorted(p.rglob('*')) if x.is_file() and x.name!='session.lock']
 return len(files),hashlib.sha256(json.dumps(files).encode()).hexdigest()
def memory():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def cold(donor,world,key):
 s=cp.HITS[DATA[key]['seed']][key]
 oldroot=n.batch.read_chunk(donor/n.REL,*s['chunk'])['structures']['starts']['riftstrata:far_rift/sites/'+key]
 newroot=n.batch.read_chunk(world/n.REL,*s['chunk'])['structures']['starts']['riftstrata:far_rift/sites/'+key]
 assert oldroot==newroot
 out=[]
 for cache in DATA[key]['barrels']:
  x,y,z=cache['barrel'];p=n.batch.read_chunk(world/n.REL,x>>4,z>>4)
  assert p['Status'].endswith('full')
  b,=[b for b in p['block_entities'] if (b['x'],b['y'],b['z'])==(x,y,z)]
  assert b['id']=='minecraft:barrel' and not b.get('Items') and not b.get('LootTable')
  out.append([x,y,z])
 uid=uuid.UUID(bytes=hashlib.md5(('FarRift63Native-'+key).encode()).digest(),version=3)
 actor=n.batch.nbt_lite(gzip.decompress((world/'playerdata'/f'{uid}.dat').read_bytes()))
 import math
 s0=DATA[key]['legs'][0][0]; launch=[s0[0]+.5,s0[1],s0[2]+.5]
 assert math.dist(actor['Pos'],launch)<.18 and actor['Dimension']=='riftstrata:far_rift'
 assert actor['Health']>0 and actor['playerGameType']==0
 chunks=world/'dimensions/riftstrata/far_rift/data/chunks.dat'
 if chunks.exists():assert not n.batch.nbt_lite(gzip.decompress(chunks.read_bytes()))['data'].get('Forced',[])
 return dict(caches_empty_and_unrolled_marker_consumed=out,uuid=str(uid),pos=actor['Pos'],dimension=actor['Dimension'],hp=actor['Health'],inventory=actor['Inventory'],structure_start_exact=True,forced_tickets=0)
def main():
 p=argparse.ArgumentParser();p.add_argument('site',choices=['lost_shipyard','suspended_village']);p.add_argument('--verify',action='store_true');p.add_argument('--jar',type=Path);p.add_argument('--sha');p.add_argument('--fixture-sha');p.add_argument('--fixture',type=Path,default=FIX);p.add_argument('--port',type=int);p.add_argument('--run-id');p.add_argument('--confirmed-slot',action='store_true');a=p.parse_args()
 key=a.site;s=DATA[key];assert json.loads(json.dumps(cp.check(key)))==s
 donor=ROOT/s['donor'];before=tree(donor)
 assert sha(donor.parent/'raw.log')==s['raw_donor'] and 'All dimensions are saved' in (donor.parent/'raw.log').read_text()
 print('PREFLIGHT_NATURAL_DONOR',key,before,s['step_changes'],flush=True)
 if a.verify:return
 assert a.confirmed_slot and a.jar and a.sha and a.fixture_sha and a.port and 1024<a.port<65536 and a.run_id and re.fullmatch('[a-z0-9]{1,15}',a.run_id)
 jar=a.jar.resolve();fixture=a.fixture.resolve();assert fixture.is_relative_to(D) and sha(jar)==a.sha and sha(fixture)==a.fixture_sha
 # Independent check that this production jar still ships the tested authored variant bytes.
 loc='data/riftstrata/structures/'+s['template'].split(':')[1]+'.nbt'
 with zipfile.ZipFile(jar) as candidate, zipfile.ZipFile(n.J) as anchor:
  assert candidate.read(loc)==anchor.read(loc)
 for i in range(2):
  mem=memory();print('MEM_GATE',mem,flush=True);assert mem>=3670016;time.sleep(1)
 folder=D/f'route63-{key}-{a.run_id}';folder.mkdir()
 w=folder/'FarRift63Synthetic'
 shutil.copytree(donor,w,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(w)==before and tree(donor)==before
 (folder/'private-farrift63.sentinel').write_text(s['donor_level_sha']+'\n')
 (folder/'mods').mkdir()
 for f in [jar,fixture]:shutil.copy2(f,folder/'mods'/f.name)
 shared=ROOT/'qa-common';(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
 (folder/'eula.txt').write_text('eula=true\n')
 (folder/'server.properties').write_text(f'level-name=FarRift63Synthetic\nlevel-seed={s["seed"]}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
 java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivatefarrift63=true','-Dprivatefarrift63.site='+key,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=folder/'raw.log';stop_reason=[];term=[]
 with raw.open('w') as out:
  proc=subprocess.Popen(cmd,cwd=folder,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  lock=threading.Lock()
  def stop(cause):
   with lock:
    if stop_reason or proc.poll() is not None:return
    stop_reason.append(cause)
    try:proc.stdin.write('stop\n');proc.stdin.flush()
    except OSError:pass
  def watch():
   end=time.monotonic()+320
   while proc.poll() is None:
    if memory()<1536*1024 or (folder/'abort.flag').exists() or time.monotonic()>end:stop('safety');return
    time.sleep(1)
  threading.Thread(target=watch,daemon=True).start()
  try:
   for line in proc.stdout:
    out.write(line);out.flush()
    if 'FARRIFT63_NATIVE' in line:
     print(line.rstrip(),flush=True);term.append(line)
     if 'COMPLETE_FOR_STOP' in line:stop('observer_terminal')
   rc=proc.wait()
  finally:
   if proc.poll() is None:stop('wrapper_finally');proc.wait()
 finished=raw.read_text()
 receipt=dict(site=key,prod_sha=a.sha,fixture_sha=a.fixture_sha,raw_sha=sha(raw),java_exit=rc,stop=stop_reason,native_status=term[-2:] if term else [],
  donor_tree_unchanged=tree(donor)==before,all_dimensions_saved='All dimensions are saved' in finished)
 try:
  assert rc==0 and receipt['all_dimensions_saved'] and receipt['donor_tree_unchanged'] and stop_reason==['observer_terminal']
  assert sum('mode=first' in l for l in term)==2 and sum('mode=reopen' in l for l in term)==2 and sum('EXTERIOR_EXIT' in l for l in term)==1
  assert len([l for l in term if ' RESULT status=PASS ' in l])==1 and sum('NATIVE_NODE' in l for l in term)==2*sum(map(len,s['legs']))-1
  receipt.update(cold=cold(donor,w,key),status='PASS')
 except Exception as x:receipt.update(status='HOLD',reason=repr(x))
 (folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print('FARRIFT63_WRAPPER',receipt['status'],folder,flush=True)
 if receipt['status']!='PASS':raise SystemExit(1)
if __name__=='__main__':main()
