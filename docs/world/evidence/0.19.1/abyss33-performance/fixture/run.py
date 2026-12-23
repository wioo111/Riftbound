"""Serial A/B runner. Does not start unless given an explicit test arm and slot."""
from hashlib import sha256
from pathlib import Path
import json,math,queue,re,shutil,subprocess,sys,threading,time
D=Path(__file__).resolve().parent;R=D.parent
sys.path[:0]=[str(R/'qa-abyss-kelp-worker'),str(R/'qa-repo/tools/world')]
import run_k1 as k1
from probe_abyss_v013 import Regions
B=k1.batch
M=R/'qa-bench-current/pregen/-50119/Bench-50119'
JARS={
 'A':('65a1bc51','478aa3c0695637aab07b146824f2432bc8c9b3db0d3154571e263b29c93210dd'),
 'B':('359395f7','a8959cc7185472396d597cf822f355a20c62c6a9300314cdb62ac28a08653b92'),
}
PASS={'minecraft:water','minecraft:bubble_column','minecraft:air','minecraft:cave_air','minecraft:kelp','minecraft:kelp_plant',
      'minecraft:seagrass','minecraft:tall_seagrass'}
PATH=[(899,y,-1832) for y in range(28,20,-1)]
PATH=[(899,28,-1831)]+PATH+[(899,21,z) for z in range(-1831,-1826)]+[(899,20,z) for z in range(-1827,-1823)]+[(900,20,z) for z in range(-1824,-1821)]

def method():
 assert B.seed(M)==-50119 and not B.force(M)
 assert 'All dimensions are saved' in (M.parent/'pregen.log').read_text()
 assert all(B.read_chunk(M/k,x,z) is None for k in ('region','entities','poi')
            for x in range(51,60) for z in range(-119,-110))
 assert len(PATH)==21 and all(sum(abs(i-j) for i,j in zip(a,b))==1 for a,b in zip(PATH,PATH[1:]))
 j={k:R/f'qa-integrated-20261223/offline-{src}-full/riftstrata-0.19.1-candidate-complete.jar' for k,(src,_) in JARS.items()}
 assert all(B.sha(p)==JARS[k][1] for k,p in j.items())
 # Scope hash includes every existing region file for a genuinely identical donor.
 inv={str(p.relative_to(M)):B.sha(p) for p in sorted(M.rglob('*')) if p.is_file() and p.name!='session.lock'}
 return j,sha256(json.dumps(inv,sort_keys=True).encode()).hexdigest()
def route(world):
 r=Regions(world/'region')
 assert all(r.block(x,y+h,z) in PASS for x,y,z in PATH for h in (0,1))
 assert r.block(900,20,-1821)=='minecraft:chest'
 assert r.block(899,28,-1831)==r.block(899,29,-1831)=='minecraft:air'
 assert r.block(899,27,-1831)=='minecraft:smooth_stone'
 return dict(path=PATH,forward=20,return_moves=20,geometric_only=True,dry_return=True)
def stats(v):
 s=sorted(v);assert s and s[0]>0
 return dict(n=len(s),p50_ms=s[math.ceil(.50*len(s))-1]/1e6,p95_ms=s[math.ceil(.95*len(s))-1]/1e6,max_ms=s[-1]/1e6)

def main():
 if sys.argv[1:]==['--preflight']:
    j,inventory=method()
    print(json.dumps(dict(mother_sha=inventory,seed=-50119,arms={k:str(p) for k,p in j.items()},blank=81,
          boundaries=[864,-1856,911,-1809],target_full=9,thermal_roundtrip_geometry_steps=len(PATH)*2-2),indent=2))
    return
 arm,port,tag,probe_sha=sys.argv[1:]
 assert arm in JARS and 1024<int(port)<65536 and re.fullmatch(r'[-_A-Za-z0-9]{1,40}',tag)
 j,inventory=method()
 probe=D/'NEVER-SHIP-AbyssPerf33.jar';assert B.sha(probe)==probe_sha and B.mem()>=4400000
 time.sleep(2)
 assert B.mem()>=4400000
 folder=D/tag;folder.mkdir();world=folder/'AbyssPerf33Synthetic'
 shutil.copytree(M,world,ignore=shutil.ignore_patterns('session.lock'))
 (folder/'libraries').symlink_to(R/'qa-common/forge-server/libraries')
 (folder/'mods').mkdir();(folder/'mods/Riftstrata.jar').symlink_to(j[arm]);(folder/'mods/NEVER-SHIP-AbyssPerf33.jar').symlink_to(probe)
 (folder/'config').mkdir();(folder/'config/fml.toml').write_text('versionCheck=false\n')
 (folder/'eula.txt').write_text('eula=true\n')
 (folder/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nlevel-name={world.name}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
 java=next((R/'qa-common/jdk').glob('*/bin/java'))
 p=subprocess.Popen([str(java),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m','-Dabyssperf33qa=true',
   '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=folder,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
 q=queue.Queue()
 def read():
    for l in p.stdout:q.put(l)
    q.put(None)
 threading.Thread(target=read,daemon=True).start()
 started=time.monotonic();attempt=False;closed=None;why=None;events=[]
 def stop(err):
    nonlocal closed,why
    if closed is not None:return
    closed=time.monotonic();why=err
    if p.poll() is None:
        try:p.stdin.write(('save-all flush\n' if err is None else '')+'stop\n');p.stdin.flush()
        except BrokenPipeError:pass
 with (folder/'raw.log').open('w') as log:
  try:
   while True:
    try:l=q.get(timeout=1)
    except queue.Empty:l=''
    if l is None:break
    log.write(l);log.flush()
    if not attempt and 'Done (' in l and closed is None:
        attempt=True;p.stdin.write('abyssperf33\n');p.stdin.flush()
    if 'ABYSS_PERF33 ' in l:
        event=l.split('ABYSS_PERF33 ',1)[1].strip();events.append(event)
        if event.startswith('DONE '):stop(None if 'DONE forced=0 steady_ticks=200 warm_discard=80'==event else 'forced/samples')
        elif event.startswith('HOLD '):stop(event)
    if B.mem()<1572864 or time.monotonic()-started>530:stop('memory or deadline')
    if closed is not None and time.monotonic()-closed>180:p.terminate();why='unclean shutdown';break
  finally:
   stop('no completion')
   rc=p.wait(timeout=50)
 dims=sorted(set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',
   (folder/'raw.log').read_text().split('Stopping server')[-1])))
 assert rc==0 and why is None and len(dims)==4 and not B.force(world) and method()[1]==inventory
 site,_=k1.setup(-50119)
 cold=k1.inspect(site,world)
 assert cold['full_chunks']==9 and cold['saved_native_kelp_cells']==(0 if arm=='A' else 59)
 full=next(v for v in events if v.startswith('FULL '))
 phase=next(v for v in events if v.startswith('GENERATING_RAW_NS '))
 steady=next(v for v in events if v.startswith('STEADY_RAW_NS '))
 assert len(steady.split()[1].split(','))==200
 receipt=dict(arm=arm,production_sha=JARS[arm][1],source_inventory=inventory,observer=probe_sha,gen_report=full,
    generation=stats(list(map(int,phase.split()[1].split(',')))),steady=stats(list(map(int,steady.split()[1].split(',')))),
    thermal=cold,route=route(world),forced=[],dimensions=dims,exit=rc,raw_sha=B.sha(folder/'raw.log'))
 (folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print('ABYSS33_PERF_COLD_PASS',arm,json.dumps({k:receipt[k] for k in ('gen_report','generation','steady')}))

if __name__=='__main__':main()
