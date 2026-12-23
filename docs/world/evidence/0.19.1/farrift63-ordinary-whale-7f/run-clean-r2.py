from pathlib import Path
import argparse,functools,hashlib,json,re,shutil,socket,subprocess,sys,threading,time,zipfile
D=Path(__file__).resolve().parent; R=D.parent
sys.path.insert(0,str(R/'qa-farrift63-route-worker'))
import pinned470 as pin
import pins
from clean_donor_copy import normalized
W=R/'qa-wildlife-20261223/runtime-20261222-183627/Wild275Synthetic'
OLD=R/'qa-repo/docs/world/evidence/0.19.1/far-rift-native-four-closure'
RIFT=Path('dimensions/riftstrata/far_rift')
T={'star_deer','crystal_butterfly','floating_whale','rock_shell','rift_hound','void_eel','lost_sentinel','court_guard'}
sha=pin.sha
def tree(path):
 rows=[(str(f.relative_to(path)),sha(f)) for f in sorted(path.rglob('*')) if f.is_file() and f.name!='session.lock']
 return [len(rows),hashlib.sha256(json.dumps(rows).encode()).hexdigest()]
def memory():return int(next(k.split()[1] for k in Path('/proc/meminfo').read_text().splitlines() if k.startswith('MemAvailable:')))
def preflight(meta):
 J,JSH,MSH=meta['jar'],meta['sha'],meta['mapped']
 log=(W.parent/'native.log').read_text();assert 'All dimensions are saved' in log and 'Stopping server' in log
 donor=next(k for k in json.loads((D/'cold_sites.json').read_text()) if k['label']=='previous_ordinary')
 s=donor['stands']['(355, 79, -36)'];assert s['strict_dry_wide_ground']==155 and s['eligible_chunks']==30 and not s['saved_whale']
 old=json.loads((OLD/'receipt.json').read_text())['natural_uuid_events']
 p={k:{'ordinary':[], 'controlled':[], 'chunk_generation':[], 'weight':None} for k in sorted(T)}
 for event in old:
  k=event['species']; assert k in p
  p[k]['controlled' if event.get('accelerated') else 'ordinary'].append(event['uuid'])
 eold={}
 for l in log.splitlines():
  if not (' naturalFinalize=true accelerated=false' in l):continue
  m=re.search(r'JOIN_EVENT type=(\w+) uuid=(\S+) actualSpawnType=NATURAL',l)
  if m and m[1] in p:eold[m[2]]=m[1]
 for l in log.splitlines():
  m=re.search(r'JOIN type=(\w+) uuid=(\S+).*natural=NATURAL.*loadedFromDisk=false actualLevelLookup=true',l)
  if m and eold.get(m[2])==m[1] and m[2] not in p[m[1]]['ordinary']:p[m[1]]['ordinary'].append(m[2])
 text=(OLD/'native.log').read_text()
 for l in text.splitlines():
  m=re.search(r'FAR_CHUNK_GENERATION_JOIN species=(\w+) uuid=(\S+).*loadedFromDisk=false',l)
  if m and m[1] in p and m[2] not in p[m[1]]['chunk_generation']:p[m[1]]['chunk_generation'].append(m[2])
 with zipfile.ZipFile(J) as z:
  for k,row in p.items():
   data=json.loads(z.read('data/riftstrata/forge/biome_modifier/'+k+'_spawns.json'))
   assert data['spawners']['type']=='riftstrata:'+k
   row.update(weight=data['spawners']['weight'],count=[data['spawners']['minCount'],data['spawners']['maxCount']],biomes=data['biomes'])
 frozen=tree(W);assert frozen==[93,'7510ae5adb75b7d1ddbb2bf0738bf976939f15da380da3885c26b7e1ba8cf731']
 return {'prod':JSH,'mapped':MSH,'scope_entries_identical':meta['fauna_and_far_rift_scope_entries_identical'],'ordinary_donor_tree':frozen,'ordinary_donor_native_log_sha':sha(W.parent/'native.log'),'cold_window':s,'historical':p,
  'prespecified_runtime':{'site':[355,79,-36],'ticks':4800,'cadence_ticks':400,'min_planned_cadences':12,'remains_plain':True}}
