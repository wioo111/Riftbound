from pathlib import Path
from functools import lru_cache
import datetime,gzip,hashlib,io,json,os,re,shutil,struct,subprocess,sys,threading,time,zlib
WS=Path('<DOT_CLOUD_WORKSPACE>')
D=Path(__file__).resolve().parent
SEED=int(os.environ["QA_SEED"])
CASES={12001:("qa-wildlife-20261223/runtime-20261222-155139/Wild275Synthetic",56,"2697577c545b084f74c6b8f40d4b82fe7f3b95e336543e864d3e0c97a715cb87",0,191,False),
948123:("qa-wildlife-20261223/runtime-20261222-161532/Wild275Synthetic",262,"86c16306e36817e116d3b6827d894896dab1b6f0a23b8250a8df3841d374d3fe",-259,-54,True),
-50119:("qa-wildlife-20261223/wild257-multiseed/runtime-20261222-211758/Wild275Synthetic",38,"8231b36c35e7035f1ee59a097f3ddaed014e7954a89ce0b4ff0171740ba9c696",-213,119,True)}
path,SOURCE_COUNT,SOURCE_TREE,CX,CZ,FRESH=CASES[SEED]
DONOR=WS/path
PROD=Path(sys.argv[1]).resolve(strict=True);FIXTURE=Path(sys.argv[2]).resolve(strict=True)
assert len(sys.argv)==3
H=lambda x:hashlib.sha256(x.read_bytes()).hexdigest()
assert H(PROD)==os.environ['PROD_SHA'] and H(FIXTURE)==os.environ['FIXTURE_SHA']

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

def check_original():assert tree(DONOR)==(SOURCE_COUNT,SOURCE_TREE)
def check_world(world,prior):
 global LEVEL
 LEVEL=world;chunk.cache_clear()
 assert nbt(gzip.decompress((world/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==SEED
 for f in world.rglob('forcedchunks.dat'):
  assert not nbt(gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[])
 around=[chunk('region',x,z) for x in range(CX-2,CX+3) for z in range(CZ-2,CZ+3)]
 if prior and FRESH:
  assert all(q is None for q in around), "new sample must not reuse any of 25 old chunks"
  return {'fresh25Absent':True}
 st=chunk('region',CX,CZ)
 assert st['Status']=='minecraft:full' and st['structures']['starts']['riftstrata:ancient_waystation']['id']=='riftstrata:ancient_waystation'
 if prior:return {'existingNaturalRoot':True}
 receipts={}
 for x in range(CX-5,CX+6):
  for z in range(CZ-5,CZ+6):
   ent=chunk('entities',x,z)
   if ent is None:continue
   for row in ent.get('Entities',[]):
    if row.get('id') in ('riftstrata:copper_sentinel','riftstrata:ruin_scavenger'):
     import uuid
     uid=str(uuid.UUID(bytes=b''.join(struct.pack('>i',n) for n in row['UUID'])))
     receipts[uid]={'id':row['id'],'pos':row['Pos'],'persist':row.get('PersistenceRequired',0)}
 assert any(q['id']=='riftstrata:copper_sentinel' for q in receipts.values()) and any(q['id']=='riftstrata:ruin_scavenger' for q in receipts.values())
 return receipts
check_original();print('ORIGINAL',SEED,tree(DONOR),check_world(DONOR,True),flush=True);gate()
resume=os.environ.get("QA_RESUME")
if resume:
 assert SEED==-50119
 R=Path(resume).resolve(strict=True)
 assert R==D/'native--50119-20261223-132500'
 world=R/'Wild275Synthetic'
 original_hold=(R/'native.log')
 assert H(original_hold)=='f4dcf1b168384fdcc3d5a32b9d2df3eadb6c183e9dfcf2fecd6e94c0c28199ad'
 assert 'real safe natural surface position' in original_hold.read_text() and 'All dimensions are saved' in original_hold.read_text()
 assert check_world(world,False).keys()=={'b47f2bbe-f511-4831-a867-45bde6909e44','c7c224a4-10e5-4c4b-b0cc-9ba2816f6c05'}
 assert H(R/'mods'/PROD.name)==H(PROD)
 shutil.copy2(FIXTURE,R/'mods'/FIXTURE.name)
 print('SAME_COPY_COLD_CONTINUATION',R,'original native root and both original IDs verified',flush=True)
else:
 R=D/('native-'+str(SEED)+'-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));R.mkdir()
 world=R/'Wild275Synthetic';shutil.copytree(DONOR,world,ignore=shutil.ignore_patterns('session.lock'))
 (R/'mods').mkdir()
 for f in (PROD,FIXTURE):shutil.copy2(f,R/'mods'/f.name)
 (R/'libraries').symlink_to(WS/'qa-common/forge-server/libraries',target_is_directory=True)
 (R/'eula.txt').write_text('eula=true\n')
(R/'server.properties').write_text('level-name=Wild275Synthetic\nlevel-seed='+str(SEED)+'\nserver-ip=127.0.0.1\nserver-port='+os.getenv('QA_PORT','26788')+'\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=1\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
J=next((WS/'qa-common/jdk').glob('jdk-17*/bin/java'));gate()
args=[str(J),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dancient51qa.enabled=true','-Dancient51qa.coldContinuation='+str(bool(resume)).lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',R,'SEED',SEED,'PROD',H(PROD),'FIXTURE',H(FIXTURE),'ARGS',args,flush=True)
log=R/('native-r2.log' if resume else 'native.log')
with log.open('w') as dest:
 p=subprocess.Popen(args,cwd=R,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
 flag=threading.Event();started=time.monotonic()
 def stop(reason):
  if flag.is_set():return
  flag.set();print('GRACEFUL_STOP',reason,flush=True)
  try:p.stdin.write('stop\n');p.stdin.flush()
  except (BrokenPipeError,OSError):pass
 def safety():
  while p.poll() is None:
   if disk()<100 or mem()<1536*1024 or (R/'abort.flag').exists() or time.monotonic()-started>360:stop('resource_or_bound');return
   time.sleep(1)
 threading.Thread(target=safety,daemon=True).start()
 for line in p.stdout:
  dest.write(line);dest.flush()
  if 'ANCIENT51' in line or 'Done (' in line or 'Saving chunks' in line or 'Stopping server' in line:print(line.rstrip(),flush=True)
  if 'ANCIENT51 COMPLETE_FOR_STOP' in line:stop('fixture_complete')
 code=p.wait()
raw=log.read_text();check_original()
dims=['minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift']
assert code==0 and 'ANCIENT51 END PASS' in raw and 'ROOT_UNLOADED actualGetChunkNowNull=true' in raw and all(re.search(r'Saving chunks for level .*?/'+re.escape(dim),raw) for dim in dims)
receipts=check_world(world,False)
for uid in re.findall(r'ANCIENT51 RESIDENT .*?uuid=([a-f0-9-]+)',raw):assert uid in receipts
rows=[q for q in raw.splitlines() if 'ANCIENT51 SAMPLE ' in q]
assert len(rows)==5
receipt={'seed':SEED,'oldOrFresh':'fresh25+sameCopyColdContinuation' if resume else ('fresh25' if FRESH else 'naturalColdExisting'),'realNativeRoot':[CX,CZ],'ordinarySnapshots':rows,'savedResidents':receipts,'originalTree':tree(DONOR),'prod':H(PROD),'fixture':H(FIXTURE),'rawSha':H(log),'javaExit':code,'dimensions':dims}
(R/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
print('ANCIENT51 COLD_PASS',json.dumps(receipt),flush=True)
