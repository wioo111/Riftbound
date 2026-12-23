"""Private; dry preflight is default. --confirmed-slot requires exclusive Forge runtime."""
import argparse, gzip, hashlib, json, re, shutil, socket, subprocess, sys, threading, time
from pathlib import Path
R=Path.cwd(); D=Path(__file__).resolve().parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain, read_chunk, nbt_lite
PLANS={
 2029:('qa-events-20261223/tremor/run/TremorNativeSynthetic',{'crystal':(-5,26)}),
 12001:('/tmp/rift61-grove-native-second/native-12001-grove2/Natural61Private',
        {'grove':(-230,-98)}),
}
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
 assert grove_cold(world,sites['grove'])['qualified']
 return tree(world)
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def grove_cold(world, site):
    cx,cz=site
    t=Terrain(read_chunk(world/'region',cx,cz)); assert t.full
    plan={}
    for y in range(7):
      for x in (0,1):
        for z in (0,1):plan[x,y,z]='minecraft:dark_oak_log'
    for d in range(-3,4):
      for y in range(4-abs(d)):
        plan.setdefault((d,y,0),'minecraft:rooted_dirt');plan.setdefault((0,y,d),'minecraft:rooted_dirt')
    plan[0,7,0]='minecraft:moss_block'
    for y in range(5):plan[3,y,3]='minecraft:dark_oak_log'
    plan[2,0,3]='minecraft:rooted_dirt';plan[2,4,3]='minecraft:dark_oak_log';plan[3,5,3]='minecraft:moss_block'
    assert len(plan)==55
    air={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
    floor={'minecraft:'+k for k in ('stone','deepslate','andesite','granite','diorite','tuff','dirt','grass_block','podzol','coarse_dirt','rooted_dirt','mycelium','moss_block')}
    host={'minecraft:old_growth_spruce_taiga','minecraft:dark_forest'}
    def rot(a,b,c,r):return [(a,b,c),(-c,b,a),(-a,b,-c),(c,b,-a)][r]
    hits=[]
    for x in range(cx*16+5,cx*16+11):
      for z in range(cz*16+5,cz*16+11):
        for y in range(-63,312):
          if t.block(x,y+7,z)!='minecraft:moss_block' or t.biome(x,y,z) not in host:continue
          for r in range(4):
            def block(a,b,c):
              u,v,w=rot(a,b,c,r);return t.block(x+u,y+v,z+w)
            if not all(block(*v)==m for v,m in plan.items()):continue
            footing=all(block(a,-1,c) in floor for a,b,c in plan if b==0)
            lanes=[]
            for side in (-1,1):
              coords=[rot(i,0,4*side,r) for i in range(-5,6)]
              if all(block(i,-1,4*side) in floor and block(i,0,4*side) in air and block(i,1,4*side) in air for i in range(-5,6)):
                lanes.append([[x+a,y,z+c] for a,b,c in coords])
            hits.append({'origin':[x,y,z],'rot':r,'signature':55,'floor':footing,'dry_lanes':lanes})
    return {'qualified':any(h['floor'] and h['dry_lanes'] for h in hits),'hits':hits,'actual_cold_FULL':True,'boundary':'cold typed continuity only, not actual survival travel'}

def cold_paths(world,sites):
 # Load existing validators with their known private source roots. These are offline.
 import importlib.util
 def module(name,path):
  spec=importlib.util.spec_from_file_location(name,path); v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v);return v
 b=module('native61_existing_batch',R/'qa-landform61-guard-worker/batch.py')
 known={}
 for k in sites:
  try:
   if k=='grove':known[k]=grove_cold(world,sites[k])
   if k=='crystal':known[k]=b.inspect(b.S['cr'],world)
   if k=='seep':known[k]=b.inspect(b.S['s2'],world)
   if k=='obsidian':
    b.world=world; v=b.read_site(['obsidian',370,124,5929,86,1991]);v['qualified']=b.positive(v);known[k]=v
   if k=='glade':
    sys.path.insert(0,str(R/'qa-glade61-player/low-profile'))
    lo=module('native61_existing_glade',R/'qa-glade61-player/low-profile/cold_low.py')
    v=lo.arm(world);v['strict_positive']=bool(v['qualified'] or v['low_observed']);known[k]=v
  except (AssertionError,OSError,ValueError,KeyError,subprocess.CalledProcessError) as e:
   known[k]={'qualified':False,'cold_validator_hold':repr(e)}
 return known
def main():
 p=argparse.ArgumentParser();p.add_argument('seed',type=int,choices=list(PLANS));p.add_argument('--trial',default='r1')
 p.add_argument('--port',type=int,default=26972);p.add_argument('--confirmed-slot',action='store_true');q=p.parse_args()
 assert re.fullmatch('[a-z0-9]{1,16}',q.trial) and 1024<q.port<65536
 donor,sites=PLANS[q.seed];donor=R/donor;before=pre(q.seed,donor,sites)
 print('PREFLIGHT_REAL_EXISTING_GROVE',q.seed,{k:25 for k in sites},'files',len(before),flush=True)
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
  real[site]=sum(e.startswith('SURVIVAL_STEP ') for e in events)==21 and all(Terrain(read_chunk(world/'region',i,j)).full for i,j in grid(*sites[site]))
 complete=rc==0 and len(dims)==4 and all(real.values()) and any(e.startswith('PASS_SURVIVAL_GROVE') for e in events) and not force(world) and tree(donor)==before and reason==['observer-terminal']
 pts=world/'playerdata/61000000-0000-4000-8000-000000006199.dat'
 player=nbt(pts) if pts.exists() else {}
 import math
 cold_player=bool(player and math.dist(player['Pos'],[-3678.5,68,-1556.5])<.11 and player['Health']==20 and not player['Inventory'] and player['playerGameType']==0)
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
