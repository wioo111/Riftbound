"""Same saved natural world, two independent original short boundary traversals."""
import argparse,gzip,hashlib,json,math,re,shutil,socket,subprocess,sys,threading,time
from pathlib import Path
R=Path.cwd();D=Path(__file__).resolve().parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain,read_chunk,nbt_lite,palette
DONOR=Path('/tmp/rift35-remaining/exact-58ef/native-minus/CorruptionTwo35Synthetic')
prod=R/'qa-integrated-20261223/offline-62407f22-full/riftstrata-0.19.1-candidate-complete.jar'
SHA='b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0'
fixture=D/'build/NEVER-SHIP-BoundaryWalk61.jar'
ROUTES={
 'corruption':[(-399+i,-18,-459) for i in range(13)],
 'crimson':[(-202,20-i,-476) for i in range(16)]
}
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
def sh(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(w):return {str(p.relative_to(w)):sh(p) for p in sorted(w.rglob('*')) if p.is_file() and p.name!='session.lock'}
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def forced(w):
 f=w/'data/chunks.dat'
 return nbt(f)['data'].get('Forced',[]) if f.exists() else []
def cold(w):
 assert nbt(w/'level.dat')['Data']['WorldGenSettings']['seed']==-50119 and not forced(w)
 scope={(x//16,z//16) for rr in ROUTES.values() for x,_,z in rr}|{(-26,-28),(-14,-31)}
 chunks={q:Terrain(read_chunk(w/'region',*q)) for q in scope}
 # Explicit known two surrounding original structures, independent of the short boundary transects.
 full={q:t for q,t in chunks.items() if t.full}
 def get(x,y,z):
  c=full[x//16,z//16]; raw=c.section[y//16]['block_states']
  return palette(raw,(y%16)*256+(z%16)*16+x%16,4)
 result={}
 for arm, rr in ROUTES.items():
  rows=[]
  for x,y,z in rr:
   feet,head,below=(get(x,y+i,z) for i in (0,1,-1))
   if arm=='crimson':
    assert feet['Name']=='minecraft:ladder' and feet.get('Properties',{}).get('waterlogged')=='false'
    assert head['Name']=='minecraft:ladder' and head.get('Properties',{}).get('waterlogged')=='false'
   else:
    assert feet['Name'] in AIR and head['Name'] in AIR and below['Name'] not in AIR|{'minecraft:water','minecraft:lava'}
   rows.append(dict(pos=[x,y,z],four_block_quart=full[x//16,z//16].biome(x,y,z),states=[feet,head,below]))
  assert rows[0]['four_block_quart']=={'corruption':'riftstrata:corruption','crimson':'minecraft:sparse_jungle'}[arm]
  assert rows[-1]['four_block_quart']=={'corruption':'minecraft:forest','crimson':'riftstrata:crimson'}[arm]
  result[arm]=rows
 result['structures']={','.join(map(str,q)):t.raw['structures'] for q,t in full.items()}
 return result
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def main():
 p=argparse.ArgumentParser();p.add_argument('--confirmed-slot',action='store_true');p.add_argument('--trial',default='r1');p.add_argument('--port',type=int,default=26972);a=p.parse_args()
 assert re.fullmatch('[a-z0-9]{1,16}',a.trial) and 1024<a.port<65536 and sh(prod)==SHA
 typed=cold(DONOR);before=tree(DONOR)
 print('BOUNDARY35_PREFLIGHT',len(before),{k:(len(typed[k]),typed[k][0]['four_block_quart'],typed[k][-1]['four_block_quart']) for k in ROUTES},flush=True)
 if not a.confirmed_slot:return
 assert sh(fixture)==(D/'build/SHA256SUMS').read_text().split()[0]
 with socket.socket() as s:s.bind(('127.0.0.1',a.port))
 for _ in range(2):n=mem();print('MEM_GATE',n,flush=True);assert n>=3670016;time.sleep(1)
 case=D/f'native-boundary35-{a.trial}';case.mkdir();world=case/'Boundary35Private'
 shutil.copytree(DONOR,world,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(world)==before
 (case/'private-boundary35.sentinel').write_text(f'BOUNDARY35_NATURAL_COPY\n{world.resolve()}\n-50119\n')
 (case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(prod);(case/'mods/NEVER-SHIP.jar').symlink_to(fixture)
 common=R/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text(f'level-name=Boundary35Private\nlevel-seed=-50119\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\ngamemode=survival\nforce-gamemode=true\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivateboundary35=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 events=[];reason=[]; raw=case/'raw.log'; start=time.monotonic()
 with raw.open('x') as f:
  q=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  lock=threading.Lock()
  def stop(c):
   with lock:
    if reason or q.poll() is not None:return
    reason.append(c)
    try:q.stdin.write('save-all flush\nstop\n');q.stdin.flush()
    except OSError:pass
  def check():
   while q.poll() is None:
    if mem()<1572864 or (case/'abort.flag').exists() or time.monotonic()-start>390:stop('safety');return
    time.sleep(1)
  threading.Thread(target=check,daemon=True).start()
  try:
   for ln in q.stdout:
    f.write(ln);f.flush()
    if 'BOUNDARY35 ' in ln:
     e=ln.split('BOUNDARY35 ',1)[1].strip();events.append(e);print(e,flush=True)
     if e=='STOP_READY':stop('observer-terminal')
  finally:
   if q.poll() is None:stop('finally')
   code=q.wait()
 dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())))
 good={k: sum(s.startswith(f'NODE site={k} ') for s in events)==2*len(v)-1 and sum(s.startswith(f'PASS site={k} ') for s in events)==1 for k,v in ROUTES.items()}
 actor={}
 for i,k in enumerate(ROUTES):
  f=world/'playerdata'/f'35000000-0000-4000-8000-00000000354{i+1}.dat'
  if f.is_file():
   data=nbt(f); anchor=ROUTES[k][0]; ok=math.dist(data['Pos'],[anchor[0]+.5,anchor[1],anchor[2]+.5])<.2 and data['playerGameType']==0 and data['Health']>0
   actor[k]={'pos':data['Pos'],'hp':data['Health'],'at_return':ok}
 aft=cold(world)
 result=dict(prod=SHA,fixture=sh(fixture),raw=sh(raw),java_exit=code,dimensions=dims,events=events,stop=reason,
    live_boundary_arms=good,cold_actor=actor,typed_dry_route_and_structures_unchanged=aft==typed,donor_unchanged=tree(DONOR)==before,initial_typed=typed)
 result['pass']=code==0 and len(dims)==4 and reason==['observer-terminal'] and all(good.values()) and aft==typed and tree(DONOR)==before and len(actor)==2 and all(v['at_return'] for v in actor.values())
 (case/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
 raise SystemExit(0 if result['pass'] else 1)
if __name__=='__main__':main()
