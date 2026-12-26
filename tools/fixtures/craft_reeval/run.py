"""Current frozen private craft control. Run only in root/F-assigned cloud validation lane."""
from pathlib import Path
import argparse,collections,fcntl,gzip,hashlib,json,os,queue,re,shutil,socket,subprocess,sys,threading,time,zipfile
D=Path(__file__).resolve().parent
SOURCE='364c20af1f8c3d9bd1d59355b6be17df9ba7ea5783048d4a0aa768ec0bbd1a94'
PINS={'renamer-2.0.4-all.jar':'86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c','mappings.tsrg':'bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15'}
SITES={'village':{'minecraft:iron_nugget','riftstrata:ringing_arrow','riftstrata:record_last_bell'},'mine':{'minecraft:iron_nugget','riftstrata:scrap_copper_parts','riftstrata:rusted_iron_parts','riftstrata:miners_lamp'},'ancient':{'minecraft:iron_nugget','riftstrata:scrap_copper_parts','riftstrata:rusted_iron_parts','riftstrata:miners_lamp'},'wreck':{'minecraft:prismarine_shard','minecraft:prismarine_crystals','riftstrata:record_sunken_ship'},'ice':{'minecraft:blue_ice','riftstrata:silverlight_arrow','riftstrata:record_snowline'}}
DIMS={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
def sha(p):
 with p.open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()
def put(p,j):
 with p.open('x')as f:json.dump(j,f,indent=2,sort_keys=True);f.write('\n')
def mem():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])*1024
def locked(path):
 if not path.is_file()or path.is_symlink():return False
 with path.open('rb')as f:
  try:fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB)
  except BlockingIOError:return True
  else:fcntl.flock(f,fcntl.LOCK_UN);return False
def gate(qa,sole,combat=False):
 root=qa/'.local/recovery-toolchain/cloud-lanes'
 if sole:
  assert not any(locked(root/(x+'.lock'))for x in ('validation','combat'))
  assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
  return dict(mode='sole',nonPerformance=True)
 lane='combat'if combat else 'validation';cpus=[0,1,2]if combat else [3,4,5,6]
 assert os.environ.get('RIFT_QA_LANE')==lane and os.sched_getaffinity(0)==set(cpus)
 lock=Path(os.environ.get('RIFT_QA_LANE_LOCK',''));inp=Path(os.environ.get('RIFT_QA_LANE_INPUT',''))
 assert lock.is_file()and not lock.is_symlink()and lock.resolve()==root/(lane+'.lock')and locked(lock)
 assert inp.is_file()and not inp.is_symlink()and inp.parent.resolve()==root and re.fullmatch(r'[a-z0-9][a-z0-9-]{3,119}\.input\.json',inp.name)
 assert not inp.with_name(inp.name.replace('.input.json','.receipt.json')).exists()
 data=json.loads(inp.read_bytes())
 assert data['lane']==lane and data['cpu']==cpus and data['exclusivePerformance']is False
 assert data['guardDiskFloor']==5*1024**3 and data['guardDiskCushion']>=128*1024**2 and data['guardMinimumMemAvailable']>=1536*1024**2
 args=data['argv'];matches=[i for i,v in enumerate(args)if Path(v).name==Path(sys.argv[0]).name and Path(v).resolve()==Path(sys.argv[0]).resolve()]
 assert len(matches)==1 and args[matches[0]+1:]==sys.argv[1:]
 return dict(mode=lane,cpu=cpus,allocationSHA=sha(inp),nonPerformance=True)
def available(w):return mem()>=1536*1024**2 and shutil.disk_usage(w).free>5*1024**3+128*1024**2
def parse(log):
 rows={};counts=collections.defaultdict(collections.Counter);done=0;sites=set();holds=[];dims=set()
 for line in log.splitlines():
  if 'CRAFT_REEVAL HOLD 'in line or re.search(r'failed to (transform|apply)|VerifyError|coremod.*error',line,re.I):holds.append(line)
  if 'CRAFT_REEVAL CONTROL_COMPLETE 'in line:
   assert line.endswith('rows=960 nativeBrushMethod=true generatedStructure=false playerAcquisition=false mapPositive=false');done+=1
  if 'CRAFT_REEVAL BRUSH_SITE 'in line:
   m=re.search(r'CRAFT_REEVAL BRUSH_SITE site=(\w+) rows=192 outcomes=',line);assert m and m[1]in SITES and m[1]not in sites
   sites.add(m[1])
  if 'CRAFT_REEVAL BRUSH_ROW 'in line:
   m=re.search(r'CRAFT_REEVAL BRUSH_ROW site=(\w+) sample=(\d+) item=([^ ]+) count=1 unopenedBefore=true consumedAfter=true$',line)
   assert m and m[1]in SITES and 1<=int(m[2])<=192 and m[3]in SITES[m[1]] and (m[1],int(m[2]))not in rows
   rows[m[1],int(m[2])]=m[3];counts[m[1]][m[3]]+=1
  if m:=re.search(r"Saving chunks for level 'ServerLevel\[CraftReevalSynthetic\]'/(\S+)",line):dims.add(m[1])
 passed=done==1 and sites==set(SITES)and len(rows)==960 and all(len(counts[s])>=3 for s in SITES)and not holds and dims==DIMS and 'All dimensions are saved'in log
 return dict(passed=passed,rows=len(rows),actualOutcomes={s:dict(v)for s,v in counts.items()},siteSummaries=sorted(sites),completeMarkers=done,holds=holds,savedDimensions=sorted(dims))
