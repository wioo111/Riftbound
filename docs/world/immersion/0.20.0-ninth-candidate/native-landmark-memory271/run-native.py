from pathlib import Path
from functools import lru_cache
import datetime,gzip,hashlib,io,json,os,re,shutil,struct,subprocess,sys,threading,time,zlib
WS=Path('${QA_WORKSPACE}')
D=Path(__file__).resolve().parent
DONOR=WS/'qa-farrift68-native/variants-r1/FarRift68Synthetic'
PROD=Path(sys.argv[1]).resolve(strict=True);FIXTURE=Path(sys.argv[2]).resolve(strict=True)
assert len(sys.argv)==3
H=lambda x:hashlib.sha256(x.read_bytes()).hexdigest()
assert H(PROD)==os.environ['PROD_SHA'] and H(FIXTURE)==os.environ['FIXTURE_SHA']
SOURCE_COUNT=43;SOURCE_TREE='c8a2a93b86585314926078eed938e18c3ad96467da199fc2192855f1a70fa169'
def tree(d):
 files=[q for q in sorted(d.rglob('*')) if q.is_file() and q.name!='session.lock']
 return len(files),hashlib.sha256(''.join(H(q)+'  '+q.relative_to(d).as_posix()+'\n' for q in files).encode()).hexdigest()
def disk():return min(shutil.disk_usage(q).free for q in (D,WS))//(1024*1024)
def mem():return int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
def jvms():
 out=[]
 for q in Path('/proc').glob('[0-9]*/comm'):
  try:
   if q.read_text().strip() in ('java','javaw','javac'):out.append(q.parent.name)
  except (FileNotFoundError,ProcessLookupError,PermissionError):pass
 return out
def gate():
 for _ in range(2):
  print('GATE',disk(),mem(),jvms(),flush=True);assert disk()>=170 and mem()>=3670016 and not jvms()
  time.sleep(1)
def check_original():assert tree(DONOR)==(SOURCE_COUNT,SOURCE_TREE)
raw=(WS/'qa-wildlife-20261223/native-cave-route-readback.py').read_text()
exec(raw[raw.index('def nbt('):raw.index('AIR=')])
ROOT_LONG=(111<<32)|69
def pos(v):
 x=v>>38;z=(v>>12)&0x3ffffff;y=v&0xfff
 if z>=2**25:z-=2**26
 if y>=2**11:y-=2**12
 return (x,y,z)
