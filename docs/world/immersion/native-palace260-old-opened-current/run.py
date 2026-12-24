"""Exact final 0.20.0 stock + unchanged historic private observer: cross-version cold rejoin, no new generation setup or restore."""
import argparse,collections,functools,gzip,hashlib,io,json,pathlib,re,shutil,socket,struct,subprocess,sys,threading,time,zlib
P=pathlib.Path; W=P('/workspace/scratch/8b668d397669'); D=P(__file__).resolve().parent
R=W/'qa-wildlife-20261223/story260-latest'
DONOR=R/'runtime-20261223-024009/Wild275Synthetic'
OBS=D/'NEVER-SHIP-palace-loot260-v4-0.20.0-validator.jar'
FINAL=P('/tmp/rift-final-production-build/8f4f4d9b9d6a791e559667c99647e45e3472562d9a2401449c72d75d3a35923c/riftstrata-0.20.0-complete.jar')
FINAL_SHA='54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf'
OBS_SHA='d394478cef1c33e9605ef9acb64e77da3f955d0e5047d9b501b17206e0e0f54e'
TREE=(42,'e695431b1587145d7733c765ff29384f409a151dff8b7796ea0c7c6af03b9522')
ACTOR='6b458fee-ded2-4a59-80be-c3617df4e275'
PORT=26987
BARREL=(-1013,42,-3234)
def sha(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(path):
 files=[q for q in sorted(path.rglob('*'))if q.is_file() and q.name!='session.lock']
 return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(path).as_posix()+'\n' for q in files).encode()).hexdigest()
def actual(world):
 t=(R.parent/'native-cave-route-readback.py').read_text()
 ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':world}
 exec(t[t.index('def nbt'):t.index('# Geometry proof')],ns)
 p=world/'playerdata'/(ACTOR+'.dat')
 pl=ns['nbt'](gzip.decompress(p.read_bytes()))
 c=ns['chunk']('region',BARREL[0]>>4,BARREL[2]>>4);root=ns['chunk']('region',-65,-202)
 box=next(b for b in c['block_entities'] if tuple(b[n]for n in ('x','y','z'))==BARREL)
 assert c['Status']==root['Status']=='minecraft:full' and root['structures']['starts']['riftstrata:expansion_sunken_palace']['id']=='riftstrata:expansion_sunken_palace'
 assert box['id']=='minecraft:barrel' and not box['Items'] and 'LootTable' not in box
 assert pl['Health']==20 and pl['Air']==300 and tuple(pl['Pos'])==(-1033.5,63.0,-3228.5)
 forced={}
 for q in sorted(world.rglob('chunks.dat')):
  forced[q.relative_to(world).as_posix()]=ns['nbt'](gzip.decompress(q.read_bytes()))['data'].get('Forced',[])
 assert all(not x for x in forced.values()),forced
 inv=sorted(pl['Inventory'],key=lambda x:int(x['Slot']))
 return {'player_sha':sha(p),'inventory':inv,'barrel':box,'pos':pl['Pos'],'hp':pl['Health'],'air':pl['Air'],'forced':forced}
