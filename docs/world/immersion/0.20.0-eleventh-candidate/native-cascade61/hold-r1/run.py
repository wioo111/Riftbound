"""Private; dry preflight is default. --confirmed-slot requires exclusive Forge runtime."""
import argparse, gzip, hashlib, json, re, shutil, socket, subprocess, sys, threading, time
from pathlib import Path
R=Path.cwd(); D=Path(__file__).resolve().parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain, read_chunk, nbt_lite
PLANS={-50119:('qa-bench-current/pregen/-50119/Bench-50119',{'cascade':(-10,-9)})}
SHA='a1ff7a0eaf2906b98ae41c277d770f479d1e3767b1a73c3049c6ae6d9a89271a'
PROD=R/'immersion-spec-20261224/qa-77c836e7/PRIVATE-IMMERSION-77c836e7-complete.jar'
def sha(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def force(w):
 p=w/'data/chunks.dat'
 return nbt(p)['data'].get('Forced',[]) if p.exists() else []
def grid(x,z):return {(i,j) for i in range(x-1,x+2) for j in range(z-1,z+2)}
def pre(seed,world,sites):
 assert nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']==seed and not force(world)
 assert cascade_cold(world,sites['cascade'])['qualified']
 return tree(world)
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def cascade_cold(world,site):
 from collect_saved_population import palette
 t=Terrain(read_chunk(world/'region',*site)); assert t.full
 x,y,z=-151,24,-135
 def st(a,b,c):
  return palette(t.section[b//16]['block_states'],(b%16)*256+(c%16)*16+a%16,4)
 def state(dx,dy,dz):return st(x+dx,y+dy,z+dz)
 typed=state(0,0,0)['Name']=='minecraft:tuff' and state(0,3,0)['Name']=='minecraft:glass' and all(state(dx,dy,dz)['Name']=='minecraft:glass' for dy in (1,2) for dx,dz in ((-1,0),(1,0),(0,-1),(0,1))) and all(state(0,dy,0)['Name']=='minecraft:water' and state(0,dy,0).get('Properties',{}).get('level')==level for dy,level in ((1,'8'),(2,'0')))
 sources=[(dx,dy,dz) for dy in range(-2,5) for dx in range(-4,5) for dz in range(-4,5) if abs(dx)+abs(dz)>=2 and state(dx,dy,dz)['Name']=='minecraft:water' and state(dx,dy,dz).get('Properties',{}).get('level')=='0']
 air={'minecraft:air','minecraft:cave_air','minecraft:void_air'};floor={'minecraft:stone','minecraft:granite','minecraft:diorite','minecraft:andesite','minecraft:tuff','minecraft:deepslate','minecraft:calcite','minecraft:dripstone_block','minecraft:moss_block'}
 lane=[[-153,24,j] for j in range(-137,-132)];safe=all(t.block(a,b-1,c) in floor and t.block(a,b,c) in air and t.block(a,b+1,c) in air for a,b,c in lane)
 return {'qualified':typed and len(sources)>=2 and safe and t.biome(x,y,z) in {'minecraft:lush_caves','minecraft:dripstone_caves'},'seal12':typed,'native_sources':sources,'lane':lane,'dry':safe,'actual_cold_FULL':True}
def cold_paths(world,sites):
 return {k:cascade_cold(world,site) for k,site in sites.items()}
def main():
 p=argparse.ArgumentParser();p.add_argument('seed',type=int,choices=list(PLANS));p.add_argument('--trial',default='r1')
 p.add_argument('--port',type=int,default=26972);p.add_argument('--confirmed-slot',action='store_true');q=p.parse_args()
 assert re.fullmatch('[a-z0-9]{1,16}',q.trial) and 1024<q.port<65536
 donor,sites=PLANS[q.seed];donor=R/donor;before=pre(q.seed,donor,sites)
 print('PREFLIGHT_REAL_EXISTING_CASCADE',q.seed,{k:9 for k in sites},'files',len(before),flush=True)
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
 real={}
 for site in sites:
  real[site]=sum(e.startswith('SURVIVAL_STEP ') for e in events)==9 and all(Terrain(read_chunk(world/'region',i,j)).full for i,j in grid(*sites[site]))
 complete=rc==0 and len(dims)==4 and all(real.values()) and any(e.startswith('PASS_SURVIVAL_CASCADE') for e in events) and not force(world) and tree(donor)==before and reason==['observer-terminal']
 pts=world/'playerdata/61000000-0000-4000-8000-000000006200.dat'
 player=nbt(pts) if pts.exists() else {}
 import math
 cold_player=bool(player and math.dist(player['Pos'],[-152.5,24,-136.5])<.11 and player['Health']>0 and not player['Inventory'] and player['playerGameType']==0)
 complete=complete and cold_player
 proof=cold_paths(world,sites) if complete else {}
 positives={k:bool(v.get('strict_positive',v.get('qualified',False))) for k,v in proof.items()}
 receipt=dict(seed=q.seed,production_sha=SHA,fixture_sha=sha(fixture),raw_sha=sha(raw),exit=rc,dimensions=dims,stop=reason,
   events=events,new_full_windows=real,clean=complete,donor_unchanged=tree(donor)==before,forcing=False,
   eligible_denominator='21 steps in prior real natural groove; no new generation claim',
   positive=positives,cold=proof,player_cold=player,player_cold_pass=cold_player)
 (case/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(json.dumps({k:v for k,v in receipt.items() if k not in ('events','cold')},indent=2))
 raise SystemExit(0 if complete and all(positives.values()) else 1)
if __name__=='__main__':main()
