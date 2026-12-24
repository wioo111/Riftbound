"""Private; dry preflight is default. --confirmed-slot requires exclusive Forge runtime."""
import argparse, gzip, hashlib, json, re, shutil, socket, subprocess, sys, threading, time
from pathlib import Path
R=Path.cwd(); D=Path(__file__).resolve().parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain, read_chunk, nbt_lite, palette
PLANS={12001:('/tmp/rift19-yard-native/native-12001-yard1/Natural61Private',{'yard':(-220,-150)})}
SHA='942303e69643d272caf5f0667fbbdb1dad8b196c2d99eb54852bb4183efe8715'
PROD=Path('/tmp/rift19-yard-build/PRIVATE-IMMERSION-e3d5ca3a-complete.jar')
def sha(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def force(w):
 p=w/'data/chunks.dat'
 return nbt(p)['data'].get('Forced',[]) if p.exists() else []
def grid(x,z):return {(i,j) for i in range(x-1,x+2) for j in range(z-1,z+2)}
def pre(seed,world,sites):
 assert nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']==seed
 assert not any(nbt(f)['data'].get('Forced',[]) for f in world.rglob('chunks.dat'))
 assert cold_paths(world,sites)['yard']['qualified']
 return tree(world)
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def cold_paths(world,sites,powered=False):
 import zipfile
 t=Terrain(read_chunk(world/'region',-219,-150));assert t.full
 starts=t.raw.get('structures',{}).get('starts',{})
 start=starts.get('riftstrata:ancient_waystation',{})
 if not start or start.get('id')=='INVALID':return {'yard':{'qualified':False,'starts':list(starts)}}
 children=start.get('Children',[])
 expected=['riftstrata:ancient/'+v for v in ('waystation_living_railway','living_storage','mechanical_forge','living_quarters','living_power','lower_court_cache','mechanical_yard')]
 ids=[c.get('pool_element',{}).get('location') for c in children]
 if ids!=expected:return {'yard':{'qualified':False,'actual_ids':ids,'children':children}}
 # Match actual old native positions, rotations, ground deltas, and bounds to the detached prior independently accepted old station.
 old_expected=[
  ([-3504,97,-2400],1,[-3518,97,-2400,-3504,131,-2376]),
  ([-3495,98,-2391],0,[-3503,98,-2391,-3495,102,-2385]),
  ([-3493,107,-2401],-9,[-3503,107,-2401,-3493,113,-2393]),
  ([-3495,98,-2384],0,[-3503,98,-2384,-3495,102,-2378]),
  ([-3495,98,-2398],0,[-3503,98,-2398,-3495,102,-2392]),
  ([-3519,107,-2383],-9,[-3529,107,-2383,-3519,113,-2375])]
 old_same=all([c[k] for k in ('PosX','PosY','PosZ')]==v[0] and c['rotation']=='CLOCKWISE_90' and c['ground_level_delta']==v[1] and c['BB']==v[2] for c,v in zip(children[:6],old_expected))
 c=children[-1]
 pose=[c[k] for k in ('PosX','PosY','PosZ')]
 assert pose==[-3521,122,-2391] and c['rotation']=='CLOCKWISE_90' and c['BB']==[-3525,122,-2391,-3521,124,-2387]
 cache={}
 def terrain(x,z):
  key=x//16,z//16
  if key not in cache:cache[key]=Terrain(read_chunk(world/'region',*key))
  assert cache[key].full
  return cache[key]
 def state(x,y,z):
  t=terrain(x,z); d=t.section.get(y//16,{}).get('block_states')
  return palette(d,(y%16)*256+(z%16)*16+x%16,4) if d else {'Name':'minecraft:air'}
 at=lambda x,y,z:(-3521-z,122+y,-2391+x)
 air={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
 # Strict conservative known stable natural substrate. Actual palette names and all drift remain in evidence.
 stable={'minecraft:'+v for v in ('grass_block','dirt','stone','deepslate','andesite','granite','diorite','coarse_dirt','podzol','rooted_dirt','snow_block','moss_block','calcite','tuff')}
 with zipfile.ZipFile(PROD) as f:
  tm=nbt_lite(gzip.decompress(f.read('data/riftstrata/structures/ancient/mechanical_yard.nbt')))
 mismatch=[];air_drift=[]
 for b in tm['blocks']:
  p=b['pos'];wanted=dict(tm['palette'][b['state']]);actual=state(*at(*p))
  if wanted['Name']=='minecraft:air':
   if actual['Name'] not in air:air_drift.append([p,actual])
   continue
  if wanted['Name']=='minecraft:lever':wanted['Properties']=dict(wanted['Properties'],facing='east',powered='true' if powered else 'false')
  if powered and wanted['Name']=='minecraft:redstone_lamp':wanted['Properties']=dict(wanted['Properties'],lit='true')
  if wanted['Name']=='minecraft:spruce_sign':wanted['Properties']=dict(wanted['Properties'],rotation='4')
  if wanted['Name']=='minecraft:ochre_froglight':wanted['Properties']={'axis':'y'}
  if wanted!=actual:mismatch.append([p,wanted,actual])
 foundation=[state(*at(x,-1,z)) for x in range(5) for z in range(5)]
 footing=all(e['Name'] in stable and not e.get('Properties',{}).get('waterlogged')=='true' for e in foundation)
 signpos=at(0,2,2); st=terrain(signpos[0],signpos[2]); signs=[e for e in st.raw.get('block_entities',[]) if [e.get(k) for k in ('x','y','z')]==list(signpos)]
 expect=['riftstrata.wayfinding.sign.mechanical_yard_'+k for k in ('switch','night','outward')]
 signok=len(signs)==1 and signs[0]['id']=='minecraft:sign' and signs[0].get('is_waxed')==1 and [json.loads(x).get('translate') for x in signs[0]['front_text']['messages'][:3]]==expect
 # Evaluate dry natural exterior in the actual saved map. The direct player leg will
 # confirm native collision/sky/lever; this typed test keeps post-decoration explicit.
 passable=air|{'minecraft:grass','minecraft:tall_grass','minecraft:azure_bluet','minecraft:dandelion'}
 def stand(x,y,z):
  b=state(x,y-1,z)
  return b['Name'] in stable and b.get('Properties',{}).get('waterlogged')!='true' and all(state(x,y+h,z)['Name'] in passable for h in range(4))
 from collections import deque
 h={}
 for i in range(9):
  for j in range(8):
   x,z=-3526-j,-2393+i
   h[i,j]=next((y for y in (124,123,125,122,126,121,127) if stand(x,y,z)),None)
 seen=set();q=deque()
 if h[4,4] is not None:q.append((4,4));seen.add((4,4))
 links=0; escapes=set()
 while q:
  i,j=q.popleft();y=h[i,j];x,z=-3526-j,-2393+i
  if j==0 and 2<=i<=6 and abs(y-124)<=1 and (y>=124 or state(x,125,z)['Name'] in passable):links+=1
  tests=[]
  if i==0:tests.append(('north',x,z-1))
  if i==8:tests.append(('south',x,z+1))
  if j==7:tests.append(('west',x-1,z))
  for edge,u,w in tests:
   if any(stand(u,y+d,w) for d in (0,1,-1)):escapes.add(edge)
  for a,b in ((i+1,j),(i-1,j),(i,j+1),(i,j-1)):
   if (a,b) in h and (a,b) not in seen and h[a,b] is not None and abs(h[a,b]-y)<=1:seen.add((a,b));q.append((a,b))
 spans=[max((e[i] for e in seen),default=-99)-min((e[i] for e in seen),default=99) for i in (0,1)]
 field_ok=len(seen)>=56 and min(spans)>=6 and links>=2 and len(escapes)>=2
 approaches=[]
 for zz in (-2389,-2388):
  for n in (123,124,125):
   for f in range(n-1,n+2):
    if abs(f-124)<=1 and stand(-3519,n,zz) and stand(-3520,f,zz):approaches.append([[-3519,n,zz],[-3520,f,zz]])
 field={'stand_count':sum(y is not None for y in h.values()),'connected':len(seen),'spans':spans,'pad_links':links,'escapes':sorted(escapes),'spawn_col_height':h[4,4],'qualified':field_ok,'natural_heights':[[i,j,y] for (i,j),y in h.items()],'approaches':approaches}
 return {'yard':{'qualified':old_same and not mismatch and footing and signok and field_ok and bool(approaches),'field':field,'origin':pose,'child':c,'all_children':children,'old_same':old_same,'authored_size':len(tm['blocks']),'mismatch':mismatch,'air_drift':air_drift,'foundation':foundation,'footing':footing,'signs':signs,'sign_ok':signok,'boundary':'native stored original pieces, new actual platform and signal blocks; field and gameplay independently checked'}}
def main():
 p=argparse.ArgumentParser();p.add_argument('seed',type=int,choices=list(PLANS));p.add_argument('--trial',default='r1')
 p.add_argument('--port',type=int,default=26972);p.add_argument('--confirmed-slot',action='store_true');q=p.parse_args()
 assert re.fullmatch('[a-z0-9]{1,16}',q.trial) and 1024<q.port<65536
 donor,sites=PLANS[q.seed];donor=R/donor;before=pre(q.seed,donor,sites)
 print('PREFLIGHT_REAL_COLD_YARD',q.seed,{k:25 for k in sites},'files',len(before),flush=True)
 assert sha(PROD)==SHA
 if not q.confirmed_slot:return
 fixture=D/'build/NEVER-SHIP-NaturalSurvey61.jar'
 assert sha(fixture)==(D/'build/SHA256SUMS').read_text().split()[0]
 with socket.socket() as s:s.bind(('127.0.0.1',q.port))
 for _ in range(2):
  n=mem(); print('MEM_GATE',n,flush=True);assert n>=3670016 and shutil.disk_usage(R).free>=170*1024**2 and shutil.disk_usage(D).free>=170*1024**2;time.sleep(1)
 case=D/f'native-{q.seed}-{q.trial}';case.mkdir(); world=case/'Natural61Private'
 shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 assert pre(q.seed,world,sites)==before
 (case/'private-natural61.sentinel').write_text(f'NATURAL61_PRIVATE_PLAYER_GENERATION\n{world.resolve()}\n{q.seed}\n')
 common=R/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(PROD);(case/'mods/NEVER-SHIP.jar').symlink_to(fixture)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text(f'level-name=Natural61Private\nlevel-seed={q.seed}\nserver-ip=127.0.0.1\nserver-port={q.port}\nonline-mode=false\ngamemode=survival\nforce-gamemode=true\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1180m','-XX:ActiveProcessorCount=1','-Dprivatenatural61=true',f'-Dprivatenatural61.seed={q.seed}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=case/'raw.log'; events=[]; reason=[]; start=time.monotonic()
 with raw.open('x') as f:
  proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  lock=threading.Lock()
  def stop(why):
   with lock:
    if reason or proc.poll() is not None:return
    reason.append(why)
    try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
    except OSError:pass
  def watchdog():
   while proc.poll() is None:
    if mem()<1572864 or shutil.disk_usage(D).free<100*1024**2 or shutil.disk_usage(R).free<100*1024**2 or (case/'abort.flag').exists() or time.monotonic()-start>660:stop('safety');return
    time.sleep(1)
  threading.Thread(target=watchdog,daemon=True).start()
  try:
   for line in proc.stdout:
    f.write(line);f.flush()
    if 'NATURAL61 ' in line:
     e=line.split('NATURAL61 ',1)[1].strip();events.append(e);print(e,flush=True)
     if e=='READY_FOR_CLEAN_STOP':stop('observer-terminal')
  finally:
   if proc.poll() is None:stop('finally')
   rc=proc.wait()
 dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())))
 pp=world/'playerdata/19000000-0000-4000-8000-000000001919.dat'
 actor=nbt(pp) if pp.exists() else {}
 import math
 cold_actor=bool(actor and math.dist(actor['Pos'],[-3517.5,124,-2388.5])<.13 and actor['Health']>0 and actor['playerGameType']==0 and not actor.get('Inventory'))
 steps=[e for e in events if e.startswith('YARD_STEP ')]
 try:proof=cold_paths(world,sites,powered=True) if rc==0 else {}
 except (AssertionError,KeyError,ValueError) as e:proof={'yard':{'qualified':False,'cold_hold':repr(e)}}
 cold=bool(proof.get('yard',{}).get('qualified'))
 full=all(Terrain(read_chunk(world/'region',x,z)).full for x,z in grid(-220,-150))
 zero_force=not any(nbt(f)['data'].get('Forced',[]) for f in world.rglob('chunks.dat'))
 clean=rc==0 and len(dims)==4 and reason==['observer-terminal'] and tree(donor)==before and zero_force and full
 complete=clean and cold_actor and cold and len(steps)==43 and len([e for e in events if e.startswith('YARD_PLANT_COLLISION_EMPTY ')])==5 and sum(e.startswith('YARD_LEVER_NATIVE_USE ') for e in events)==1 and sum(e.startswith('YARD_REAL_WORM_CONDITIONS ') for e in events)==1 and any(e.startswith('PASS_YARD_SURVIVAL nodes=43 ') for e in events)
 receipt=dict(seed=q.seed,production_sha=SHA,fixture_sha=sha(fixture),raw_sha=sha(raw),exit=rc,dimensions=dims,stop=reason,events=events,clean=clean,donor_unchanged=tree(donor)==before,forcing=not zero_force,player_cold=actor,player_cold_pass=cold_actor,cold=proof,positive={'yard':complete},boundary='native collision movement roundtrip, genuine lever use and actual loaded sky/ground/night/outward conditions; controlled initial positioning and clock; no Worm issued, no new Boss summoned')
 (case/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(json.dumps({k:v for k,v in receipt.items() if k not in ('events','cold','player_cold')},indent=2))
 raise SystemExit(0 if complete else 1)
if __name__=='__main__':main()