def read_world(world,arm):
 global LEVEL
 LEVEL=world/'dimensions/riftstrata/far_rift';chunk.cache_clear()
 assert nbt(gzip.decompress((world/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==12001
 for coords,id in [((69,111),'collapsed_palace'),((88,156),'lost_shipyard')]:
  c=chunk('region',*coords)
  assert c['Status']=='minecraft:full'
  q=c['structures']['starts']['riftstrata:far_rift/sites/'+id]
  assert q['id']=='riftstrata:far_rift/sites/'+id and q['Children']
 for f in world.rglob('forcedchunks.dat'):
  assert not nbt(gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[])
 if arm=='PRE':return {'originTrueRoots':[(69,111),(88,156)],'forceZero':True,'seed':12001}
 f=LEVEL/'data/riftstrata_wayfinding_directory.dat'
 doc=nbt(gzip.decompress(f.read_bytes()))['data']
 rows=doc['Entries']; assert len(rows)<=96
 assert all(sum(q['Target']==v['Target'] for q in rows)<=8 for v in rows)
 matching=[q for q in rows if q['Target']=='riftstrata:far_rift_palace' and q.get('LandmarkRoot')==ROOT_LONG]
 assert len(matching)==1
 row=matching[0];assert row['Evidence']=='verified_landmark_area' and not row['Ruined'] and not row.get('Demolished',False)
 anchor=pos(row['Anchor']);assert anchor[0]==1120 and anchor[2]==1793 and 79<=anchor[1]<=80
 actor='f2719000-0000-4000-8000-00000000000'+('1' if arm=='A' else '2')
 actorfile=world/'playerdata'/f'{actor}.dat'
 a=nbt(gzip.decompress(actorfile.read_bytes()));assert a['Dimension']=='riftstrata:far_rift' and a['Health']>0 and a['playerGameType']==0
 expected=(1112.5,73,1784.5) if arm=='A' else (1424.5,78,2513.5)
 assert all(abs(x-y)<.2 for x,y in zip(a['Pos'],expected))
 return {'arm':arm,'row':row,'anchor':anchor,'directorySha':H(f),'directoryRows':len(rows),'actor':actor,'actualPos':a['Pos'],'health':a['Health'],'actorSha':H(actorfile),'forceZero':True,'trueRootsUnchanged':True}
check_original();print('ORIGINAL_DONOR',tree(DONOR),read_world(DONOR,'PRE'),flush=True);gate()
R=D/('native-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));R.mkdir()
world=R/'FarRift68Synthetic';shutil.copytree(DONOR,world,ignore=shutil.ignore_patterns('session.lock'))
(R/'mods').mkdir()
for f in (PROD,FIXTURE):shutil.copy2(f,R/'mods'/f.name)
(R/'libraries').symlink_to(WS/'qa-common/forge-server/libraries',target_is_directory=True)
(R/'eula.txt').write_text('eula=true\n')
(R/'server.properties').write_text('level-name=FarRift68Synthetic\nlevel-seed=12001\nserver-ip=127.0.0.1\nserver-port='+os.getenv('QA_PORT','26787')+'\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
J=next((WS/'qa-common/jdk').glob('jdk-17*/bin/java'))
def native(arm,anchor=None):
 gate()
 args=[str(J),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dlandmarkmemory271.enabled=true','-Dlandmarkmemory271.arm='+arm]
 if anchor is not None:args+=['-Dlandmarkmemory271.anchor='+str(anchor)]
 args+=['@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 print('FOLDER',R,'ARM',arm,'PROD',H(PROD),'FIXTURE',H(FIXTURE),'ARGS',args,flush=True)
 log=R/('native-'+arm+'.log')
 with log.open('w') as dest:
  p=subprocess.Popen(args,cwd=R,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
  stop_flag=threading.Event();started=time.monotonic()
  def stop(reason):
   if stop_flag.is_set():return
   stop_flag.set(); print('GRACEFUL_STOP',reason,flush=True)
   try:p.stdin.write('stop\n');p.stdin.flush()
   except (BrokenPipeError,OSError):pass
  def safety():
   while p.poll() is None:
    if disk()<100 or mem()<1536*1024 or (R/'abort.flag').exists() or time.monotonic()-started>360:
     stop('resource_or_bound diskMiB='+str(disk())+' memKiB='+str(mem()));return
    time.sleep(1)
  threading.Thread(target=safety,daemon=True).start()
  for line in p.stdout:
   dest.write(line);dest.flush()
   if 'LANDMARK_MEMORY271' in line or 'Done (' in line or 'Saving chunks' in line or 'Stopping server' in line:print(line.rstrip(),flush=True)
   if 'LANDMARK_MEMORY271 COMPLETE_FOR_STOP' in line:stop('fixture_complete')
  code=p.wait()
 raw=log.read_text()
 dims=['minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift']
 check_original()
 assert code==0 and ('LANDMARK_MEMORY271 END PASS_'+arm) in raw and 'All dimensions are saved' in raw and all(re.search(r'Saving chunks for level .*?/'+re.escape(dim),raw) for dim in dims)
 result=read_world(world,arm)
 result.update(rawSha=H(log),javaExit=code,dimensions=dims,originalTree=tree(DONOR),prod=H(PROD),fixture=H(FIXTURE))
 (R/('receipt-'+arm+'.json')).write_text(json.dumps(result,indent=2)+'\n')
 print('NATIVE_COLD_PASS',json.dumps(result),flush=True)
 return result
A=native('A')
B=native('B',A['row']['Anchor'])
assert A['row']==B['row']
print('LANDMARK_MEMORY271 TWO_ARMS_COLD_PASS',R,flush=True)