def main():
 p=argparse.ArgumentParser();p.add_argument('--pin',required=True,choices=['b8','7f']);p.add_argument('--verify',action='store_true');p.add_argument('--fixture-sha');p.add_argument('--port',type=int,default=26973);p.add_argument('--confirmed-slot',action='store_true');a=p.parse_args()
 meta=pins.select(a.pin);J,JSH,tag=meta["jar"],meta["sha"],meta["tag"];F=D/("build-"+tag)/"NEVER-SHIP-Whale63Ordinary.jar"
 report=preflight(meta);print(json.dumps(report,indent=2),flush=True)
 if a.verify:return
 assert a.confirmed_slot and 1024<a.port<65536 and a.fixture_sha and sha(F)==a.fixture_sha
 with socket.socket() as ss:ss.bind(('127.0.0.1',a.port))
 for _ in range(2):
  m=memory();print('MEM_GATE',m,flush=True);assert m>=3670016;time.sleep(1)
 folder=D/'clean-r2'/('ordinary-'+tag+'-seed12001');folder.mkdir(parents=True);w=folder/'Whale63Synthetic'
 shutil.copytree(W,w,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(W)==tree(w)==report['ordinary_donor_tree']
 normalized(W,w,folder/'normalization.json')
 assert tree(W)==report['ordinary_donor_tree']
 (folder/'private-whale63.sentinel').write_text(report['ordinary_donor_tree'][1]+'\n')
 (folder/'mods').mkdir()
 for f in (F,J):shutil.copy2(f,folder/'mods'/f.name)
 common=R/'qa-common';(folder/'libraries').symlink_to(common/'forge-server/libraries')
 (folder/'eula.txt').write_text('eula=true\n')
 (folder/'server.properties').write_text(f'level-name=Whale63Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nnetwork-compression-threshold=-1\nmax-tick-time=-1\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivatewhale63=true','-Dprivatewhale63.pin='+tag,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
  def check():
   start=time.monotonic()
   while q.poll() is None:
    if memory()<1536*1024 or (folder/'abort.flag').exists() or time.monotonic()-start>540:stop('safety');return
    time.sleep(1)
  threading.Thread(target=check,daemon=True).start()
  try:
   for l in q.stdout:
    f.write(l);f.flush()
    if l.startswith('WHALE63_ORDINARY '):
     terms.append(l);print(l.rstrip(),flush=True)
     if 'COMPLETE_FOR_STOP' in l:stop('observed-terminal')
   rc=q.wait()
  finally:
   if q.poll() is None:stop('finally');q.wait()
 receipt=dict(prod_sha=JSH,fixture_sha=a.fixture_sha,raw_sha=sha(raw),source_unchanged=tree(W)==report['ordinary_donor_tree'],normalization_sha=sha(folder/'normalization.json'),java_exit=rc,stop=reason,
  all_dimensions_saved='All dimensions are saved' in raw.read_text(),summary=[l for l in terms if ' SUMMARY ' in l],birth=[l for l in terms if 'MATCHED_NATIVE_JOIN id=riftstrata:floating_whale reason=NATURAL' in l])
 if rc!=0 or not receipt['source_unchanged'] or not receipt['all_dimensions_saved'] or len(receipt['summary'])!=1 or reason!=['observed-terminal']:s='HOLD-execution'
 elif any('reason=prespecified-window-complete' in t and int(re.search(r'creatureCadences=(\d+)',t)[1])>=12 for t in receipt['summary']):s='PASS-observed-ordinary-whale' if receipt['birth'] else 'VALID-window-no-ordinary-whale'
 else:s='HOLD-incomplete-window'
 receipt['classification']=s;(folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(s,flush=True)
 if s.startswith('HOLD'):raise SystemExit(1)
if __name__=='__main__':main()