def mem():return int(next(l.split()[1]for l in P('/proc/meminfo').read_text().splitlines()if l.startswith('MemAvailable:')))
def disk():return min(shutil.disk_usage(W).free,shutil.disk_usage(D).free)//2**20
def main():
 ap=argparse.ArgumentParser();ap.add_argument('--root-approved',action='store_true');q=ap.parse_args()
 assert sha(FINAL)==FINAL_SHA and sha(OBS)==OBS_SHA and tree(DONOR)==TREE
 assert sha(DONOR.parent/'native.log')=='844b27908cfeed4d9d398fab1c84e603068322868f4e5ea293714b027325ddde'
 assert sha(DONOR/'playerdata'/(ACTOR+'.dat'))=='49e7454b95923df558546c0408d4620c031c44688acce03e03f481fb0db9525f'
 before=actual(DONOR)
 slots=[i for i in before['inventory'] if 0<=int(i['Slot'])<36]
 expected='['+', '.join(str(i['Count'])+' '+i['id'].split(':',1)[1] for i in slots)+']'
 assert expected=='[1 nameless_dagger, 1 experience_bottle, 12 gold_nugget, 4 lapis_lazuli, 2 iron_nugget, 3 iron_ingot, 1 drowned_heart, 12 emerald]'
 print('PREFLIGHT exact current production and 42-file earlier genuine natural opened D mother; original full inventory/empty barrel/zero force',FINAL_SHA,OBS_SHA,TREE,expected,flush=True)
 if not q.root_approved:return
 case=D/'native-current-opened-D';assert not case.exists()
 with socket.socket()as s:s.bind(('127.0.0.1',PORT))
 for _ in range(2):
  print('GATE',mem(),disk(),flush=True);assert mem()>=3670016 and disk()>=160;time.sleep(2)
 case.mkdir();world=case/'Wild275Synthetic';shutil.copytree(DONOR,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==TREE and actual(world)==before
 common=W/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();(case/'mods/complete.jar').symlink_to(FINAL);(case/'mods/NEVER-SHIP.jar').symlink_to(OBS)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text('level-name=Wild275Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=26987\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
 (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
 (case/'input.json').write_text(json.dumps(dict(product=FINAL_SHA,observer=OBS_SHA,old_donor=TREE,old_package='12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b',before=before,scope='same original survival UUID rejoined with no initial relocation, no altered terrain, one actual five-leg return to older opened barrel, no loot reroll'),indent=2)+'\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-XX:-UsePerfData','-Xms192M','-Xmx1150M','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.suite=palace-fresh-D:cold','-Driftwild275qa.window=2400','-Driftwild275qa.expectedInventory='+expected,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=case/'native.log';reason=[];started=time.monotonic();lock=threading.Lock();eof=False
 with raw.open('x')as out:
  proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1);print('PID',proc.pid,flush=True)
  def stop(why):
   with lock:
    if reason or proc.poll()is not None:return
    reason.append(why)
    try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
    except OSError:pass
  def watch():
   while proc.poll()is None:
    if mem()<1572864 or disk()<100 or time.monotonic()-started>420 or (case/'request-stop').exists():stop('safety');return
    time.sleep(1)
  threading.Thread(target=watch,daemon=True).start()
  try:
   for l in proc.stdout:
    out.write(l);out.flush()
    if 'WILD275_NATIVE' in l:print(l.rstrip(),flush=True)
    if 'COMPLETE_FOR_STOP' in l:stop('native-result')
   eof=True
  finally:
   if proc.poll()is None:stop('finally')
   rc=proc.wait()
 log=raw.read_text()
 dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 after=actual(world)
 clean=rc==0 and eof and reason==['native-result'] and len(dims)==4 and 'All dimensions are saved' in log
 actual_route=all(v in log for v in ('PALACE_COLD_ACTUAL_PLAYER_READBACK uuid='+ACTOR,'oneInitialPositioning=false noEffectsNoAirSet=true cold=true','PALACE_COLD_ACTUAL_EMPTY_BEFORE_USE','PALACE_ACTUAL_REOPEN_EMPTY','transfer=[]','completedLegs=5 minAir=66 hp=20.0 reason=nativeColdReturnedEmptyCacheNoRefill')) and log.count('PALACE_NATIVE_LEG_RESULT')==5
 same=after['inventory']==before['inventory'] and after['barrel']==before['barrel'] and after['pos']==before['pos'] and tree(DONOR)==TREE
 receipt=dict(passed=clean and actual_route and same,rc=rc,eof=eof,stop=reason,dims=dims,actual_route=actual_route,identical_inventory_and_open_barrel=same,donor_unchanged=tree(DONOR)==TREE,raw_sha=sha(raw),before=before,after=after,prod=FINAL_SHA,observer=OBS_SHA,elapsed=time.monotonic()-started)
 (case/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2),flush=True)
 raise SystemExit(0 if receipt['passed']else 1)
if __name__=='__main__':main()
