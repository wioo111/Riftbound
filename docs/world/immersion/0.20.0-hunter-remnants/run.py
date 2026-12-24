"""No generation API/commands; two serial real Forge processes, independent cold clone and exact source check."""
from pathlib import Path
from functools import lru_cache
import argparse,fcntl,gzip,hashlib,io,json,os,re,shutil,socket,struct,subprocess,sys,threading,time,zlib,zipfile,uuid
WS=Path('/workspace/scratch/8b668d397669'); D=Path(__file__).resolve().parent
DONOR=WS/'qa-bell-route-20261223/seed-scaffold/BellSeedScaffoldSynthetic'
DONOR_TREE='f3d7ce853d43d72be2196f85c2a296d35bc64df631feef4b7139a0f9e1b95288'
WHO='25900000-0000-4000-8000-000000012001'
TEMPLATE='c25dd0cbc2aff69e5b3619f66e2e939bbd024d3388253ee4e882954f4d768778'
POOL='c2af43c4918d3e64ced7bf057db62db5f2088f43c0e527e1469f9d900c37f961'
SITE='data/riftstrata/structures/wild_badlands/settlement_'
BASE_B='23872658ddeac1eab5f93fd792451abc7d7a625308d36c56960dffe260291f15'
def H(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def tree(w):
 assert w.is_dir() and not any(f.is_symlink() for f in w.rglob('*'))
 files={str(p.relative_to(w)):H(p) for p in w.rglob('*') if p.is_file() and p.name!='session.lock'}
 return len(files),hashlib.sha256(json.dumps(files,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
def disk():return min(shutil.disk_usage(q).free for q in (D,WS))//(1024**2)
def conflicts():
 result=[]
 for q in Path('/proc').glob('[0-9]*/comm'):
  try:
   v=q.read_text().strip().casefold()
   if v in ('java','javaw','javac','xorg','xvfb','minecraft'):result.append(v)
  except OSError:pass
 return result
def gate(extra=0):
 for _ in range(2):
  m=mem();f=disk();c=conflicts();print('GATE',m,f,c,flush=True)
  assert m>=3670016+extra and f>=170 and not c
  time.sleep(1)
code=(WS/'qa-wildlife-20261223/native-cave-route-readback.py').read_text()
exec(code[code.index('def nbt('):code.index('AIR=')])
def check_origin(world):
 global LEVEL
 LEVEL=world;chunk.cache_clear()
 data=nbt(gzip.decompress((world/'level.dat').read_bytes()))['Data']
 assert data['WorldGenSettings']['seed']==12001 and data['Difficulty']==2
 for f in world.rglob('chunks.dat'):
  assert not nbt(gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[])
def preflight():
 assert tree(DONOR)==(10,DONOR_TREE);check_origin(DONOR)
 missing=[(store,x,z) for store in ('region','entities','poi') for x in range(347,356) for z in range(46,55) if chunk(store,x,z) is not None]
 assert not missing,missing
 print('DONOR original exact',tree(DONOR),'243 chunk-store entries absent, no tickets')
def uid(n):return str(uuid.UUID(bytes=b''.join(struct.pack('>i',x) for x in n)))
def cold_world(world,frames,raw):
 check_origin(world)
 box=[5574,72,766,5616,89,800]
 for x in range(348,352):
  for z in range(47,51):
   row=chunk('region',x,z);assert row is not None and row['Status']=='minecraft:full'
 st=chunk('region',351,50)['structures']['starts']['riftstrata:wild_badlands_settlement']
 assert st['id']=='riftstrata:wild_badlands_settlement' and len(st['Children'])==1
 p=st['Children'][0]
 assert [p['PosX'],p['PosY'],p['PosZ']]==[5616,72,800] and p['rotation']=='CLOCKWISE_180' and p['BB']==box
 assert p['pool_element']['location']=='riftstrata:wild_badlands/settlement_a' and p['pool_element']['processors']=='riftstrata:long_night/frame_anchor'
 entities=[]
 for x in range(347,353):
  for z in range(46,52):
   e=chunk('entities',x,z)
   if e:entities.extend(e.get('Entities',[]))
 assert not any(e.get('id')=='minecraft:item_frame' and ([e.get('TileX'),e.get('TileY'),e.get('TileZ')] in ([5608,81,785],[5608,81,791]) or uid(e['UUID']) in frames) for e in entities)
 from collections import defaultdict
 drops={}
 for row in entities:
  if row.get('id')=='minecraft:item':
   ident=uid(row['UUID'])
   if ident in set(re.findall(r'HUNTER259 DROP index=\d uuid=([a-f0-9-]+)',raw)):drops[ident]=row['Item']
 resident_ids=('riftstrata:bell_keeper','riftstrata:ash_feather_hunter','riftstrata:corpse_dog','riftstrata:bone_stitcher')
 residents=defaultdict(list)
 for e in entities:
  if e.get('id') in resident_ids:
   x,y,z=e['Pos']
   if 5566<=x<=5625 and 68<=y<=93 and 758<=z<=809:residents[e['id']].append(uid(e['UUID']))
 assert set(residents)==set(resident_ids) and all(len(v)==1 for v in residents.values())
 state=[]
 # read exact backing and slit from the independently closed .mca bytes
 import sys
 sys.path.insert(0,str(WS/'qa-repo/tools/world'));from probe_abyss_v013 import Regions
 rr=Regions(world/'region')
 for xyz,expected in [((5608,81,786),'minecraft:dark_oak_planks'),((5608,81,790),'minecraft:dark_oak_planks'),((5611,80,790),'minecraft:air'),((5608,81,785),'minecraft:air'),((5608,81,791),'minecraft:air')]:
  v=rr.block(*xyz);assert v==expected,(xyz,v);state.append((xyz,v))
 pd=nbt(gzip.decompress((world/'playerdata'/f'{WHO}.dat').read_bytes()))
 assert pd['playerGameType']==0 and pd['Health']>=9 and all(abs(a-b)<.35 for a,b in zip(pd['Pos'],[5609.5,79,792.5]))
 # Items may be auto-picked through vanilla. Count only the actual four recorded world drops
 # plus original empty synthetic inventory; unrelated extra arrows are intentionally a HOLD.
 totals={'minecraft:arrow':0,'minecraft:shield':0,'minecraft:item_frame':0}
 for item in [*drops.values(),*pd.get('Inventory',[])]:
  name=item.get('id')
  if name not in totals:continue
  if name=='minecraft:shield':assert item.get('tag',{}).get('Damage')==335
  totals[name]+=item['Count']
 assert totals=={'minecraft:arrow':1,'minecraft:shield':1,'minecraft:item_frame':2},totals
 return dict(root=st,removedFrames=frames,retainedDropEntities=drops,persistedDropAndPickupTotals=totals,residents=dict(residents),actualBlocks=state,player={k:pd.get(k) for k in ('Pos','Health','playerGameType','Inventory')},tree=tree(world))
def copy_closed(src,dst):
 assert tree(src)
 lock=src/'session.lock'
 if lock.exists():
  with lock.open('rb') as f:
   fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB);shutil.copytree(src,dst,ignore=shutil.ignore_patterns('session.lock'))
 else:shutil.copytree(src,dst,ignore=shutil.ignore_patterns('session.lock'))
 assert tree(src)==tree(dst)
def main():
 p=argparse.ArgumentParser()
 p.add_argument('arm',choices=['preflight','warm','cold']);p.add_argument('prod',type=Path,nargs='?');p.add_argument('observer',type=Path,nargs='?');p.add_argument('--root-approved',action='store_true');a=p.parse_args()
 preflight()
 if a.arm=='preflight':return
 assert a.root_approved and a.prod and a.observer
 prod=a.prod.resolve(strict=True);obs=a.observer.resolve(strict=True)
 assert H(prod)==os.environ['PROD_SHA'] and H(obs)==os.environ['OBSERVER_SHA']
 with zipfile.ZipFile(prod) as z:
  assert hashlib.sha256(z.read(SITE+'a.nbt')).hexdigest()==TEMPLATE
  assert hashlib.sha256(z.read(SITE+'b.nbt')).hexdigest()==BASE_B
  assert hashlib.sha256(z.read('data/riftstrata/worldgen/template_pool/wild_badlands/settlement.json')).hexdigest()==POOL
  assert not any(k.startswith('privateqa/') for k in z.namelist())
 R=D/('native-'+a.arm);assert not R.exists()
 warm=D/'native-warm'
 before=None;expect=[]
 if a.arm=='cold':
  receipt=json.loads((warm/'receipt.json').read_text());assert receipt['strictPass'] and receipt['exit']==0 and receipt['prod']==H(prod) and receipt['observer']==H(obs)
  src=warm/'Hunter259Synthetic';before=tree(src);assert list(before)==receipt['cold']['tree'];expect=receipt['frames'];assert len(expect)==2
 else:src=DONOR;before=tree(src)
 gate((sum(q.stat().st_size for q in src.rglob('*') if q.is_file())+prod.stat().st_size+obs.stat().st_size+1023)//1024)
 R.mkdir();world=R/'Hunter259Synthetic';copy_closed(src,world)
 (R/'mods').mkdir();shutil.copyfile(prod,R/'mods/Riftstrata.jar');shutil.copyfile(obs,R/'mods/Observer.jar')
 (R/'libraries').symlink_to(WS/'qa-common/forge-server/libraries',target_is_directory=True)
 (R/'eula.txt').write_text('eula=true\n');(R/'config').mkdir();(R/'config/fml.toml').write_text('versionCheck=false\n')
 port=26789
 with socket.socket() as s:s.bind(('127.0.0.1',port))
 (R/'server.properties').write_text(f'level-name=Hunter259Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=120000\nbroadcast-console-to-ops=false\n')
 J=next((WS/'qa-common/jdk').glob('jdk-17*/bin/java'));gate()
 args=[str(J),'-XX:-UsePerfData','-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dhunter259qa.enabled=true','-Dhunter259qa.cold='+str(a.arm=='cold').lower()]
 if expect:args += [f'-Dhunter259qa.frame{i}={v}' for i,v in enumerate(expect)]
 args += ['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 print('ACTUAL_START',a.arm,R,'prod',H(prod),'observer',H(obs),'seed=12001',flush=True)
 log=R/'native.log';started=time.monotonic();flag=threading.Event();reason=[]
 with log.open('x') as dest:
  j=subprocess.Popen(args,cwd=R,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
  def stop(why):
   if flag.is_set():return
   flag.set();reason.append(why);print('GRACEFUL_STOP',why,flush=True)
   try:j.stdin.write('stop\n');j.stdin.flush()
   except (OSError,BrokenPipeError):pass
  def guard():
   while j.poll() is None:
    if mem()<1536*1024 or disk()<128 or time.monotonic()-started>420 or (R/'abort.flag').exists():stop('resource_or_deadline');return
    time.sleep(1)
  threading.Thread(target=guard,daemon=True).start()
  for line in j.stdout:
   dest.write(line);dest.flush()
   if 'HUNTER259' in line or 'Done (' in line or 'Saving chunks' in line or 'Stopping server' in line:print(line.rstrip(),flush=True)
   if 'HUNTER259 COMPLETE_FOR_STOP' in line:stop('fixture_complete')
  rc=j.wait()
 raw=log.read_text();assert tree(src)==before;preflight()
 dims=[k for k in ['minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'] if re.search(r'Saving chunks for level .*?/'+re.escape(k),raw)]
 strict=rc==0 and len(dims)==4 and 'All dimensions are saved' in raw and 'HUNTER259 END PASS' in raw and reason==['fixture_complete']
 frames=expect or re.findall(r'HUNTER259 FRAME index=\d uuid=([a-f0-9-]+)',raw)
 detail=None;failure=None
 if strict:
  try:
   assert len(frames)==2 and len(set(frames))==2
   if a.arm=='warm':
    assert len(re.findall(r'HUNTER259 DROP index=\d uuid=',raw))==4 and len(re.findall(r'HUNTER259 BROKEN index=\d',raw))==2
   else:assert 'HUNTER259 COLD_NO_FRAME' in raw
   detail=cold_world(world,frames,raw if a.arm=='warm' else (warm/'native.log').read_text())
   if a.arm=='cold':assert detail['residents']==receipt['cold']['residents']
  except BaseException as exc:failure=repr(exc);strict=False
 record=dict(arm=a.arm,strictPass=strict,exit=rc,EOF=True,reason=reason,failure=failure,frames=frames,dimensions=dims,prod=H(prod),observer=H(obs),source=before,donor=tree(DONOR),rawSha=H(log),cold=detail)
 (R/'receipt.json').write_text(json.dumps(record,indent=2)+'\n')
 print('ACTUAL_TERMINAL',record,flush=True);assert strict
if __name__=='__main__':main()