def cold_readback(world):
 sys.path.insert(0,str(D.parents[1]/'world'));from check_abyss import nbt_lite
 level=nbt_lite(gzip.decompress((world/'level.dat').read_bytes()))['Data']
 options=level['WorldGenSettings'];assert level['LevelName']=='CraftReevalSynthetic'and options['seed']==2882029 and not options['generate_features']
 forced={}
 for dimension,folder in [('minecraft:overworld',world),('minecraft:the_nether',world/'DIM-1'),('minecraft:the_end',world/'DIM1'),('riftstrata:far_rift',world/'dimensions/riftstrata/far_rift')]:
  assert folder.is_dir(),dimension
  f=folder/'data/forcedchunks.dat';n=0
  if f.exists():
   data=nbt_lite(gzip.decompress(f.read_bytes()))['data'];assert 'Forced'in data
   n=len(data['Forced'])
  forced[dimension]=n
 assert set(forced)==DIMS and not any(forced.values())
 return dict(levelName=level['LevelName'],seed=options['seed'],generateStructures=False,forcedChunks=forced)
def main():
 p=argparse.ArgumentParser(description=__doc__);g=p.add_mutually_exclusive_group(required=True);g.add_argument('--validation-lane',action='store_true');g.add_argument('--combat-lane',action='store_true',help='exact live F-allocated combat CPU lane only; non-performance controlled brush case');g.add_argument('--confirmed-sole-java-slot',action='store_true')
 for k in ('workspace','qa-checkout','official','forge','java','renamer','out'):p.add_argument('--'+k,type=Path,required=True)
 p.add_argument('--receipt-sha',required=True);p.add_argument('--port',type=int,required=True);a=p.parse_args()
 assert sys.platform.startswith('linux')
 w=a.workspace.resolve(strict=True);qa=a.qa_checkout.resolve(strict=True)
 assert qa==w/'worktrees/qa';allocation=gate(qa,a.confirmed_sole_java_slot,a.combat_lane)
 for k in ('official','forge','java','renamer'):
  q=getattr(a,k).resolve(strict=True);assert q.is_relative_to(w);setattr(a,k,q)
 o=a.out.resolve();assert o.is_relative_to(w)and o!=w and not o.exists()
 assert mem()>=int(3.5*1024**3)and shutil.disk_usage(w).free>5*1024**3+384*1024**2
 recfile=a.official/'official-receipt.json';r=json.loads(recfile.read_text());mapped=a.official/'mapped.jar';prod=a.official/'private-complete.jar'
 assert sha(recfile)==a.receipt_sha and r['sourceCommit']==SOURCE and r['ship']is False and r['version']=='0.21.0'and sha(mapped)==r['mapped']and sha(prod)==r['production']and sha(a.java)==r['java']
 cp=(a.official/'compile-classpath.txt').read_text().strip().split(os.pathsep);assert all(Path(f).resolve(strict=True).is_relative_to(w)for f in cp)
 assert [dict(name=Path(f).name,sha256=sha(Path(f)))for f in cp]==r['actualCompileClasspath']
 for k,v in PINS.items():assert sha(a.renamer/k)==v
 runtime=qa/'.local/recovery-toolchain/server-runtime-receipt.json';rr=json.loads(runtime.read_text())
 assert rr['version']=='1.20.1-47.3.0'and len(rr['entries'])==66 and all(sha(a.forge/k)==v['sha256']for k,v in rr['entries'].items())
 args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';eula=a.forge/'eula.txt'
 assert (a.forge/args).is_file()and re.search(r'(?im)^eula\s*=\s*true\s*$',eula.read_text())
 with socket.socket()as s:s.bind(('127.0.0.1',a.port))
 with zipfile.ZipFile(prod)as z:assert z.testzip()is None and not any(n.startswith('privateqa/')for n in z.namelist())
 o.mkdir();classes=o/'classes';classes.mkdir();raw=o/'mapped-observer.jar';observer=o/'observer.jar'
 with (o/'compile.log').open('x')as log:
  subprocess.run([str(a.java.parent/'javac'),'-J-Xmx256m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join([str(mapped)]+cp),'-d',str(classes),str(D/'NativeRecovery.java')],stdout=log,stderr=subprocess.STDOUT,check=True)
  with zipfile.ZipFile(raw,'x',compression=zipfile.ZIP_DEFLATED)as z:
   z.write(D/'mods.toml','META-INF/mods.toml')
   for f in classes.rglob('*.class'):z.write(f,f.relative_to(classes))
  libs=[n for f in [str(mapped)]+cp for n in ('--lib',f)]
  subprocess.run([str(a.java),'-Xmx320m','-XX:ActiveProcessorCount=1','-jar',str(a.renamer/'renamer-2.0.4-all.jar'),'--input',str(raw),'--output',str(observer),'--names',str(a.renamer/'mappings.tsrg'),*libs,'--disable-abstract-param'],stdout=log,stderr=subprocess.STDOUT,check=True)
 with zipfile.ZipFile(observer)as z:assert z.testzip()is None and 'privateqa/craftreeval/NativeRecovery.class'in z.namelist()
 receipt=dict(source=SOURCE,official=a.receipt_sha,production=r['production'],mapped=r['mapped'],observer=sha(observer),nativeSource=sha(D/'NativeRecovery.java'),metadata=sha(D/'mods.toml'),runner=sha(Path(__file__)),forgeReceipt=sha(runtime),allocation=allocation,seed=2882029,mode='controlled-direct-native-brush',scope='I44–47 native table results only; no natural source, player acquisition, self-root or cold claim')
 put(o/'input.json',receipt);assert available(w)
 (o/'mods').mkdir();(o/'mods/Complete.jar').symlink_to(prod);(o/'mods/observer.jar').symlink_to(observer);(o/'libraries').symlink_to(a.forge/'libraries');(o/'config').mkdir();(o/'config/fml.toml').write_text('versionCheck=false\n');(o/'eula.txt').write_text(eula.read_text())
 (o/'server.properties').write_text(f'level-name=CraftReevalSynthetic\nlevel-seed=2882029\nlevel-type=minecraft:flat\ngenerate-structures=false\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=240000\nenable-status=false\n')
 log=o/'native.log';q=queue.Queue();started=time.monotonic();stop=None;holds=[];eof=False;complete=False
 proc=subprocess.Popen([str(a.java),'-Xms192m','-Xmx1280m','-XX:ActiveProcessorCount=2','-Dqa.riftstrata.craftreeval=true','@'+args,'nogui'],cwd=o,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
 put(o/'owned-java-child.json',dict(pid=proc.pid,source=SOURCE))
 def read():
  for line in proc.stdout:q.put(line)
  q.put(None)
 threading.Thread(target=read,daemon=True).start()
 def request_stop():
  if proc.poll()is None:
   try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
   except BrokenPipeError:pass
 try:
  with log.open('x')as f:
   while True:
    now=time.monotonic()
    if stop is None and (complete or holds or not available(w)or now-started>420):
     if not complete and not holds:holds.append('deadline or resource guard')
     request_stop();stop=now
    if stop is not None and now-stop>90 and proc.poll()is None:
     holds.append('own shutdown timeout');proc.terminate();break
    try:line=q.get(timeout=.25)
    except queue.Empty:continue
    if line is None:eof=True;break
    f.write(line);f.flush()
    if 'CRAFT_REEVAL CONTROL_COMPLETE 'in line:complete=True
    if 'CRAFT_REEVAL HOLD 'in line:holds.append(line.strip())
 except BaseException:
  request_stop()
  try:proc.wait(timeout=40)
  except subprocess.TimeoutExpired:proc.terminate()
  raise
 try:rc=proc.wait(timeout=20)
 except subprocess.TimeoutExpired:proc.terminate();rc=proc.wait(timeout=20);holds.append('forced exit')
 try:evidence=parse(log.read_text(errors='replace'))
 except Exception as e:evidence=dict(passed=False,parseError=str(e))
 cold=None
 try:cold=cold_readback(o/'CraftReevalSynthetic')
 except Exception as e:holds.append('cold level/force proof: '+str(e))
 passed=evidence['passed']and not holds and eof and rc==0 and cold is not None
 put(o/'receipt.json',dict(receipt,execution=evidence,cold=cold,passed=passed,exitCode=rc,eof=eof,holds=holds,rawSHA=sha(log)))
 print(json.dumps(dict(passed=passed,evidence=evidence),indent=2));return 0 if passed else 2
if __name__=='__main__':raise SystemExit(main())
