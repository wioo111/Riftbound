from pathlib import Path
import argparse,json,time,socket,sys,shutil,hashlib,subprocess,threading,re
from preflight import D,W,R,DONOR,ACTOR,WHALE,SENTINEL,pre,tree,conditions,entities,anchor,nbt,pins
sha=pins.b.h
CLONE='WhaleRelog63Synthetic'
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def result_cold(world):
 assert conditions(world)==[12001,'true','true',[]]
 mob=dict(entities(world));whale=mob[WHALE]
 assert whale['id']=='riftstrata:floating_whale' and anchor(whale['CruiseAnchor'])==[371,73,-14] and whale['Health']==24 and SENTINEL not in mob
 d=nbt(world/'level.dat')['Data'];p=nbt(world/'playerdata'/f'{ACTOR}.dat')
 assert d['Difficulty']==2 and p['Dimension']=='riftstrata:far_rift' and p['Health']>0 and p['playerGameType']==0
 assert sum((a-b)**2 for a,b in zip(p['Pos'],[355.5,79,-35.5]))<.18**2
 return dict(whale_uuid=WHALE,anchor=anchor(whale['CruiseAnchor']),whale_pos=whale['Pos'],whale_HP=whale['Health'],sentinel_not_saved_in_bounded_scope=True,actor_uuid=ACTOR,actor_pos=p['Pos'],actor_HP=p['Health'],difficulty_restored='NORMAL',forced=[])
def main():
 p=argparse.ArgumentParser();p.add_argument('--verify',action='store_true');p.add_argument('--fixture-sha');p.add_argument('--port',type=int,default=26976);p.add_argument('--confirmed-slot',action='store_true');a=p.parse_args()
 good=pre();assert json.loads(json.dumps(good))==json.loads((D/'donor.json').read_text())
 print('STATIC_PREFLIGHT',good['tree'],good['native_spawn_raw'],flush=True)
 if a.verify:return
 assert a.confirmed_slot and 1024<a.port<65536
 selected=pins.select('7f');fix=D/'build-peace-7f941a/NEVER-SHIP-WhaleRelog63.jar';assert a.fixture_sha==sha(fix)
 with socket.socket() as q:q.bind(('127.0.0.1',a.port))
 for _ in range(2):
  m=mem();print('MEM_GATE',m,flush=True);assert m>=3670016;time.sleep(1)
 folder=D/'native-7f-peace2';folder.mkdir();world=folder/CLONE
 shutil.copytree(DONOR,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(DONOR)==tree(world)==good['tree']
 (folder/'private-relog63.sentinel').write_text(good['tree'][1]+'\n')
 (folder/'mods').mkdir()
 for f in (selected['jar'],fix):shutil.copy2(f,folder/'mods'/f.name)
 common=R/'qa-common';(folder/'libraries').symlink_to(common/'forge-server/libraries')
 (folder/'eula.txt').write_text('eula=true\n')
 (folder/'server.properties').write_text(f'level-name={CLONE}\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nnetwork-compression-threshold=-1\nmax-tick-time=-1\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dprivatewhalerelog63=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=folder/'raw.log';why=[];terms=[]
 with raw.open('w') as f:
  p=subprocess.Popen(cmd,cwd=folder,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  lock=threading.Lock()
  def stop(reason):
   with lock:
    if why or p.poll() is not None:return
    why.append(reason)
    try:p.stdin.write('stop\n');p.stdin.flush()
    except OSError:pass
  def guard():
   start=time.monotonic()
   while p.poll() is None:
    if mem()<1536*1024 or (folder/'abort.flag').exists() or time.monotonic()-start>360:stop('safety');return
    time.sleep(1)
  threading.Thread(target=guard,daemon=True).start()
  try:
   for l in p.stdout:
    f.write(l);f.flush()
    if l.startswith('RELOG63_NATIVE '):
     terms.append(l);print(l.rstrip(),flush=True)
     if 'COMPLETE_FOR_STOP' in l:stop('observer-terminal')
   rc=p.wait()
  finally:
   if p.poll() is None:stop('finally');p.wait()
 receipt={'prod':selected['sha'],'fixture':a.fixture_sha,'raw_sha':sha(raw),'source_unchanged':tree(DONOR)==good['tree'],'java_exit':rc,'stop':why,'all_dimensions_saved':'All dimensions are saved' in raw.read_text()}
 try:
  assert rc==0 and receipt['source_unchanged'] and receipt['all_dimensions_saved'] and why==['observer-terminal']
  assert any('NORMAL_RELOG_TERMINAL exactLiveSameUuid=true actorNoReposition=true' in l for l in terms) and any('RESTORED_NORMAL difficulty=NORMAL' in l for l in terms)
  assert any('PEACE_AFTER nativeTicks=60 difficulty=PEACEFUL' in l for l in terms)
  assert any(' RESULT status=PASS ' in l for l in terms)
  receipt.update(cold=result_cold(world),status='PASS')
 except Exception as x:receipt.update(status='HOLD',reason=repr(x),last_observations=terms[-8:])
 (folder/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(receipt['status'],flush=True)
 if receipt['status']!='PASS':raise SystemExit(1)
if __name__=='__main__':main()
